#include <sys/ptrace.h>
#include <sys/wait.h>
#include <sys/uio.h>
#include <sys/procfs.h>
#include <dlfcn.h>
#include <elf.h>
#include <unistd.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <fcntl.h>
#include <errno.h>
#include <stdint.h>
#include <sys/stat.h>

struct arm64_regs {
    uint64_t regs[31];
    uint64_t sp;
    uint64_t pc;
    uint64_t pstate;
};

static int getregs(pid_t pid, arm64_regs* r) {
    struct iovec iov = { r, sizeof(*r) };
    return ptrace(PTRACE_GETREGSET, pid, (void*)NT_PRSTATUS, &iov);
}

static int setregs(pid_t pid, arm64_regs* r) {
    struct iovec iov = { r, sizeof(*r) };
    return ptrace(PTRACE_SETREGSET, pid, (void*)NT_PRSTATUS, &iov);
}

static int read_mem(pid_t pid, uintptr_t addr, void* buf, size_t len) {
    uint8_t* p = (uint8_t*)buf;
    size_t off = 0;
    while (off < len) {
        errno = 0;
        long w = ptrace(PTRACE_PEEKDATA, pid, (void*)(addr + off), NULL);
        if (w == -1 && errno) return -1;
        size_t n = (len - off < 8) ? (len - off) : 8;
        memcpy(p + off, &w, n);
        off += 8;
    }
    return 0;
}

static int write_mem(pid_t pid, uintptr_t addr, const void* buf, size_t len) {
    const uint8_t* p = (const uint8_t*)buf;
    size_t off = 0;
    while (off < len) {
        size_t n = (len - off < 8) ? (len - off) : 8;
        long w;
        if (n == 8) {
            memcpy(&w, p + off, 8);
        } else {
            errno = 0;
            w = ptrace(PTRACE_PEEKDATA, pid, (void*)(addr + off), NULL);
            if (w == -1 && errno) return -1;
            memcpy(&w, p + off, n);
        }
        if (ptrace(PTRACE_POKEDATA, pid, (void*)(addr + off), (void*)w) < 0) return -1;
        off += 8;
    }
    return 0;
}

static int find_module_path_of_symbol(void* addr, char* out, size_t outsz) {
    uintptr_t a = (uintptr_t)addr;
    FILE* f = fopen("/proc/self/maps", "r");
    if (!f) return -1;
    char line[512];
    while (fgets(line, sizeof(line), f)) {
        uintptr_t s, e;
        if (sscanf(line, "%lx-%lx", &s, &e) != 2) continue;
        if (a < s || a >= e) continue;
        char* nl = strchr(line, '/');
        if (!nl) continue;
        char* nl2 = strchr(nl, '\n');
        size_t len = nl2 ? (size_t)(nl2 - nl) : strlen(nl);
        if (len >= outsz) len = outsz - 1;
        memcpy(out, nl, len);
        out[len] = 0;
        fclose(f);
        return 0;
    }
    fclose(f);
    return -1;
}

static uintptr_t module_base(pid_t pid, const char* path) {
    char p[64];
    snprintf(p, sizeof(p), "/proc/%d/maps", pid);
    FILE* f = fopen(p, "r");
    if (!f) return 0;
    char line[512];
    uintptr_t base = 0;
    while (fgets(line, sizeof(line), f)) {
        if (!strstr(line, path)) continue;
        if (!strstr(line, "r-xp")) continue;
        uintptr_t s;
        if (sscanf(line, "%lx-", &s) == 1) { base = s; break; }
    }
    fclose(f);
    return base;
}

static uintptr_t find_symbol_in_target(pid_t pid, const char* name) {
    void* local = dlsym(RTLD_DEFAULT, name);
    if (!local) return 0;
    char path[256] = {};
    if (find_module_path_of_symbol(local, path, sizeof(path)) < 0) return 0;
    uintptr_t ours = module_base(getpid(), path);
    uintptr_t theirs = module_base(pid, path);
    if (!ours || !theirs) return 0;
    return theirs + ((uintptr_t)local - ours);
}

static long remote_call(pid_t pid, uintptr_t fn, uint64_t* args, int nargs) {
    arm64_regs saved, regs;
    if (getregs(pid, &saved) < 0) return -1;

    uint32_t orig = 0;
    if (read_mem(pid, saved.pc, &orig, 4) < 0) return -1;
    uint32_t brk = 0xD4200000;
    if (write_mem(pid, saved.pc, &brk, 4) < 0) return -1;

    regs = saved;
    for (int i = 0; i < nargs && i < 6; ++i) regs.regs[i] = args[i];
    regs.regs[30] = saved.pc;
    regs.pc = fn;

    if (setregs(pid, &regs) < 0) {
        write_mem(pid, saved.pc, &orig, 4);
        return -1;
    }
    if (ptrace(PTRACE_CONT, pid, NULL, NULL) < 0) {
        write_mem(pid, saved.pc, &orig, 4);
        setregs(pid, &saved);
        return -1;
    }
    int status = 0;
    long ret = -1;
    if (waitpid(pid, &status, 0) >= 0 && WIFSTOPPED(status) && WSTOPSIG(status) == SIGTRAP) {
        arm64_regs after;
        if (getregs(pid, &after) == 0) ret = (long)after.regs[0];
    }
    write_mem(pid, saved.pc, &orig, 4);
    setregs(pid, &saved);
    return ret;
}

int main(int argc, char** argv) {
    if (argc < 3) {
        fprintf(stderr, "uso: %s <pid> <so_path>\n", argv[0]);
        return 1;
    }
    pid_t pid = atoi(argv[1]);
    const char* so_path = argv[2];

    // cria o arquivo marcador com permissao para o UID do jogo poder escrever
    int mk = open("/data/local/tmp/nx_payload.txt", O_WRONLY | O_CREAT | O_TRUNC, 0666);
    if (mk >= 0) { fchmod(mk, 0666); close(mk); }

    if (ptrace(PTRACE_ATTACH, pid, NULL, NULL) < 0) {
        perror("PTRACE_ATTACH");
        return 1;
    }
    int status = 0;
    waitpid(pid, &status, 0);

    uintptr_t mmap_fn = find_symbol_in_target(pid, "mmap");
    uintptr_t dlopen_fn = find_symbol_in_target(pid, "dlopen");
    if (!mmap_fn || !dlopen_fn) {
        fprintf(stderr, "simbolos nao encontrados (mmap=%lx dlopen=%lx)\n",
                (unsigned long)mmap_fn, (unsigned long)dlopen_fn);
        ptrace(PTRACE_DETACH, pid, NULL, NULL);
        return 1;
    }

    size_t pathlen = strlen(so_path) + 1;
    size_t alloc_size = (pathlen + 4095) & ~4095ULL;
    if (alloc_size < 4096) alloc_size = 4096;

    uint64_t mmap_args[6] = { 0, alloc_size, 7, 0x22, (uint64_t)-1, 0 };
    long mem = remote_call(pid, mmap_fn, mmap_args, 6);
    if (mem <= 0 || mem == -1) {
        fprintf(stderr, "mmap falhou: %ld\n", mem);
        ptrace(PTRACE_DETACH, pid, NULL, NULL);
        return 1;
    }

    if (write_mem(pid, (uintptr_t)mem, so_path, pathlen) < 0) {
        fprintf(stderr, "falha ao escrever path\n");
        ptrace(PTRACE_DETACH, pid, NULL, NULL);
        return 1;
    }

    uint64_t dl_args[2] = { (uint64_t)mem, 2 };
    long handle = remote_call(pid, dlopen_fn, dl_args, 2);
    if (handle <= 0) {
        fprintf(stderr, "dlopen falhou: %ld\n", handle);
        ptrace(PTRACE_DETACH, pid, NULL, NULL);
        return 1;
    }

    fprintf(stdout, "OK handle=%lx\n", (unsigned long)handle);
    ptrace(PTRACE_DETACH, pid, NULL, NULL);
    return 0;
}
