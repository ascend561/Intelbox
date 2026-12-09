#!/usr/bin/env bash
set -euo pipefail

ROOT="\( (cd " \)(dirname "$0")/.." && pwd)"
trap 'echo "::warning::Findomain build failed – APK will still build without it."' ERR

# NDK
export ANDROID_NDK_HOME="\( {ANDROID_NDK_HOME:- \){ANDROID_NDK_LATEST_HOME:-${ANDROID_NDK_ROOT:-}}}"
[[ -d "${ANDROID_NDK_HOME:-}" ]] || { echo "ANDROID_NDK_HOME not set"; exit 1; }

# Targets
ABIS=(arm64-v8a)
TARGETS=(aarch64-linux-android)
if [[ "${FINDOMAIN_X86_64:-0}" == 1 ]]; then
  ABIS+=(x86_64)
  TARGETS+=(x86_64-linux-android)
fi

for t in "${TARGETS[@]}"; do
  rustup target add "$t"
done

command -v cargo-ndk >/dev/null || cargo install cargo-ndk --locked

# Clone
rm -rf /tmp/findomain
git clone --depth 1 https://github.com/Findomain/Findomain.git /tmp/findomain

# NDK toolchain on PATH
HOST=$(uname -s | tr '[:upper:]' '[:lower:]')
TAG=$([ "$HOST" = darwin ] && echo darwin-x86_64 || echo linux-x86_64)
export PATH="$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/$TAG/bin:$PATH"

cd /tmp/findomain

# Build each ABI
for i in "${!ABIS[@]}"; do
  abi="${ABIS[$i]}"
  target="${TARGETS[$i]}"

  echo "Building for $abi..."
  cargo ndk -t "$abi" --platform 26 build --release \
    || OPENSSL_STATIC=1 OPENSSL_NO_VENDOR=0 \
       cargo ndk -t "$abi" --platform 26 build --release --features openssl-vendored

  mkdir -p "$ROOT/app/src/main/jniLibs/$abi"
  cp "target/$target/release/findomain" "$ROOT/app/src/main/jniLibs/$abi/libfindomain.so"
  llvm-strip "$ROOT/app/src/main/jniLibs/$abi/libfindomain.so" 2>/dev/null || true
done

echo "Done: ${ABIS[*]}"
