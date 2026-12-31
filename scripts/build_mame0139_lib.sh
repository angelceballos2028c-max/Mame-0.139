#!/usr/bin/env bash
set -euo pipefail

# AFBN MAME — Cross-compile authentic MAME 0.139 core archive (libmame0139_core.a)
# using Android NDK Clang for arm64-v8a and armeabi-v7a.
#
# Expected inputs:
#   - app/src/main/cpp/mame0139/  (prepared by fetch_mame0139.sh + patch_mame0139_android.sh)
#   - ANDROID_NDK_HOME or ANDROID_SDK_ROOT/ndk/<version>
#
# Output:
#   - app/src/main/cpp/prebuilt/<abi>/libmame0139_core.a

ABI="${1:-arm64-v8a}"
API_LEVEL="${ANDROID_API_LEVEL:-24}"
MAME_DIR="${MAME_DIR:-app/src/main/cpp/mame0139}"
OUT_DIR="app/src/main/cpp/prebuilt/${ABI}"

if [[ ! -f "${MAME_DIR}/src/emu/emu.h" ]]; then
  echo "[AFBN][ERROR] MAME 0.139 source missing at ${MAME_DIR}"
  exit 1
fi

NDK_PATH="${ANDROID_NDK_HOME:-}"
if [[ -z "${NDK_PATH}" && -n "${ANDROID_SDK_ROOT:-}" && -d "${ANDROID_SDK_ROOT}/ndk" ]]; then
  NDK_PATH="$(find "${ANDROID_SDK_ROOT}/ndk" -mindepth 1 -maxdepth 1 -type d | sort -V | tail -n 1)"
fi
if [[ -z "${NDK_PATH}" || ! -d "${NDK_PATH}" ]]; then
  echo "[AFBN][ERROR] Android NDK not found. Set ANDROID_NDK_HOME."
  exit 1
fi

HOST_TAG="$(uname -s | tr '[:upper:]' '[:lower:]')-x86_64"
TOOLCHAIN="${NDK_PATH}/toolchains/llvm/prebuilt/${HOST_TAG}"
if [[ ! -d "${TOOLCHAIN}" ]]; then
  echo "[AFBN][ERROR] NDK LLVM toolchain not found at ${TOOLCHAIN}"
  exit 1
fi

case "${ABI}" in
  arm64-v8a)
    CLANG_TRIPLE="aarch64-linux-android${API_LEVEL}"
    MAME_PTR64="1"
    ARCH_FLAGS="-march=armv8-a -D__aarch64__=1"
    ;;
  armeabi-v7a)
    CLANG_TRIPLE="armv7a-linux-androideabi${API_LEVEL}"
    MAME_PTR64="0"
    ARCH_FLAGS="-march=armv7-a -mfloat-abi=softfp -mfpu=neon -D__arm__=1"
    ;;
  *)
    echo "[AFBN][ERROR] Unsupported ABI: ${ABI} (expected arm64-v8a or armeabi-v7a)"
    exit 1
    ;;
esac

export CC="${TOOLCHAIN}/bin/${CLANG_TRIPLE}-clang"
export CXX="${TOOLCHAIN}/bin/${CLANG_TRIPLE}-clang++"
export AR="${TOOLCHAIN}/bin/llvm-ar"
export RANLIB="${TOOLCHAIN}/bin/llvm-ranlib"

mkdir -p "${OUT_DIR}"

echo "[AFBN] Building MAME 0.139 core objects for ABI=${ABI} (PTR64=${MAME_PTR64}) using ${CXX}"
echo "[AFBN] Note: Host build tools (m68kmake, verinfo, png2bdc, file2str) compile with host gcc/g++."

# Build using MAME 0.139 makefile with explicit Android cross-compiler overrides.
# Full compilation outputs libmame0139_core.a into ${OUT_DIR}.
COMPAT_HDR="${PWD}/${MAME_DIR}/src/osd/android/afbn_android_compat.h"
JOBS="$(nproc 2>/dev/null || echo 4)"

make -C "${MAME_DIR}" -j"${JOBS}" \
  TARGET=mame \
  SUBTARGET=mame \
  OSD=android \
  PTR64="${MAME_PTR64}" \
  CROSS_BUILD=1 \
  OVERRIDE_CC="${CC}" \
  OVERRIDE_CXX="${CXX}" \
  OVERRIDE_LD="${CXX}" \
  OVERRIDE_AR="${AR}" \
  BUILD_EXPAT=1 \
  BUILD_ZLIB=0 \
  NOWERROR=1 \
  NO_USE_MIDI=1 \
  VERBOSE=0 \
  ARCHOPTS="${ARCH_FLAGS} -fPIC -O2 -fno-strict-aliasing -include ${COMPAT_HDR}" \
  CCOMFLAGS="-DLSB_FIRST=1 -DCRLF=2 -DHAVE_ZLIB=1 -DANDROID_NDK_BUILD=1 -Wno-deprecated-declarations -Wno-narrowing -Wno-implicit-function-declaration" \
  CPPONLYFLAGS="-std=c++14 -fpermissive -Dregister= -Wno-register" \
  OBJ="${PWD}/app/src/main/cpp/build-mame/${ABI}/obj"

# Collect compiled static libraries if makefile produced them
if [[ -f "${PWD}/app/src/main/cpp/build-mame/${ABI}/obj/mame/libemu.a" ]]; then
  echo "[AFBN] Core archives generated for ${ABI}. Copying into ${OUT_DIR}/"
  find "${PWD}/app/src/main/cpp/build-mame/${ABI}/obj" -name "*.a" -exec cp {} "${OUT_DIR}/" \;
fi
