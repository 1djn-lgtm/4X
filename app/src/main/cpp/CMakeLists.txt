cmake_minimum_required(VERSION 3.22.1)
project(empire_native)

add_library(empire_native SHARED native_engine.cpp)
target_compile_features(empire_native PRIVATE cxx_std_17)
target_compile_options(empire_native PRIVATE -Wall -Wextra -Werror)
