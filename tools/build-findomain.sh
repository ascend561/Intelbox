#!/usr/bin/env bash
<<<<<<< HEAD
# Builds the ORIGINAL Rust Findomain (github.com/Findomain/Findomain) for Android and bundles it as libfindomain.so.
# Needs: rustup, cargo-ndk, Android NDK (ANDROID_NDK_HOME / ANDROID_NDK_LATEST_HOME), make, perl.
# ABIs: arm64-v8a always; x86_64 as well (best effort, for emulators) if FINDOMAIN_X86_64=1.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
trap 'echo "::warning::Findomain build failed - the APK still builds; the Findomain tab will say it is not bundled."' ERR

export ANDROID_NDK_HOME="${ANDROID_NDK_HOME:-${ANDROID_NDK_LATEST_HOME:-${ANDROID_NDK_ROOT:-}}}"
[ -d "${ANDROID_NDK_HOME:-}" ] || { echo "ANDROID_NDK_HOME is not set / not a directory"; exit 1; }
HOST=$(uname -s | tr 'A-Z' 'a-z'); [ "$HOST" = darwin ] && TAG=darwin-x86_64 || TAG=linux-x86_64
export PATH="$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/$TAG/bin:$PATH"

rustup target add aarch64-linux-android
command -v cargo-ndk >/dev/null || cargo install cargo-ndk --locked

rm -rf /tmp/findomain && git clone --depth 1 https://github.com/Findomain/Findomain.git /tmp/findomain
cd /tmp/findomain

build_one() {  # $1 = android abi
  cargo ndk -t "$1" -p 26 build --release && return 0
  echo "::warning::plain build for $1 failed; retrying with a vendored OpenSSL (needs perl + make)"
  grep -q '^openssl' Cargo.toml || cargo add openssl --features vendored
  OPENSSL_STATIC=1 cargo ndk -t "$1" -p 26 build --release
}
install_one() {  # $1 = abi, $2 = rust target
  mkdir -p "$ROOT/app/src/main/jniLibs/$1"
  cp "target/$2/release/findomain" "$ROOT/app/src/main/jniLibs/$1/libfindomain.so"
  llvm-strip "$ROOT/app/src/main/jniLibs/$1/libfindomain.so" 2>/dev/null || true
}

build_one arm64-v8a
install_one arm64-v8a aarch64-linux-android
echo "libfindomain.so bundled for arm64-v8a"

if [ "${FINDOMAIN_X86_64:-0}" = 1 ]; then
  trap - ERR
  if rustup target add x86_64-linux-android && build_one x86_64; then install_one x86_64 x86_64-linux-android; echo "and x86_64"; else echo "::warning::x86_64 build skipped"; fi
fi
=======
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
>>>>>>> branch 'master' of https://github.com/ascend561/Intelbox.git
