cmake_minimum_required(VERSION 3.22.1)

project(pealsegram_tdjson LANGUAGES CXX)

# Tiny JNI shim between Kotlin and the TDLib JSON interface (libtdjson.so).
# The TDLib shared library itself is packaged from the JitPack artifact; the
# shim resolves its symbols lazily with dlopen so the app still starts (and
# can show a precise error) if the native artifact is missing.
add_library(pealsegram_tdjson SHARED tdjson_bridge.cpp)

target_compile_features(pealsegram_tdjson PRIVATE cxx_std_17)

find_library(log-lib log)
target_link_libraries(pealsegram_tdjson PRIVATE ${log-lib} dl)
