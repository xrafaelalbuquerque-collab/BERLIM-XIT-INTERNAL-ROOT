#include <fcntl.h>
#include <unistd.h>
#include <string.h>

__attribute__((constructor))
static void nx_on_load() {
    int fd = open("/data/local/tmp/nx_payload.txt", O_WRONLY | O_CREAT | O_APPEND, 0666);
    if (fd >= 0) {
        const char* msg = "NX_PAYLOAD_LOADED_OK\n";
        write(fd, msg, strlen(msg));
        close(fd);
    }
}
