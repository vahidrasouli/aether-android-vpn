#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
JNILIBS_ARM64="${ROOT_DIR}/app/src/main/jniLibs/arm64-v8a"
XRAY_REPO="${XRAY_REPO:-https://github.com/XTLS/Xray-core.git}"
XRAY_VERSION="${XRAY_VERSION:-v26.12.22}"
XRAY_EXPECTED_COMMIT="${XRAY_EXPECTED_COMMIT:-cb0b20ee851d7fd68a903756b0c6ae3cd6486349}"
XRAY_BASELINE_RAW_BYTES="${XRAY_BASELINE_RAW_BYTES:-35651842}"
XRAY_MIN_SAVING_BYTES="${XRAY_MIN_SAVING_BYTES:-1048576}"
XRAY_SRC_DIR="${XRAY_SRC_DIR:-${ROOT_DIR}/native/xray-core}"

echo "[*] Building official XTLS/Xray-core (${XRAY_VERSION}) for ARM64 (android/arm64)..."

if ! command -v go >/dev/null 2>&1; then
  echo "[!] FATAL: 'go' toolchain not found on PATH." >&2
  exit 1
fi

mkdir -p "${JNILIBS_ARM64}"

if [ -d "${XRAY_SRC_DIR}/.git" ]; then
  CURRENT_REMOTE="$(git -C "${XRAY_SRC_DIR}" remote get-url origin 2>/dev/null || true)"
  CURRENT_TAG="$(git -C "${XRAY_SRC_DIR}" describe --tags --exact-match 2>/dev/null || true)"
  if [ "${CURRENT_REMOTE}" != "${XRAY_REPO}" ] || [ "${CURRENT_TAG}" != "${XRAY_VERSION}" ]; then
    echo "[*] Stale or mismatched Xray-core clone detected (${CURRENT_REMOTE} @ ${CURRENT_TAG}). Re-cloning..."
    rm -rf "${XRAY_SRC_DIR}"
  fi
fi

if [ ! -d "${XRAY_SRC_DIR}/main" ]; then
  echo "[*] Cloning ${XRAY_REPO} (tag: ${XRAY_VERSION}, depth 1)..."
  mkdir -p "$(dirname "${XRAY_SRC_DIR}")"
  git -c core.longpaths=true clone --depth 1 --branch "${XRAY_VERSION}" "${XRAY_REPO}" "${XRAY_SRC_DIR}"
fi

pushd "${XRAY_SRC_DIR}" >/dev/null

# Verify pinned Xray-core tag commit SHA
ACTUAL_COMMIT="$(git rev-parse HEAD)"
if [ "${ACTUAL_COMMIT}" != "${XRAY_EXPECTED_COMMIT}" ]; then
  echo "[!] ERROR: Xray-core commit mismatch for ${XRAY_VERSION}: expected ${XRAY_EXPECTED_COMMIT}, got ${ACTUAL_COMMIT}" >&2
  exit 1
fi
echo "[+] Verified Xray-core ${XRAY_VERSION} commit SHA: ${ACTUAL_COMMIT}"

# Apply modular DPI Evasion patch (pinned to Xray-core v26.12.22)
DPI_PATCH_DIR="${ROOT_DIR}/patches/xray"
EXPECTED_XRAY_VERSION="v26.12.22"
if [ -d "${DPI_PATCH_DIR}" ]; then
  if [ "${XRAY_VERSION}" != "${EXPECTED_XRAY_VERSION}" ]; then
    echo "[!] ERROR: DPI Evasion patch expects Xray-core ${EXPECTED_XRAY_VERSION}, got ${XRAY_VERSION}. Re-verify patches/xray/apply-hook.patch before building." >&2
    exit 1
  fi
  echo "[*] Applying modular DPI Evasion patch..."
  shopt -s nullglob
  DPI_GO_FILES=("${DPI_PATCH_DIR}"/dpi_*.go)
  DPI_TEST_FILES=("${DPI_PATCH_DIR}"/dpi_*_test.go)
  shopt -u nullglob
  if [ ${#DPI_GO_FILES[@]} -eq 0 ]; then
    echo "[!] ERROR: No patches/xray/dpi_*.go files found!" >&2
    exit 1
  fi
  if [ ${#DPI_TEST_FILES[@]} -eq 0 ]; then
    echo "[!] ERROR: No patches/xray/dpi_*_test.go files found!" >&2
    exit 1
  fi
  cp -f "${DPI_GO_FILES[@]}" "transport/internet/"
  cp -f "${DPI_TEST_FILES[@]}" "transport/internet/"
  echo "[*] Copied ${#DPI_GO_FILES[@]} Go file(s) (incl. ${#DPI_TEST_FILES[@]} test file(s)) into transport/internet/."
  if [ -f "${DPI_PATCH_DIR}/api_loop.go" ]; then
    cp -f "${DPI_PATCH_DIR}/api_loop.go" "main/"
    cp -f "${DPI_PATCH_DIR}/api_loop_test.go" "main/"
    echo "[*] Copied api_loop.go + api_loop_test.go into main/."
  fi
  if [ -d "${DPI_PATCH_DIR}/slim" ]; then
    cp -f "${DPI_PATCH_DIR}/slim/creators.go" "core/creators.go"
    cp -f "${DPI_PATCH_DIR}/slim/transports.go" "core/transports.go"
    cp -f "${DPI_PATCH_DIR}/slim/commands.go" "main/commands/all/commands.go"
    echo "[*] Applied slim Xray-core registries (core/creators.go, core/transports.go, main/commands/all/commands.go)."
  fi
  if git apply --reverse --check "${DPI_PATCH_DIR}/apply-hook.patch" >/dev/null 2>&1; then
    echo "[*] DPI Evasion hook already applied."
  elif git apply --check "${DPI_PATCH_DIR}/apply-hook.patch" >/dev/null 2>&1; then
    git apply "${DPI_PATCH_DIR}/apply-hook.patch"
    echo "[+] Applied DPI Evasion hook cleanly."
  else
    echo "[!] ERROR: Failed to apply patches/xray/apply-hook.patch — upstream Xray-core context shifted!" >&2
    exit 1
  fi
fi

echo "[*] Running host unit tests for DPI Evasion (with -race)..."
GOTOOLCHAIN=local CGO_ENABLED=1 go test -race -count=1 ./transport/internet -run TestDpiEvasion
if [ -f "main/api_loop_test.go" ]; then
  GOTOOLCHAIN=local CGO_ENABLED=1 go test -race -count=1 ./main -run TestAPILoop
  echo "[+] Host TestAPILoop (-race) passed."
fi
echo "[+] Host TestDpiEvasion (-race) passed."

echo "[*] Running short DpiEvasion benchmarks..."
GOTOOLCHAIN=local CGO_ENABLED=1 go test -run=^$ -bench=^BenchmarkDpiEvasion -benchmem -benchtime=50ms ./transport/internet
echo "[+] DpiEvasion benchmarks completed."

echo "[*] Running short DpiEvasion fuzz checks..."
GOTOOLCHAIN=local CGO_ENABLED=1 go test -run=^$ -fuzz=^FuzzDpiEvasionClientHelloStream$ -fuzztime=2s ./transport/internet
GOTOOLCHAIN=local CGO_ENABLED=1 go test -run=^$ -fuzz=^FuzzDpiEvasionDecoySpec$ -fuzztime=2s ./transport/internet
echo "[+] DpiEvasion fuzz checks completed."

LDFLAGS="-s -w -buildid= -X github.com/xtls/xray-core/core.build=${XRAY_VERSION#v}"
if go version | grep -qE "go1\.(2[3-9]|[3-9][0-9])"; then
  LDFLAGS="${LDFLAGS} -checklinkname=0"
fi

if [ -f "${DPI_PATCH_DIR}/slim/smoke-test.sh" ]; then
  HOST_XRAY="$(mktemp -u)/xray-host"
  mkdir -p "$(dirname "${HOST_XRAY}")"
  echo "[*] Building host Xray-core binary for config-acceptance smoke test..."
  GOTOOLCHAIN=local CGO_ENABLED=0 go build -trimpath -ldflags="${LDFLAGS}" -o "${HOST_XRAY}" ./main
  bash "${DPI_PATCH_DIR}/slim/smoke-test.sh" "${HOST_XRAY}"
  rm -rf "$(dirname "${HOST_XRAY}")"
fi

export GOOS=android
export GOARCH=arm64
export CGO_ENABLED=0
export GOTOOLCHAIN=local

OUTPUT_SO="${JNILIBS_ARM64}/libxray.so"

echo "[*] Compiling ./main for android/arm64..."
go build -trimpath -ldflags="${LDFLAGS}" -o "${OUTPUT_SO}" ./main

chmod 755 "${OUTPUT_SO}"

popd >/dev/null

RAW_BYTES="$(stat -c%s "${OUTPUT_SO}" 2>/dev/null || wc -c < "${OUTPUT_SO}")"
SAVING_BYTES=$((XRAY_BASELINE_RAW_BYTES - RAW_BYTES))
echo "[*] SLIM_MEASURE: baseline_raw=${XRAY_BASELINE_RAW_BYTES} slim_raw=${RAW_BYTES} saving_bytes=${SAVING_BYTES} min_gate=${XRAY_MIN_SAVING_BYTES}"
if [ "${SAVING_BYTES}" -lt "${XRAY_MIN_SAVING_BYTES}" ]; then
  echo "[!] SLIM_GATE_FAIL: raw saving ${SAVING_BYTES} B < ${XRAY_MIN_SAVING_BYTES} B (1 MiB) — stopping per measurement gate!" >&2
  exit 1
fi
echo "[+] SLIM_GATE_PASS: raw saving ${SAVING_BYTES} B >= ${XRAY_MIN_SAVING_BYTES} B"

echo "[+] Successfully compiled ARM64 libxray.so:"
ls -lh "${OUTPUT_SO}"
file "${OUTPUT_SO}" || true

if command -v readelf >/dev/null 2>&1; then
  echo "[*] Verifying 16KB ELF PT_LOAD alignment for libxray.so..."
  readelf -l "${OUTPUT_SO}" | grep LOAD || true
  if readelf -l "${OUTPUT_SO}" | grep LOAD | grep -q "0x1000$"; then
    echo "[!] ERROR: libxray.so has 4KB (0x1000) PT_LOAD alignment instead of >=16KB" >&2
    exit 1
  fi
  echo "[+] Verified: libxray.so satisfies 16KB ELF alignment."

  echo "[*] Checking DT_NEEDED entries for libxray.so..."
  readelf -d "${OUTPUT_SO}" | grep "(NEEDED)" || echo "  (static / no DT_NEEDED entries)"
fi
