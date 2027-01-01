cmake_minimum_required(VERSION 3.22.1)
project(rafadsp_native LANGUAGES CXX)

add_library(rafadsp_native SHARED peaking_iir_jni.cpp peaking_iir.cpp)
find_library(log-lib log)
target_link_libraries(rafadsp_native ${log-lib})
