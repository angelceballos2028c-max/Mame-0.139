cmake_minimum_required(VERSION 3.22.1)
project(afbn_mame LANGUAGES C CXX)

# AFBN MAME — Authentic MAME 0.139 Android NDK / CMake Integration
# Targets: arm64-v8a (PTR64=1) and armeabi-v7a (PTR64=0)
# Official source must be fetched via scripts/fetch_mame0139.sh into:
#   app/src/main/cpp/mame0139/

set(CMAKE_CXX_STANDARD 14)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

set(MAME_ROOT "${CMAKE_CURRENT_SOURCE_DIR}/mame0139")
set(MAME_EMU_HEADER "${MAME_ROOT}/src/emu/emu.h")
set(MAME_PREBUILT_DIR "${CMAKE_CURRENT_SOURCE_DIR}/prebuilt/${ANDROID_ABI}")
set(MAME_EMU_ARCHIVE "${MAME_PREBUILT_DIR}/libemu.a")

option(MAME_0139_AVAILABLE "MAME 0.139 source tree present" OFF)

if(NOT EXISTS "${MAME_EMU_HEADER}")
    message(FATAL_ERROR
        "AFBN MAME: Missing authentic MAME 0.139 source tree at ${MAME_ROOT}. "
        "Run scripts/fetch_mame0139.sh first. Refusing to build a fake core.")
endif()

add_library(afbn_mame SHARED
    mame_jni.cpp
    mame_osd_android.cpp
    mame_saf_io.cpp
)

target_include_directories(afbn_mame PRIVATE
    "${CMAKE_CURRENT_SOURCE_DIR}"
    "${MAME_ROOT}/src"
    "${MAME_ROOT}/src/emu"
    "${MAME_ROOT}/src/lib/util"
    "${MAME_ROOT}/src/mame"
    "${MAME_ROOT}/src/osd"
    "${MAME_ROOT}/src/osd/android"
)

# Determine pointer width from target ABI
if(ANDROID_ABI STREQUAL "arm64-v8a")
    set(AFBN_PTR64 1)
    set(AFBN_ARCH_FLAGS -march=armv8-a -DNO_DRC_X86=1)
elseif(ANDROID_ABI STREQUAL "armeabi-v7a")
    set(AFBN_PTR64 0)
    set(AFBN_ARCH_FLAGS -march=armv7-a -mfloat-abi=softfp -mfpu=neon -DNO_DRC_X86=1)
else()
    set(AFBN_PTR64 $<IF:$<EQUAL:${CMAKE_SIZEOF_VOID_P},8>,1,0>)
    set(AFBN_ARCH_FLAGS "")
endif()

target_compile_definitions(afbn_mame PRIVATE
    MAME_0139_AVAILABLE=1
    ANDROID_NDK_BUILD=1
    LSB_FIRST=1
    PTR64=${AFBN_PTR64}
    CRLF=2
    NO_OPENGL_OSD=1
    HAVE_ZLIB=1
)

# Only mark AFBN_REAL_MAME_LINKED=1 when real prebuilt MAME 0.139 static archives exist.
# This prevents Kotlin from ever showing the core as FUNCTIONAL on a partial/header-only build.
if(EXISTS "${MAME_EMU_ARCHIVE}")
    message(STATUS "AFBN MAME: Linking authentic MAME 0.139 core archives for ${ANDROID_ABI}")
    target_compile_definitions(afbn_mame PRIVATE AFBN_REAL_MAME_LINKED=1)
    file(GLOB MAME_CORE_ARCHIVES "${MAME_PREBUILT_DIR}/*.a")
    target_link_libraries(afbn_mame
        -Wl,--start-group
        ${MAME_CORE_ARCHIVES}
        -Wl,--end-group
    )
else()
    message(WARNING
        "AFBN MAME: Prebuilt MAME 0.139 archive not found at ${MAME_EMU_ARCHIVE}. "
        "Building JNI bridge in NON-FUNCTIONAL diagnostic mode (nativeIsCoreFunctional() == false).")
    target_compile_definitions(afbn_mame PRIVATE AFBN_REAL_MAME_LINKED=0)
endif()

target_compile_options(afbn_mame PRIVATE
    -O2
    -fno-strict-aliasing
    -fvisibility=hidden
    -Wno-deprecated-declarations
    -Wno-narrowing
    ${AFBN_ARCH_FLAGS}
)

find_library(log-lib log)
find_library(android-lib android)
find_library(gles2-lib GLESv2)
find_library(egl-lib EGL)
find_library(z-lib z)

target_link_libraries(afbn_mame
    ${log-lib}
    ${android-lib}
    ${gles2-lib}
    ${egl-lib}
    ${z-lib}
)
