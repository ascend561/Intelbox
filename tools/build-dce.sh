#!/usr/bin/env bash
# Builds DiscordChatExporter for Android as a best-effort optional component.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
trap 'echo "::warning::DiscordChatExporter (C#) build failed - the app will use the Kotlin exporter instead."' ERR

export ANDROID_NDK_HOME="${ANDROID_NDK_HOME:-${ANDROID_NDK_LATEST_HOME:-${ANDROID_NDK_ROOT:-}}}"
[ -d "${ANDROID_NDK_HOME:-}" ] || { echo "ANDROID_NDK_HOME is not set / not a directory"; exit 1; }
HOST=$(uname -s | tr 'A-Z' 'a-z'); [ "$HOST" = darwin ] && TAG=darwin-x86_64 || TAG=linux-x86_64
CC="$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/$TAG/bin/aarch64-linux-android26-clang"

mkdir -p "$ROOT/app/src/main/jniLibs/arm64-v8a"
"$CC" -O2 -pie -Wl,-z,max-page-size=16384 \
  -o "$ROOT/app/src/main/jniLibs/arm64-v8a/libdcelauncher.so" "$ROOT/tools/dce-launcher.c" -ldl

echo "launcher built"

REPO=https://github.com/Tyrrrz/DiscordChatExporter.git
rm -rf /tmp/dce /tmp/dce-out
git clone --quiet --filter=blob:none --no-checkout "$REPO" /tmp/dce
cd /tmp/dce

FORCE="${DCE_FORCE_NET8:-0}"; REF="${DCE_REF:-}"
has_net8() {
  local c
  c="$(git show "$1:DiscordChatExporter.Cli/DiscordChatExporter.Cli.csproj" 2>/dev/null || true; git show "$1:Directory.Build.props" 2>/dev/null || true)"
  grep -q 'net8\.0' <<<"$c"
}

if [ -z "$REF" ]; then
  TAGS="$(git tag --sort=-v:refname | grep -E '^v?[0-9]+\.[0-9]+(\.[0-9]+)?$' | head -60 || true)"
  for t in $TAGS; do
    if has_net8 "$t"; then REF="$t"; break; fi
  done
  if [ -z "$REF" ]; then
    REF="$(head -1 <<<"$TAGS")"
    FORCE=1
  fi
fi

echo "Building DiscordChatExporter $REF (force net8: $FORCE)"
git checkout --quiet "$REF"

EXTRA=()
[ "$FORCE" = 1 ] && EXTRA+=(-p:TargetFramework=net8.0 -p:TargetFrameworks=net8.0)

dotnet publish DiscordChatExporter.Cli -c Release -r linux-bionic-arm64 --self-contained true "${EXTRA[@]}" \
  -p:PublishSingleFile=false -p:PublishTrimmed=false -p:PublishAot=false \
  -p:DebugType=None -p:DebugSymbols=false -p:InvariantGlobalization=true \
<<<<<<< HEAD
  -p:UseAppHost=true -p:RuntimeIdentifier=linux-bionic-arm64 -o /tmp/dce-out
=======
  -p:UseAppHost=false -p:RuntimeIdentifier=linux-bionic-arm64 -o /tmp/dce-out
>>>>>>> branch 'master' of https://github.com/ascend561/Intelbox.git

[ -f /tmp/dce-out/DiscordChatExporter.Cli.dll ] || { echo "publish produced no DiscordChatExporter.Cli.dll"; exit 1; }
[ -f /tmp/dce-out/libhostfxr.so ] && [ -f /tmp/dce-out/libcoreclr.so ] || { echo "self-contained runtime files missing"; exit 1; }

RT=$(grep -ho 'Microsoft.NETCore.App[^"]*[0-9]\+\.[0-9]\+\.[0-9]\+' /tmp/dce-out/*.deps.json | head -1 || true)
echo "ref=$REF forced_net8=$FORCE runtime=${RT:-unknown} built=$(date -u +%FT%TZ)" > /tmp/dce-out/dce-build.txt

for v in 1.1.1q-beta-1 1.1.1l-beta-1; do
  if curl -fsSL "https://maven.google.com/com/android/ndk/thirdparty/openssl/$v/openssl-$v.aar" -o /tmp/openssl.aar; then
    rm -rf /tmp/openssl && mkdir /tmp/openssl && unzip -q /tmp/openssl.aar -d /tmp/openssl
    for l in libssl libcrypto; do
      f=$(find /tmp/openssl -path '*arm64-v8a*' -name "$l.so" | head -1)
      [ -n "$f" ] && cp "$f" "/tmp/dce-out/$l.so" && cp "$f" "/tmp/dce-out/$l.so.1.1"
    done
    break
  fi
done

find /tmp/dce-out \( -name '*.pdb' -o -name '*.xml' \) -delete
mkdir -p "$ROOT/app/src/main/assets/dce"
rm -f "$ROOT/app/src/main/assets/dce/dce-bionic-arm64.zip"
(cd /tmp/dce-out && zip -qr "$ROOT/app/src/main/assets/dce/dce-bionic-arm64.zip" .)
ls -lh "$ROOT/app/src/main/assets/dce/dce-bionic-arm64.zip"; cat /tmp/dce-out/dce-build.txt
