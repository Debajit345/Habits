cmake_minimum_required(VERSION 3.22.1)
project(habits_core LANGUAGES CXX)

add_library(habits_core SHARED
    habits_core.cpp
)

target_compile_features(habits_core PRIVATE cxx_std_20)
target_compile_options(habits_core PRIVATE -O3 -fstack-protector-strong -D_FORTIFY_SOURCE=2 -Wall -Wextra)

find_library(log-lib log)

target_link_libraries(habits_core
    ${log-lib}
)
