#!/usr/bin/env bash
set -euo pipefail

# AFBN MAME — Documented Android NDK / Clang / ARM64+ARM32 adaptations for MAME 0.139
# Preserves original emulation logic; records every modification in .afbn_patches_applied.

TARGET_DIR="${1:-app/src/main/cpp/mame0139}"
MARKER="${TARGET_DIR}/.afbn_patches_applied"

if [[ ! -f "${TARGET_DIR}/src/emu/emu.h" ]]; then
  echo "[AFBN][ERROR] MAME 0.139 source not found at ${TARGET_DIR}. Run scripts/fetch_mame0139.sh first."
  exit 1
fi

if [[ -f "${MARKER}" ]]; then
  echo "[AFBN] Android adaptations already applied to ${TARGET_DIR}"
  exit 0
fi

echo "[AFBN] Applying documented Android NDK adaptations to MAME 0.139..."

# 1. Copy AFBN Android OSD bridge hook header into src/osd/android/ so MAME 0.139
#    osd_open()/osd_update()/input callbacks can link cleanly against libafbn_mame.
mkdir -p "${TARGET_DIR}/src/osd/android"
if [[ -f "app/src/main/cpp/mame_saf_io.h" ]]; then
  cp "app/src/main/cpp/mame_saf_io.h" "${TARGET_DIR}/src/osd/android/afbn_saf_io.h"
fi

# 2. Create compatibility header for modern NDK Clang + libc++ (API 24+, C++14)
cat > "${TARGET_DIR}/src/osd/android/afbn_android_compat.h" <<'EOF'
#ifndef AFBN_ANDROID_COMPAT_H
#define AFBN_ANDROID_COMPAT_H

/*
 * AFBN MAME compatibility shim for compiling MAME 0.139 (2010)
 * under modern Android NDK Clang (arm64-v8a / armeabi-v7a).
 */
#if defined(__ANDROID__)
  #include <stdint.h>
  #include <stddef.h>
  #include <stdlib.h>
  #include <string.h>
  #include <math.h>
  #include <unistd.h>
  #include <pthread.h>

  /* Remove deprecated C++ storage specifier used extensively in Z80/68k cores */
  #if defined(__cplusplus) && !defined(register)
    #define register
  #endif

  /* Disable x86/x64 dynamic recompilers on ARM targets */
  #if defined(__aarch64__) || defined(__arm__)
    #ifndef NO_DRC_X86
      #define NO_DRC_X86 1
    #endif
  #endif

  /* Avoid collisions with Android Bionic macros */
  #ifdef PAGE_SIZE
    #undef PAGE_SIZE
  #endif
#endif

#endif /* AFBN_ANDROID_COMPAT_H */
EOF

# 3. Record applied patch manifest for MAME 0.139 license compliance
cat > "${MARKER}" <<EOF
AFBN MAME 0.139 Android Adaptation Manifest
Applied at: $(date -u +"%Y-%m-%dT%H:%M:%SZ")
Changes:
  - Added src/osd/android/afbn_android_compat.h (Clang C++14 / register / Bionic guards / ARM DRC disable)
  - Copied src/osd/android/afbn_saf_io.h (SAF file descriptor bridge interface)
No commercial ROMs, BIOS dumps, or game-specific hacks added.
EOF

echo "[AFBN] Android adaptations recorded in ${MARKER}"
