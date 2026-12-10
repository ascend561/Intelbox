#!/usr/bin/env bash
# Builds the original Rust Findomain for Android and bundles it as libfindomain.so.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
trap 'echo "::warning::Findomain build failed - the APK will still build; Findomain will be reported as not bundled."' ERR

export ANDROID_NDK_HOME="${ANDROID_NDK_HOME:-${ANDROID_NDK_LATEST_HOME:-${ANDROID_NDK_ROOT:-}}}"
[ -d "${ANDROID_NDK_HOME:-}" ] || { echo "ANDROID_NDK_HOME is not set / not a directory"; exit 1; }
HOST=$(uname -s | tr 'A-Z' 'a-z'); [ "$HOST" = darwin ] && TAG=darwin-x86_64 || TAG=linux-x86_64
export PATH="$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/$TAG/bin:$PATH"

rustup target add aarch64-linux-android
command -v cargo-ndk >/dev/null || cargo install cargo-ndk --locked

rm -rf /tmp/findomain
git clone --depth 1 https://github.com/Findomain/Findomain.git /tmp/findomain
cd /tmp/findomain

# cargo-ndk 4.1.2 expects the API-level argument to use one of its supported parser values.
# Passing it explicitly is less reliable here than letting cargo-ndk use the NDK default.
build_one() {
  local abi="$1"
  cargo ndk -t "$abi" build --release && return 0

  echo "::warning::plain build for $abi failed; retrying with vendored OpenSSL"
  cargo add openssl --features vendored
  OPENSSL_STATIC=1 cargo ndk -t "$abi" build --release
}

install_one() {
  local abi="$1" rust_target="$2"
  mkdir -p "$ROOT/app/src/main/jniLibs/$abi"
  cp "target/$rust_target/release/findomain" "$ROOT/app/src/main/jniLibs/$abi/libfindomain.so"
  llvm-strip "$ROOT/app/src/main/jniLibs/$abi/libfindomain.so" 2>/dev/null || true
}

build_one arm64-v8a
install_one arm64-v8a aarch64-linux-android
echo "libfindomain.so bundled for arm64-v8a"

if [ "${FINDOMAIN_X86_64:-0}" = 1 ]; then
  trap - ERR
  if rustup target add x86_64-linux-android && build_one x86_64; then
    install_one x86_64 x86_64-linux-android
    echo "and x86_64"
  else
    echo "::warning::x86_64 build skipped"
  fi
fi
