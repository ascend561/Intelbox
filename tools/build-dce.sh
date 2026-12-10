#!/usr/bin/env bash
# Builds the ORIGINAL DiscordChatExporter.Cli (C#) so it can run inside the app on Android:
#   1. dce-launcher.c  -> app/src/main/jniLibs/arm64-v8a/libdcelauncher.so   (PIE executable, lives in nativeLibraryDir)
#   2. DiscordChatExporter.Cli, self-contained linux-bionic-arm64 on .NET 8 + NDK OpenSSL
#                      -> app/src/main/assets/dce/dce-bionic-arm64.zip       (unpacked to filesDir, dlopen()ed by the launcher)
# Why .NET 8: .NET 9+ segfaults on linux-bionic (dotnet/runtime #111071, #117547, #136036); .NET 8 works. So this picks the
# newest DCE release that still targets net8.0, or (if none) force-builds the newest release with TargetFramework=net8.0.
<<<<<<< HEAD
# Needs: dotnet SDKs 8/9/10 (the checked-out tag's global.json decides which), NDK, git, zip, curl, unzip.
# Env: DCE_REF = tag/branch to build (skips auto-pick), DCE_FORCE_NET8=1 to force-retarget DCE_REF to net8.0.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
trap 'echo "::warning::DiscordChatExporter (C#) build failed - the app will use the Kotlin exporter instead."' ERR

export ANDROID_NDK_HOME="${ANDROID_NDK_HOME:-${ANDROID_NDK_LATEST_HOME:-${ANDROID_NDK_ROOT:-}}}"
[ -d "${ANDROID_NDK_HOME:-}" ] || { echo "ANDROID_NDK_HOME is not set / not a directory"; exit 1; }
HOST=$(uname -s | tr 'A-Z' 'a-z'); [ "$HOST" = darwin ] && TAG=darwin-x86_64 || TAG=linux-x86_64
CC="$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/$TAG/bin/aarch64-linux-android26-clang"

# ---- 1. launcher --------------------------------------------------------------------------------------------------
mkdir -p "$ROOT/app/src/main/jniLibs/arm64-v8a"
"$CC" -O2 -pie -Wl,-z,max-page-size=16384 -o "$ROOT/app/src/main/jniLibs/arm64-v8a/libdcelauncher.so" "$ROOT/tools/dce-launcher.c" -ldl
echo "launcher built"

# ---- 2. pick a DCE revision ---------------------------------------------------------------------------------------
REPO=https://github.com/Tyrrrz/DiscordChatExporter.git
rm -rf /tmp/dce /tmp/dce-out
git clone --quiet --filter=blob:none --no-checkout "$REPO" /tmp/dce
cd /tmp/dce
FORCE="${DCE_FORCE_NET8:-0}"; REF="${DCE_REF:-}"
has_net8() {  # does tag $1 target net8.0?
  local c; c="$(git show "$1:DiscordChatExporter.Cli/DiscordChatExporter.Cli.csproj" 2>/dev/null || true; git show "$1:Directory.Build.props" 2>/dev/null || true)"
  grep -q 'net8\.0' <<<"$c"
}
if [ -z "$REF" ]; then
  TAGS="$(git tag --sort=-v:refname | grep -E '^v?[0-9]+\.[0-9]+(\.[0-9]+)?$' | head -60 || true)"
  for t in $TAGS; do
    if has_net8 "$t"; then REF="$t"; break; fi
  done
  if [ -z "$REF" ]; then
    REF="$(head -1 <<<"$TAGS")"; FORCE=1
    echo "::warning::no DCE release targets net8.0; force-retargeting $REF"
  fi
fi
echo "Building DiscordChatExporter $REF (force net8: $FORCE)"
git checkout --quiet "$REF"

EXTRA=(); [ "$FORCE" = 1 ] && EXTRA+=(-p:TargetFramework=net8.0 -p:TargetFrameworks=net8.0)
dotnet publish DiscordChatExporter.Cli -c Release -r linux-bionic-arm64 --self-contained true "${EXTRA[@]}" \
  -p:PublishSingleFile=false -p:PublishTrimmed=false -p:PublishAot=false -p:DebugType=None -p:DebugSymbols=false \
  -p:InvariantGlobalization=true -p:UseAppHost=false -o /tmp/dce-out
=======
# Needs: dotnet SDK 8 (and 10 for the forced path), NDK, git, zip, curl, unzip.
# Env: DCE_REF = tag/branch to build (skips auto-pick), DCE_FORCE_NET8=1 to force-retarget DCE_REF to net8.0.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
trap 'echo "::warning::DiscordChatExporter (C#) build failed - the app will use the Kotlin exporter instead."' ERR

export ANDROID_NDK_HOME="${ANDROID_NDK_HOME:-${ANDROID_NDK_LATEST_HOME:-${ANDROID_NDK_ROOT:-}}}"
[ -d "${ANDROID_NDK_HOME:-}" ] || { echo "ANDROID_NDK_HOME is not set / not a directory"; exit 1; }
HOST=$(uname -s | tr 'A-Z' 'a-z'); [ "$HOST" = darwin ] && TAG=darwin-x86_64 || TAG=linux-x86_64
CC="$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/$TAG/bin/aarch64-linux-android26-clang"

# ---- 1. launcher --------------------------------------------------------------------------------------------------
mkdir -p "$ROOT/app/src/main/jniLibs/arm64-v8a"
"$CC" -O2 -pie -Wl,-z,max-page-size=16384 -o "$ROOT/app/src/main/jniLibs/arm64-v8a/libdcelauncher.so" "$ROOT/tools/dce-launcher.c" -ldl
echo "launcher built"

# ---- 2. pick a DCE revision ---------------------------------------------------------------------------------------
REPO=https://github.com/Tyrrrz/DiscordChatExporter.git
rm -rf /tmp/dce /tmp/dce-out
git clone --quiet --filter=blob:none --no-checkout "$REPO" /tmp/dce
cd /tmp/dce
FORCE="${DCE_FORCE_NET8:-0}"; REF="${DCE_REF:-}"
if [ -z "$REF" ]; then
  for t in $(git tag --sort=-v:refname | grep -E '^v?[0-9]+\.[0-9]+(\.[0-9]+)?$' | head -80); do
    if { git show "$t:DiscordChatExporter.Cli/DiscordChatExporter.Cli.csproj"; git show "$t:Directory.Build.props"; } 2>/dev/null | grep -q 'net8\.0'; then REF="$t"; break; fi
  done
  if [ -z "$REF" ]; then
    REF=$(git tag --sort=-v:refname | grep -E '^v?[0-9]+\.[0-9]+(\.[0-9]+)?$' | head -1); FORCE=1
    echo "::warning::no DCE release targets net8.0; force-retargeting $REF"
  fi
fi
echo "Building DiscordChatExporter $REF (force net8: $FORCE)"
git checkout --quiet "$REF"

EXTRA=(); [ "$FORCE" = 1 ] && EXTRA+=(-p:TargetFramework=net8.0 -p:TargetFrameworks=net8.0)
dotnet publish DiscordChatExporter.Cli -c Release -r linux-bionic-arm64 --self-contained true "${EXTRA[@]}" \
  -p:PublishSingleFile=false -p:PublishTrimmed=false -p:PublishAot=false -p:DebugType=None -p:DebugSymbols=false \
  -p:InvariantGlobalization=true -p:UseAppHost=true -o /tmp/dce-out
>>>>>>> branch 'master' of https://github.com/ascend561/Intelbox.git
[ -f /tmp/dce-out/DiscordChatExporter.Cli.dll ] || { echo "publish produced no DiscordChatExporter.Cli.dll"; exit 1; }
[ -f /tmp/dce-out/libhostfxr.so ] && [ -f /tmp/dce-out/libcoreclr.so ] || { echo "self-contained runtime files missing"; exit 1; }
RT=$(grep -ho 'Microsoft.NETCore.App[^"]*[0-9]\+\.[0-9]\+\.[0-9]\+' /tmp/dce-out/*.deps.json | head -1 || true)
echo "ref=$REF forced_net8=$FORCE runtime=${RT:-unknown} built=$(date -u +%FT%TZ)" > /tmp/dce-out/dce-build.txt
case "${RT:-}" in *App*/9.*|*App*/10.*|*App*/11.*) echo "::warning::runtime $RT is .NET 9+, which crashes on linux-bionic" ;; esac

# ---- 3. TLS: bundle Google's prebuilt NDK OpenSSL (best effort) ----------------------------------------------------
for v in 1.1.1q-beta-1 1.1.1l-beta-1; do
  if curl -fsSL "https://maven.google.com/com/android/ndk/thirdparty/openssl/$v/openssl-$v.aar" -o /tmp/openssl.aar; then
    rm -rf /tmp/openssl && mkdir /tmp/openssl && unzip -q /tmp/openssl.aar -d /tmp/openssl
    for l in libssl libcrypto; do
      f=$(find /tmp/openssl -path '*arm64-v8a*' -name "$l.so" | head -1)
      if [ -n "$f" ]; then cp "$f" "/tmp/dce-out/$l.so"; cp "$f" "/tmp/dce-out/$l.so.1.1"; fi
    done
    break
  fi
done
[ -f /tmp/dce-out/libssl.so ] || echo "::warning::no libssl.so bundled; HTTPS from the C# build will not work"

# ---- 4. package ----------------------------------------------------------------------------------------------------
find /tmp/dce-out \( -name '*.pdb' -o -name '*.xml' \) -delete
mkdir -p "$ROOT/app/src/main/assets/dce"
rm -f "$ROOT/app/src/main/assets/dce/dce-bionic-arm64.zip"
(cd /tmp/dce-out && zip -qr "$ROOT/app/src/main/assets/dce/dce-bionic-arm64.zip" .)
ls -lh "$ROOT/app/src/main/assets/dce/dce-bionic-arm64.zip"; cat /tmp/dce-out/dce-build.txt
