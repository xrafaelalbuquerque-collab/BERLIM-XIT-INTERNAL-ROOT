cmake_minimum_required(VERSION 3.22)
project(nx_internal CXX)

set(CMAKE_CXX_STANDARD 20)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

add_executable(nx_injector injector/injector.cpp)
target_link_libraries(nx_injector dl)

add_library(nx_payload SHARED payload/payload.cpp)
