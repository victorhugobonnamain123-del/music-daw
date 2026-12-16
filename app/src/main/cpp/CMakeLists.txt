cmake_minimum_required(VERSION 3.22.1)
project("MusicDAW_AudioEngine" LANGUAGES CXX)

# ---- Oboe submodule ----
# Clone Oboe: git submodule add https://github.com/google/oboe.git oboe
# Or download release and place in oboe/
add_subdirectory(oboe)

# ---- MusicDAW Audio Engine ----
add_library(
    musicdaw_audio_engine
    SHARED
    AudioEngine.cpp
    AudioEngineJni.cpp
)

target_link_libraries(
    musicdaw_audio_engine
    PRIVATE
    oboe
    log
    android
    OpenSLES
)

target_include_directories(
    musicdaw_audio_engine
    PRIVATE
    ${CMAKE_CURRENT_SOURCE_DIR}
    ${CMAKE_CURRENT_SOURCE_DIR}/oboe/include
)

# C++17 required for Oboe
set_target_properties(
    musicdaw_audio_engine
    PROPERTIES
    CXX_STANDARD 17
    CXX_STANDARD_REQUIRED ON
    CXX_EXTENSIONS OFF
)

# Android API 26+ for AAudio
if(ANDROID)
    target_compile_options(musicdaw_audio_engine PRIVATE -D__ANDROID_API__=26)
endif()