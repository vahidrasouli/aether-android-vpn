# DISCOVERED Android & CI Debugging Rules
- **No Local Full Native Builds**: `libsing-box.so`, `libpsiphon-tunnel-core.so`, and `libsoar.so` are compiled in GitHub Actions (`.github/workflows/android-build.yml`). NEVER run full Go/Rust cross-compilations locally unless explicitly requested.
- **No Gradle Wrapper Bootstrapping**: `gradle-wrapper.jar` is intentionally omitted; use system `gradle` or rely on CI logs.
- **CI Log Triage**: When given a GitHub Actions build error, inspect ONLY the file/line referenced in the stack trace or the specific failing script (`scripts/build-*.sh`). Do NOT scan `native/` or `app/src/` broadly.
- **Keep `PROJECT_STATE.md` Compact**: Always keep `PROJECT_STATE.md` strictly under 120 lines when updating milestones.
- **Banned Browser for GitHub**: NEVER open the browser (`browser_subagent`) to inspect GitHub Actions, PRs, or logs. Always use the `gh` CLI in terminal.
- **Surgical CI Log Extraction**: When checking a failed GitHub Actions run, NEVER fetch full logs. Run:
  `gh run view <run-id> --log-failed | grep -E "^.*(e: file://|ERROR:|::error::|FAILURE:)" -A 3 | tail -n 60`
  This extracts ONLY the exact compiler error lines and skips Gradle stack traces completely.
- **Stop-After-Root-Cause**: Once the failing step and stack trace are identified from the 80-line tail, inspect ONLY the exact file and line number mentioned—do NOT run broad searches across `app/` or `native/`.
- **Direct File Inspection**: Inspect `.kt` and `.xml` files directly via file-read tools rather than writing temporary Python scripts in `scratch/` to parse bindings.
- **Architecture & UI Constraints**: This project strictly uses **Kotlin + XML ViewBinding + Material 3** (NO Jetpack Compose). Never introduce Compose dependencies, annotations, or UI components.
- **Native ABI & 16KB Page Alignment**: Target ABI is strictly `arm64-v8a` (`minSdk 26`, `targetSdk 35`). Any native C/C++/Rust/Go linker change must preserve **16KB ELF PT_LOAD alignment** (verified in CI via `readelf -l`).
- **Four-Engine Coexistence**: Maintain clean separation across the 4 native cores in `app/src/main/jniLibs/arm64-v8a/`: `libaether_jni.so` (Rust WARP/MASQUE), `libsing-box.so` (v1.12.25), `libpsiphon-tunnel-core.so`, and `libsoar.so` (DNS tunnel), bridged via `libhev-socks5-tunnel.so`.
- **Direct File Inspection**: Inspect `.kt` and `.xml` files directly via file-read tools rather than writing temporary Python scripts in `scratch/` to parse bindings.
## Mandatory End-of-Task State Sync (Definition of Done)
- **Auto-Sync `PROJECT_STATE.md` Before Finishing**: You are FORBIDDEN from declaring any feature, refactor, or bugfix complete until you have updated `PROJECT_STATE.md` in-place (strictly under 120 lines) to record:
  1. Newly added features, protocols, or UI screens under **Completed Milestones**.
  2. Latest commit/branch status and any remaining unverified items under **Current State**.
  3. Accurate branding (**DISCOVERED**) and all 4 native engines (`libaether_jni.so`, `libsing-box.so`, `libpsiphon-tunnel-core.so`, `libsoar.so`).
- **Session Bootstrapping**: In every new chat, read `PROJECT_STATE.md` first before touching any source file, and treat it as the single source of truth for everything built so far.