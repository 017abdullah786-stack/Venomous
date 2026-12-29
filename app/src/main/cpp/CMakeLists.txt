cmake_minimum_required(VERSION 3.22.1)

project(venomous)

if(NOT ANDROID_ABI STREQUAL "arm64-v8a")
    message(FATAL_ERROR "ARM64 only")
endif()

add_library(
    venomous
    SHARED
    venomous_jni.cpp
)

target_compile_features(
    venomous PRIVATE cxx_std_17
)

target_compile_options(
    venomous PRIVATE
    -fPIC
    -fvisibility=hidden
    -Wall
    -Wextra
)

target_link_options(
    venomous PRIVATE
    -Wl,--exclude-libs,ALL
)

find_library(log-lib log)
find_library(android-lib android)

target_link_libraries(
    venomous
    ${log-lib}
    ${android-lib}
)
