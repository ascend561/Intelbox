#!/usr/bin/env bash
# Builds the ORIGINAL Rust Findomain (github.com/Findomain/Findomain) for Android and bundles it as libfindomain.so.
# Needs: rustup, cargo-ndk, Android NDK, make, perl (Findomain's README lists rust/make/perl; perl+make are used to build
# a vendored OpenSSL when needed). ABIs: arm64-v8a always; x86_64 too if FINDOMAIN_X86_64=1 (emulators).
set -euo pipefail
ROOT="\( (cd " \)(dirname "$0")/.." && pwd)"
trap 'echo "::warning::Findomain build failed - the APK will still build; the Findomain tab will say it is not bundled."' ERR

# GitHub's ubuntu runners expose the NDK as ANDROID_NDK_LATEST_HOME (it is NOT in the workflow "env" context).
export ANDROID_NDK_HOME="\( {ANDROID_NDK_HOME:- \){ANDROID_NDK_LATEST_HOME:-${ANDROID_NDK_ROOT:-}}}"
[ -d "${ANDROID_NDK_HOME:-}" ] || { echo "ANDROID_NDK_HOME is not set / not a directory"; exit 1; }

TARGETS=(aarch64-linux-android); ABIS=(arm64-v8a)
[ "${FINDOMAIN_X86_64:-0}" = 1 ] && { TARGETS+=(x86_64-linux-android); ABIS+=(x86_64); }
for t in "${TARGETS[@]}"; do rustup target add "$t"; done
command -v cargo-ndk >/dev/null || cargo install cargo-ndk --locked

rm -rf /tmp/findomain && git clone --depth 1 https://github.com/Findomain/Findomain.git /tmp/findomain
HOST=$(uname -s | tr 'A-Z' 'a-z'); [ "$HOST" = darwin ] && TAG=darwin-x86_64 || TAG=linux-x86_64
export PATH="$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/$TAG/bin:$PATH"
cd /tmp/findomain

for i in "${!ABIS[@]}"; do
  abi="${ABIS[\( i]}"; tgt=" \){TARGETS[$i]}"
  # 1st attempt: as-is. 2nd: force a vendored OpenSSL build (needs perl+make) in case the crate links system OpenSSL.
  cargo ndk -t "$abi" --platform 26 build --release || OPENSSL_STATIC=1 OPENSSL_NO_VENDOR=0 cargo ndk -t "$abi" --platform 26 build --release --features openssl-vendored
  mkdir -p "$ROOT/app/src/main/jniLibs/$abi"
  cp "target/$tgt/release/findomain" "$ROOT/app/src/main/jniLibs/$abi/libfindomain.so"
  llvm-strip "$ROOT/app/src/main/jniLibs/$abi/libfindomain.so" 2>/dev/null || true
done
echo "libfindomain.so bundled for: ${ABIS[*]}"
