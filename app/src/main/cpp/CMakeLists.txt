cmake_minimum_required(VERSION 3.22.1)
project(xashds_jni C)

add_library(xashds_jni SHARED native_server.c)

find_library(log-lib log)
find_library(dl-lib dl)

target_compile_features(xashds_jni PRIVATE c_std_11)
target_compile_options(xashds_jni PRIVATE -Wall -Wextra -Werror)
target_link_libraries(xashds_jni PRIVATE ${log-lib} ${dl-lib})
