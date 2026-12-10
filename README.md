<<<<<<< HEAD
# Intelbox
Material 3 Expressive Android app bundling OSINT tools.

| Tab | Engine | How it runs |
|---|---|---|
| Sherlock · username | original `sherlock-project` | Python (Chaquopy) |
| Sherlock · email *(Intelbox addition)* | original `holehe` | Python (Chaquopy) |
| Sherlock · phone *(Intelbox addition)* | `phonenumbers` offline analysis + original `ignorant` | Python (Chaquopy) |
| GHunt | original `ghunt` v2 CLI (`login` drives menu option 2; `selftest` lists dependency imports) | Python (Chaquopy) |
| CrossLinked | original `crosslinked` CLI | Python (Chaquopy) |
| Findomain | original Rust Findomain | native `libfindomain.so` (cargo-ndk) |
| DiscordChatExporter | original C# `DiscordChatExporter.Cli` (embedded, self-tested) → `libdce.so` → Kotlin exporter | see below |

Email and phone modes are **not part of sherlock-project**; they are Intelbox additions that live under the Sherlock tab
(also available standalone: holehe). Phone input accepts `+33612345678` (country code auto-detected) or a national number
plus the country-code field. Carrier info is the original allocation, not live/ported data. `ignorant` covers only a few sites.

## Build (GitHub Actions)
Push the project to a GitHub repo (Actions enabled) and run **Build Intelbox APK** (or just push). The job:
1. compiles the Kotlin first, so real code errors fail fast;
2. builds Findomain (Rust) and the C# DiscordChatExporter bundle. Both are `continue-on-error`: if one fails, the APK still builds and the tab says it is unbundled;
3. builds the APK, retrying with fewer pip packages if Chaquopy cannot resolve them: all, then without GHunt, then sherlock only, then none. The run summary says which tier succeeded;
4. uploads `Intelbox-debug-apk` (debug-signed, installable).
Inputs: `abis` (default `arm64-v8a`), `build_dce`, `dce_ref`, `dce_force_net8`.
Local Gradle flags: `-Pabis=arm64-v8a`, `-Pskip=ghunt,crosslinked` (groups: sherlock, holehe, ignorant, crosslinked, ghunt, all).
On-device builds: keep the project on a filesystem that supports symlinks (not `/storage/emulated/0`); Chaquopy creates a Python venv under `app/build`.

## Things that may not work (nothing here has been run on a device)
- **Findomain**: cross-compiled with cargo-ndk. If the crate links system OpenSSL the script retries with a vendored build
  (the `openssl-vendored` feature name is a guess; check Findomain's Cargo.toml if the retry fails). Without the `.so`, the tab says so.
- **GHunt**: its `imagehash` dependency needs numpy / scipy / PyWavelets / Pillow. Chaquopy has native builds of these, and they
  are listed first in `app/build.gradle.kts`. GHunt pins Pillow `^10.4`; if Chaquopy's index has no matching Pillow, the Gradle
  `generateDebugPythonRequirements` step fails and that is the line to adjust. The bridge now calls GHunt through its explicit
  `ghunt.ghunt:main` entry point (no reliance on dist-info entry points), creates `~/.malfrats/ghunt` and points SSL at certifi.
  On device, GHunt → `selftest` shows every dependency plus whether `importlib.metadata` can see ghunt (GHunt reads its own version at start-up).
- **C# DiscordChatExporter**: see next section.

## DiscordChatExporter (C#), embedded
How it runs with **targetSdk 36** (no downgrade): Android forbids `exec` from app-data for targetSdk ≥ 29, but allows `exec` from
`nativeLibraryDir` and `dlopen` from app-data. So:
1. `tools/dce-launcher.c` is compiled with the NDK into `libdcelauncher.so` (a PIE executable, extracted next to the other native libs).
2. `tools/build-dce.sh` publishes the original DCE self-contained for `linux-bionic-arm64` plus Google's prebuilt NDK OpenSSL into
   `assets/dce/dce-bionic-arm64.zip`; the app unpacks it to `filesDir/dce-rt` on first use.
3. The launcher `dlopen`s `libhostfxr.so` from there and enters the runtime exactly like the .NET apphost (`hostfxr_main_startupinfo`).
4. A self-test (`--version`) runs once per install; if it fails the app says why and falls back to `libdce.so`, then the Kotlin exporter.

Runtime choice matters: **.NET 9+ segfaults on linux-bionic** (dotnet/runtime #111071, #117547, #136036) while **.NET 8 works**. The build
therefore picks the newest DCE release whose project targets `net8.0`; if none does it force-retargets the newest release to net8.0
(`DCE_FORCE_NET8=1`, may fail to compile if DCE uses newer APIs, in which case set `dce_ref` to an older tag). `dce-build.txt` inside the
zip records the ref and runtime and is printed on first run.
In the DiscordChatExporter tab, Command **diag** prints ABI, page size, launcher/asset/OpenSSL presence and re-runs the self-test.
Remaining risks: arm64 only; TLS depends on the bundled OpenSSL 1.1.1 and Android's CA store; the .NET 8 runtime pack is not built for 16 KB page-size devices.

Token: user or bot token auto-detected. **User tokens violate Discord's ToS** and can get the account banned; the app supports them
anyway and prints a notice when it detects one (Kotlin engine). Remembered tokens are AES-GCM encrypted via Android Keystore.
=======
<<<<<<< HEAD
# Intelbox
Material 3 Expressive Android app bundling OSINT tools.

| Tab | Engine | How it runs |
|---|---|---|
| Sherlock · username | original `sherlock-project` | Python (Chaquopy) |
| Sherlock · email *(Intelbox addition)* | original `holehe` | Python (Chaquopy) |
| Sherlock · phone *(Intelbox addition)* | `phonenumbers` offline analysis + original `ignorant` | Python (Chaquopy) |
| GHunt | original `ghunt` v2 CLI (`login` drives menu option 2; `selftest` lists dependency imports) | Python (Chaquopy) |
| CrossLinked | original `crosslinked` CLI | Python (Chaquopy) |
| Findomain | original Rust Findomain | native `libfindomain.so` (cargo-ndk) |
| DiscordChatExporter | original C# `DiscordChatExporter.Cli` (embedded, self-tested) → `libdce.so` → Kotlin exporter | see below |

Email and phone modes are **not part of sherlock-project**; they are Intelbox additions that live under the Sherlock tab
(also available standalone: holehe). Phone input accepts `+33612345678` (country code auto-detected) or a national number
plus the country-code field. Carrier info is the original allocation, not live/ported data. `ignorant` covers only a few sites.

## Build (GitHub Actions)
Push the project to a GitHub repo (Actions enabled) and run **Build Intelbox APK** (or just push). The job:
1. compiles the Kotlin first, so real code errors fail fast;
2. builds Findomain (Rust) and the C# DiscordChatExporter bundle. Both are `continue-on-error`: if one fails, the APK still builds and the tab says it is unbundled;
3. builds the APK, retrying with fewer pip packages if Chaquopy cannot resolve them: all, then without GHunt, then sherlock only, then none. The run summary says which tier succeeded;
4. uploads `Intelbox-debug-apk` (debug-signed, installable).
Inputs: `abis` (default `arm64-v8a`), `build_dce`, `dce_ref`, `dce_force_net8`.
Local Gradle flags: `-Pabis=arm64-v8a`, `-Pskip=ghunt,crosslinked` (groups: sherlock, holehe, ignorant, crosslinked, ghunt, all).
On-device builds: keep the project on a filesystem that supports symlinks (not `/storage/emulated/0`); Chaquopy creates a Python venv under `app/build`.

## Things that may not work (nothing here has been run on a device)
- **Findomain**: cross-compiled with cargo-ndk. If the crate links system OpenSSL the script retries with a vendored build
  (the `openssl-vendored` feature name is a guess; check Findomain's Cargo.toml if the retry fails). Without the `.so`, the tab says so.
- **GHunt**: its `imagehash` dependency needs numpy / scipy / PyWavelets / Pillow. Chaquopy has native builds of these, and they
  are listed first in `app/build.gradle.kts`. GHunt pins Pillow `^10.4`; if Chaquopy's index has no matching Pillow, the Gradle
  `generateDebugPythonRequirements` step fails and that is the line to adjust. The bridge now calls GHunt through its explicit
  `ghunt.ghunt:main` entry point (no reliance on dist-info entry points), creates `~/.malfrats/ghunt` and points SSL at certifi.
  On device, GHunt → `selftest` shows every dependency plus whether `importlib.metadata` can see ghunt (GHunt reads its own version at start-up).
- **C# DiscordChatExporter**: see next section.

## DiscordChatExporter (C#), embedded
How it runs with **targetSdk 36** (no downgrade): Android forbids `exec` from app-data for targetSdk ≥ 29, but allows `exec` from
`nativeLibraryDir` and `dlopen` from app-data. So:
1. `tools/dce-launcher.c` is compiled with the NDK into `libdcelauncher.so` (a PIE executable, extracted next to the other native libs).
2. `tools/build-dce.sh` publishes the original DCE self-contained for `linux-bionic-arm64` plus Google's prebuilt NDK OpenSSL into
   `assets/dce/dce-bionic-arm64.zip`; the app unpacks it to `filesDir/dce-rt` on first use.
3. The launcher `dlopen`s `libhostfxr.so` from there and enters the runtime exactly like the .NET apphost (`hostfxr_main_startupinfo`).
4. A self-test (`--version`) runs once per install; if it fails the app says why and falls back to `libdce.so`, then the Kotlin exporter.

Runtime choice matters: **.NET 9+ segfaults on linux-bionic** (dotnet/runtime #111071, #117547, #136036) while **.NET 8 works**. The build
therefore picks the newest DCE release whose project targets `net8.0`; if none does it force-retargets the newest release to net8.0
(`DCE_FORCE_NET8=1`, may fail to compile if DCE uses newer APIs, in which case set `dce_ref` to an older tag). `dce-build.txt` inside the
zip records the ref and runtime and is printed on first run.
In the DiscordChatExporter tab, Command **diag** prints ABI, page size, launcher/asset/OpenSSL presence and re-runs the self-test.
Remaining risks: arm64 only; TLS depends on the bundled OpenSSL 1.1.1 and Android's CA store; the .NET 8 runtime pack is not built for 16 KB page-size devices.

Token: user or bot token auto-detected. **User tokens violate Discord's ToS** and can get the account banned; the app supports them
anyway and prints a notice when it detects one (Kotlin engine). Remembered tokens are AES-GCM encrypted via Android Keystore.
=======
WIP
>>>>>>> branch 'master' of https://github.com/ascend561/Intelbox.git
>>>>>>> branch 'master' of https://github.com/ascend561/Intelbox.git
