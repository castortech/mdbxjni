cmake_minimum_required(VERSION 3.12)
project(mdbx_layout C)
add_executable(layout layout.c)
target_include_directories(layout PRIVATE ${MDBX_HOME})
