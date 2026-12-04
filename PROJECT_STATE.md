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
- **UI, 2-Tab Nav & Settings** (`a8c699c`..`98719f9`): Responsive native XML Material 3 UI evolved to 2-tab nav, circular orb ripple with integrated timer, version pill, IP country flag, bottom bar insets, Settings SOAR/Logs, per-app split tunneling (`AppSplitTunnelActivity`, `SplitTunnelPlanner`), `iran_cidrs.txt` direct routing (`CidrRoutePlanner`), and `SparklineMath` NaN sanitization.
- **Psiphon & Soar DNS Tunnel** (`5f73e46`..`5b07495`): Patched `psiphon-tunnel-core` with `FRONTED-MEEK-CDN-OSSH`, Android DNS injection, H2 upstream fallback/EOF fixes, pre-TUN `TunnelValidator` + 3-stage proxy test, and `libsoar.so` Soar DNS tunnel integration.
- **Engine & Performance Lab + Diagnostics** (`aae20a1`..`f87615d`): `EngineLabActivity` runtime tunables, `DiagnosticsLog` smart deduplication (2000-line buffer), upstream watchdog, Psiphon S3 probe, `CacheHygiene`.
- **Sing-box 1.12 Integration & Multi-Hop Chaining** (`3c5ea3d`..`78719ae`):
  - Integrated ARM64 `sing-box` `v1.12.25` with `SingBoxEngineManager`, `SingBoxConfigParser`, `SingBoxProfileRepository`, `SingBoxProfilesActivity`, and `SingBoxTuningActivity`.
  - Phase 2 `ChainOrchestrator`: multi-hop chaining across Sing-box <-> WARP <-> Psiphon, plus Sing-box Only mode.
  - Tuned 1.12 DNS/routing (port-53 DNS hijack, TCP port 53 remote DNS, HEV `mapdns` disabled & MTU 1500 in Sing-box Only mode, 15s dial timeout, relaxed Go GC), subscription/bypass/mux, QR share/scan (`QrCodeHelper`), and bulk export.
  - Added TLS Fragmentation, uTLS fingerprint, and ECH support (`78719ae`) across `SingBoxConfigParser`, `SingBoxProfileRepository`, `VpnConfig`, `SingBoxTuningActivity`, and `SingBoxTuningTest`.
  - Added Sing-box 1.12.25 binary rule-set (`.srs`) support: `SingBoxRuleSetManager` (`filesDir/rulesets`, `cacheDir/singbox_cache.db`), `SingBoxProfileRepository` flags (`adBlockSrsEnabled`, `bypassDomesticLanEnabled`), `SingBoxConfigParser` (`experimental.cache_file`, `route.rule_set` with local fallback & `download_detour`, `action: "reject"` AdBlock, `ip_is_private` + `geosite-ir`/`geoip-ir` direct bypass), Material 3 UI in `SingBoxTuningActivity`, and `SingBoxTuningTest` coverage.
  - Fixed `.srs` cold-start failures: updated `SingBoxRuleSetManager.URL_GEOSITE_IR` to `geosite-category-ir.srs` (resolving 404), and expanded `SingBoxEngineManager` listener readiness timeout from 15s to 40s when uncached remote `.srs` rule-sets are active.
- **In-App Updater & Deterministic Delta Updates** (`1fb57ec`..`9a59007`): `UpdateManager` with dual-channel (stable/debug) updates, resumable downloads, download cancellation, `BsPatch` (`bsdiff`) binary delta patching, and CI-cached `libaether_jni.so` (`9a59007`) for deterministic delta patches.
  - **Verified Delta Baseline (`debug-latest` `b123`, `35,410,701` B)**: `delta-b122-to-b123.patch` (`741,961` B / `724.6` KiB) and `delta-b121-to-b123.patch` (`820,422` B / `801.2` KiB) both show **0 B diff** across all 6 `.so` libraries (`27,986,054` B total), `META-INF/*`, and `assets/*`. Patch size is ~84–85% `classes.dex` R8/D8 churn (`624.5` KB / `697.6` KB), ~11% `res/*` (`86.0` KB / `86.8` KB), ~0.5% `resources.arsc`, ~0.5% `AndroidManifest.xml`, and ~0.4% ZIP CD/EOCD (no unexpected non-code churn).
- **UI, Diagnostics & CI Rules** (`f93a542`..`86a0f17`): `TunnelValidator.verifyThroughSocks` connected IP lookup, `LinearLayout` root in `activity_main.xml` (no `ConstraintLayout` dependency), Logs tab clipboard import fix, and `.github/workflows/android-build.yml` + `.agents/rules/android-ci.md` rules (surgical CI logs, agent token optimization, and banned browser inspection).
- **Sing-box UX, Scoped `Test All`, Camera2 QR Scanner & Edge-to-Edge**:
  - `SingBoxProfileRepository` + `SingBoxProfilesActivity`: persisted `selectedTabId`, `manualTabName`, `testAllWorkers` (clamped `1..32`, presets `4/8/16/32`), active-config scroll restoration, new-card creation on paste/import, and long-press card rename (`renameGroup`).
  - **Sing-box 1,500+ Config Overhaul & Compact UI**: `ConstraintLayout` root in `activity_singbox_profiles.xml` with compact Material 3 `TopAppBar` (`Sing-box` + `tvProfileCountBadge`, `+` bottom-sheet import menu, `⚡` Test All, `⋮` overflow), ultra-flat 7-view `item_singbox_profile.xml` (`~58dp`, `3dp` selection bar, monospace `tnum` ping pill), `SingBoxProfileUiItem` precomputed on `Dispatchers.Default` (`setHasFixedSize(true)`, `setItemViewCacheSize(12)`), `SingBoxConfigParser.parseBulkParallel` (`HashSet` $O(1)$ dedup), `SingBoxProfileRepository` RAM cache + compact atomic JSON write + batched `batchUpdateTestResults`, and `SingBoxTuningTest` 1,500-config benchmark.
  - `SingBoxEngineManager`: added `runEphemeralUrlLatencyTest` / `runDirectSocks5UrlLatencyProbe` so `Test All` (scoped to active card only) uses `VpnConfig.effectiveSbSpeedTestUrl()` from `Core & Engine` (Sing-box Engine Lab).
  - `QrScannerActivity` + `QrCodeHelper.decodeQrFromYuv`: offline Camera2 + ZXing QR scanner with runtime `CAMERA` permission, torch toggle, orientation transform, and gallery fallback, replacing broken `GmsBarcodeScanning`-only flow.
  - `EdgeToEdgeHelper`: unified `statusBars`/`displayCutout`/`navigationBars`/`ime` `WindowInsets` applied across `SingBoxProfilesActivity`, `SingBoxTuningActivity`, `EngineLabActivity`, `UpdateActivity`, `AppSplitTunnelActivity`, and `QrScannerActivity`.

## 3. Current State & Known Issues/Blockers
- **Repo State**: `main` branch updated with Sing-box 1,500+ config performance overhaul, compact Material 3 UI redesign, scoped `Test All`, Camera2+ZXing QR scanner, and full-app edge-to-edge `WindowInsets`; 17 JUnit test files in `app/src/test/java/io/aethervpn/android/`.
- **Recent Changes**: Overhauled `SingBoxProfilesActivity`, `SingBoxProfileRepository`, `SingBoxConfigParser`, `activity_singbox_profiles.xml`, `item_singbox_profile.xml`, `menu_singbox_profiles.xml`, and `dialog_singbox_add_menu.xml` for lag-free 1,500+ config handling, plus 1,500-config bulk import test in `SingBoxTuningTest`.
- **Known Limitations / Unverified Areas**:
  - `gradle/wrapper/gradle-wrapper.jar` is not committed in `gradle/wrapper/` (CI uses `gradle/actions/setup-gradle@v4` with Gradle `8.9`; local builds require pre-installed Gradle `8.9` or bootstrapping the wrapper).
  - `docs/README.md` and `docs/VERIFICATION_AND_LIMITATIONS.md` reflect pre-Sing-box/Psiphon architecture and need updating if used as user-facing docs.
  - Physical ARM64 device verification (throughput, battery drain via `scripts/benchmark-device.sh`, Always-On Lockdown, and real-world multi-hop/Sing-box stability) is ongoing/manual outside CI.
  - `arti-client` (Tor) remains excluded (`default-features = false`) for APK/RAM efficiency; Zero Trust OTP UI is not wired.

## 4. Next Planned Steps
- Verify CI build and all 17 unit test suites (including `SingBoxTuningTest` `.srs` rule-set and TLS Fragmentation/uTLS/ECH cases) pass on `main` (`android-build.yml`).
- Run physical ARM64 device smoke & benchmark tests (`scripts/benchmark-device.sh`) covering Sing-box Only mode (MTU 1500, TCP remote DNS), multi-hop chains, and `bsdiff` delta updates.
- Sync `README.md` / `docs/` with the current Sing-box 1.12, Psiphon, and `UpdateManager` architecture when preparing the next release tag.
