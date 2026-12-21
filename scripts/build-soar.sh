#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
JNILIBS_ARM64="${ROOT_DIR}/app/src/main/jniLibs/arm64-v8a"
WRAPPER_DIR="${ROOT_DIR}/soar-rs-wrapper"
OUTPUT_SO="${JNILIBS_ARM64}/libsoar.so"
BUILD_JOBS="${BUILD_JOBS:-2}"
ANDROID_API="${ANDROID_API:-26}"

echo "[*] Building soar-rs-wrapper (github.com/getlantern/soar-rs) for ARM64 (arm64-v8a, -j ${BUILD_JOBS})..."

if [ -z "${ANDROID_NDK_HOME:-}" ]; then
  echo "[!] ANDROID_NDK_HOME is not set. Point it to your Android NDK." >&2
  exit 1
fi

command -v cargo-ndk >/dev/null 2>&1 || {
  echo "[!] cargo-ndk not found. Install with: cargo install cargo-ndk" >&2
  exit 1
}

mkdir -p "${JNILIBS_ARM64}"

pushd "${WRAPPER_DIR}" >/dev/null

rustup target add aarch64-linux-android >/dev/null 2>&1 || true

RUSTFLAGS="-C link-arg=-Wl,-z,max-page-size=16384 -C link-arg=-Wl,-z,defs ${RUSTFLAGS:-}" cargo ndk \
  -t arm64-v8a \
  -p "${ANDROID_API}" \
  build --release --bin soar -j "${BUILD_JOBS}"

BUILT_BIN="${WRAPPER_DIR}/target/aarch64-linux-android/release/soar"
if [ ! -s "${BUILT_BIN}" ]; then
  echo "[!] FATAL: expected compiled binary not found at ${BUILT_BIN}" >&2
  exit 1
fi

cp -f "${BUILT_BIN}" "${OUTPUT_SO}"
chmod 755 "${OUTPUT_SO}"

popd >/dev/null

echo "[+] Successfully compiled ARM64 Rust libsoar.so:"
ls -lh "${OUTPUT_SO}"
file "${OUTPUT_SO}" || true

if command -v readelf >/dev/null 2>&1; then
  echo "[*] Verifying 16KB ELF PT_LOAD alignment for libsoar.so..."
  readelf -l "${OUTPUT_SO}" | grep LOAD || true
  if readelf -l "${OUTPUT_SO}" | grep LOAD | grep -q "0x1000$"; then
    echo "[!] ERROR: libsoar.so has 4KB (0x1000) PT_LOAD alignment instead of >=16KB" >&2
    exit 1
  fi
  echo "[+] Verified: libsoar.so satisfies 16KB ELF alignment."
fi
