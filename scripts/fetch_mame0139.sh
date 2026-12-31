#!/usr/bin/env bash
set -euo pipefail

# AFBN MAME — Verifiable official MAME 0.139 source downloader
# Official release tag: https://github.com/mamedev/mame/releases/tag/mame0139
# Official source zip:  https://github.com/mamedev/mame/releases/download/mame0139/mame0139s.zip

MAME_VERSION="0.139"
MAME_TAG="mame0139"
MAME_URL="https://github.com/mamedev/mame/releases/download/${MAME_TAG}/mame0139s.zip"
TARGET_DIR="${1:-app/src/main/cpp/mame0139}"
CACHE_DIR="${MAME_CACHE_DIR:-.mame_cache}"
ARCHIVE_PATH="${CACHE_DIR}/mame0139s.zip"
EXPECTED_SHA256="${MAME0139_EXPECTED_SHA256:-}"

mkdir -p "${CACHE_DIR}"

if [[ -f "${TARGET_DIR}/src/emu/emu.h" && -f "${TARGET_DIR}/src/mame/mamedriv.c" ]]; then
  echo "[AFBN] MAME ${MAME_VERSION} already extracted at ${TARGET_DIR}"
  exit 0
fi

echo "[AFBN] Downloading official MAME ${MAME_VERSION} source from ${MAME_URL}"
curl -fL --retry 3 --retry-delay 5 --connect-timeout 30 \
  -o "${ARCHIVE_PATH}" \
  "${MAME_URL}"

ACTUAL_SHA256="$(sha256sum "${ARCHIVE_PATH}" | awk '{print $1}')"
echo "[AFBN] Downloaded archive SHA-256: ${ACTUAL_SHA256}"

if [[ -n "${EXPECTED_SHA256}" ]]; then
  if [[ "${ACTUAL_SHA256}" != "${EXPECTED_SHA256}" ]]; then
    echo "[AFBN][ERROR] SHA-256 mismatch!"
    echo "  Expected: ${EXPECTED_SHA256}"
    echo "  Actual:   ${ACTUAL_SHA256}"
    exit 1
  fi
  echo "[AFBN] SHA-256 verified against expected checksum."
else
  echo "[AFBN][WARN] MAME0139_EXPECTED_SHA256 not set. Pin this verified hash in CI secrets/vars:"
  echo "             MAME0139_EXPECTED_SHA256=${ACTUAL_SHA256}"
fi

echo "[AFBN] Testing ZIP archive integrity..."
unzip -tq "${ARCHIVE_PATH}"

TMP_EXTRACT="$(mktemp -d)"
cleanup() {
  rm -rf "${TMP_EXTRACT}"
}
trap cleanup EXIT

echo "[AFBN] Extracting source archive safely..."
unzip -q "${ARCHIVE_PATH}" -d "${TMP_EXTRACT}"

# Some MAME 0.139 archives contain a nested source zip (mame.zip) or extract directly.
if [[ -f "${TMP_EXTRACT}/mame.zip" && ! -f "${TMP_EXTRACT}/src/emu/emu.h" ]]; then
  echo "[AFBN] Found nested mame.zip — verifying and extracting..."
  unzip -tq "${TMP_EXTRACT}/mame.zip"
  unzip -q "${TMP_EXTRACT}/mame.zip" -d "${TMP_EXTRACT}/inner"
  SRC_ROOT="${TMP_EXTRACT}/inner"
elif [[ -d "${TMP_EXTRACT}/src/emu" ]]; then
  SRC_ROOT="${TMP_EXTRACT}"
else
  # Find directory holding src/emu/emu.h (handles optional top-level folder)
  FOUND_EMU="$(find "${TMP_EXTRACT}" -maxdepth 4 -path "*/src/emu/emu.h" | head -n 1 || true)"
  if [[ -z "${FOUND_EMU}" ]]; then
    echo "[AFBN][ERROR] Could not locate src/emu/emu.h inside official archive."
    exit 1
  fi
  SRC_ROOT="$(dirname "$(dirname "$(dirname "${FOUND_EMU}")")")"
fi

# Verify authentic MAME 0.139 markers
for marker in \
  "src/emu/emu.h" \
  "src/emu/mame.c" \
  "src/emu/audit.c" \
  "src/emu/fileio.c" \
  "src/mame/mamedriv.c" \
  "src/lib/util/chd.c" \
  "src/lib/util/unzip.c" \
  "makefile"; do
  if [[ ! -f "${SRC_ROOT}/${marker}" ]]; then
    echo "[AFBN][ERROR] Missing expected MAME 0.139 file: ${marker}"
    exit 1
  fi
done

# Confirm version marker inside src/version.c when available
if [[ -f "${SRC_ROOT}/src/version.c" ]]; then
  if ! grep -q "0.139" "${SRC_ROOT}/src/version.c"; then
    echo "[AFBN][ERROR] src/version.c does not match MAME 0.139!"
    exit 1
  fi
  echo "[AFBN] Confirmed MAME version 0.139 in src/version.c"
fi

rm -rf "${TARGET_DIR}"
mkdir -p "$(dirname "${TARGET_DIR}")"
mv "${SRC_ROOT}" "${TARGET_DIR}"
echo "${ACTUAL_SHA256}  mame0139s.zip" > "${TARGET_DIR}/.afbn_source_sha256"

echo "[AFBN] Authentic MAME 0.139 source ready at ${TARGET_DIR}"
