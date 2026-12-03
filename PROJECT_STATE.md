# Project State — DISCOVERED (Aether Android Native VPN)

## 1. Project Overview & Stack
- **Goal**: Low-resource, native ARM64 (`arm64-v8a`) full-device Android VPN client (`io.aethervpn.android`, `minSdk 26`, `targetSdk`/`compileSdk 35`, `versionName 1.1.0`, AGPL-3.0).
- **UI & App Layer**: Kotlin + XML ViewBinding + Material 3 (`appcompat 1.7.0`, `material 1.12.0`, `kotlinx-coroutines-android 1.9.0`; no Compose overhead). QR generation/scanning via `zxing:core 3.5.3` and `play-services-code-scanner 16.1.0`; `commons-compress 1.27.1` for bzip2/`bsdiff` delta updates.
- **Native Tunnel & Core Engines** (`arm64-v8a`, `useLegacyPackaging = true`):
  - **Aether Rust Engine** (`native/aether`, `native/aether-jni`): v2.4.0 via JNI (`libaether_jni.so`), 2-worker Tokio RT, Cloudflare WARP (MASQUE H3/H2), `VpnService.protect(fd)` callback, `quiche`/BoringSSL.
  - **HEV SOCKS5 Tunnel** (`heiher/hev-socks5-tunnel` `2.20.0`, `libhev-socks5-tunnel.so`): TUN-to-SOCKS5 (`127.0.0.1:1819`), `TProxyService` JNI.
  - **Psiphon Tunnel Core** (`scripts/build-psiphon.sh`, Go `1.26.3`): `libpsiphon-tunnel-core.so` executed via `execve()`, patched with `FRONTED-MEEK-CDN-OSSH`, S3/inproxy support.
  - **Sing-box Core** (`scripts/build-singbox.sh`, `v1.12.25`): ARM64 binary/core supporting VLESS/VMess/Trojan/SS/Hysteria2/TUIC/WG/SSH, DNS hijack, mux, and multi-hop chaining.
  - **Soar DNS Tunnel** (`scripts/build-soar.sh`, `soar-wrapper/`, Go `1.26.3`): `libsoar.so` ARM64 DNS tunnel wrapper for extreme TCP/UDP blocking scenarios.
- **CI/CD**: `.github/workflows/android-build.yml` (Gradle `8.9`, JDK 17, NDK `26.3.11579264`, `cargo-ndk 3.5.4`, rolling `debug-latest` pre-releases + tag-gated `v*` releases).

## 2. Completed Milestones & Architectural Decisions
- **Core VPN & Native Stabilization** (`bc4e957`..`76b5f61`): Dual-stack TUN (`198.18.0.1/30`, `fd00:ae7::1/126`), 16KB ELF alignment, `libc++_shared.so` bundling, direct RFC 1928 SOCKS5 client, kernel TUN bypass, fail-closed teardown (`HevTunnelManager` -> TUN -> engine).
- **3-Tab M3 UI, Split Tunnel & Iran Direct** (`a8c699c`..`c79329e`): Native XML 3-tab UI, per-app split tunneling (`AppSplitTunnelActivity`, `SplitTunnelPlanner`), `iran_cidrs.txt` direct routing (`CidrRoutePlanner`), network-loss & Wi-Fi/cellular recovery.
- **Psiphon Bundling & MASQUE Hardening** (`5f73e46`..`c873430`): Patched `psiphon-tunnel-core` with `FRONTED-MEEK-CDN-OSSH`, Android DNS injection for direct Psiphon, H2 upstream fallback/EOF fixes, pre-TUN `TunnelValidator` + 3-stage proxy test.
- **Engine & Performance Lab + Diagnostics** (`aae20a1`..`f87615d`): `EngineLabActivity` runtime tunables, `DiagnosticsLog` smart deduplication (2000-line buffer), upstream watchdog, Psiphon S3 probe, `CacheHygiene`.
- **Sing-box 1.12 Integration & Multi-Hop Chaining** (`3c5ea3d`..`9e0056d`):
  - Integrated ARM64 `sing-box` `v1.12.25` with `SingBoxEngineManager`, `SingBoxConfigParser`, `SingBoxProfileRepository`, `SingBoxProfilesActivity`, and `SingBoxTuningActivity`.
  - Phase 2 `ChainOrchestrator`: multi-hop chaining across Sing-box <-> WARP <-> Psiphon, plus Sing-box Only mode.
  - Tuned 1.12 DNS/routing (port-53 DNS hijack, TCP port 53 remote DNS, HEV `mapdns` disabled & MTU 1500 in Sing-box Only mode, 15s dial timeout, relaxed Go GC), subscription/bypass/mux, QR share/scan (`QrCodeHelper`), and bulk export.
- **In-App Updater & Delta Updates** (`1fb57ec`..`95ad4e7`): `UpdateManager` with dual-channel (stable/debug) updates, resumable downloads, download cancellation, and `BsPatch` (`bsdiff`) binary delta patching.

## 3. Current State & Known Issues/Blockers
- **Repo State**: Clean `main` branch tracking `origin/main` at commit `9e0056d` (57 commits total), 17 JUnit test files in `app/src/test/java/io/aethervpn/android/`.
- **Recent Fixes**: Latest commits (`95ad4e7`..`9e0056d`) switched Sing-box remote DNS to TCP port 53, added `bsdiff` delta updates, and updated `SingBoxTuningTest` assertions.
- **Known Limitations / Unverified Areas**:
  - `gradle/wrapper/gradle-wrapper.jar` is not committed in `gradle/wrapper/` (CI uses `gradle/actions/setup-gradle@v4` with Gradle `8.9`; local builds require pre-installed Gradle `8.9` or bootstrapping the wrapper).
  - `docs/README.md` and `docs/VERIFICATION_AND_LIMITATIONS.md` reflect pre-Sing-box/Psiphon architecture and need updating if used as user-facing docs.
  - Physical ARM64 device verification (throughput, battery drain via `scripts/benchmark-device.sh`, Always-On Lockdown, and real-world multi-hop/Sing-box stability) is ongoing/manual outside CI.
  - `arti-client` (Tor) remains excluded (`default-features = false`) for APK/RAM efficiency; Zero Trust OTP UI is not wired.

## 4. Next Planned Steps
- Verify CI build and all 17 unit test suites pass on `9e0056d` (`android-build.yml`).
- Run physical ARM64 device smoke & benchmark tests (`scripts/benchmark-device.sh`) covering Sing-box Only mode (MTU 1500, TCP remote DNS), multi-hop chains, and `bsdiff` delta updates.
- Sync `README.md` / `docs/` with the current Sing-box 1.12, Psiphon, and `UpdateManager` architecture when preparing the next release tag.
