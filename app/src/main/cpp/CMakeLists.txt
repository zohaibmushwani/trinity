cmake_minimum_required(VERSION 3.22.1)
project(trinity_engine C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_CXX_EXTENSIONS OFF)

add_library(trinity_engine SHARED
    engine/audio_mixer.cc
    engine/compositor.cc
    engine/speed_map.cc
    jni/trinity_engine_jni.cc
    third_party/sonic/sonic.c)

target_compile_options(trinity_engine PRIVATE
    -O2 -fvisibility=hidden $<$<COMPILE_LANGUAGE:CXX>:-Wall -Wextra>)
# 16 KB pages are required by Google Play for Android 15 devices.
target_link_options(trinity_engine PRIVATE -Wl,-z,max-page-size=16384 -Wl,--gc-sections)
target_link_libraries(trinity_engine GLESv2)
