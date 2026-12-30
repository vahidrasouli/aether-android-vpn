# Diagnostic Session Summary

## Active Core & Session
- **Core**: `xray` (v`v26.12.22`)
- **Tunnel Chain**: `TUN (172.19.0.1) -> HEV -> Xray (127.0.0.1:1825) -> vless (tcp+tls)`
- **Outbound Protocol / Transport**: `vless (tcp+tls)`
- **Profile**: `F&F US 🇺🇸 | @Raydikalx | 380E81 | 8dd101`
- **Build**: `v1.1.0-debug-b301` (`1.1.0-debug-b301`)
- **Device**: Android API `28` / ABI `arm64-v8a`
- **Network**: `wifi` | iface=`wlan0` | MTU=`1500`
- **DPI Evasion Spec**: mode=`Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)` force_strategy=`auto` method=`swap` sni=`chatgpt.com` ttl=`10` drop=`auto` dns_redirect=`true`
- **Session Start (UTC)**: `2026-12-30T23:28:24Z`
- **Session End (UTC)**: `2026-12-30T23:31:02Z`
- **Duration**: `2m 38s`

## Aggregated Counters
| Metric | Count |
|---|---|
| `ssl-fail` | 0 |
| `no-answer` | 0 |
| `eof-step` | 0 |
| `eof-reset` | 0 |
| `settle-cap` | 0 |
| `fallback-drop` | 0 |
| `eof_cooldown` | 0 |
| `reached` | 0 |
| `fallback-plain` | 0 |
| `churn` | 0 |
| `redirects_10s (peak)` | 0 |

## Updater (Last 5)
```text
00:28:24.025 [APP][UPDATER] [Updater] App updated to v1.1.0-debug-b301; relaunching MainActivity
```

## DPI_EVASION Timeline (0 events)
_No DPI_EVASION transitions recorded._

## Errors (2)
```text
00:29:58.977 [XRAY][ERROR] [Xray] Persistent api-loop unavailable (ado error: Value 2026 of type java.lang.Integer cannot be converted to JSONObject); falling back to batched CLI API
00:30:09.463 [XRAY][ERROR] [Xray] Tester summary: alive=7/42, apiSpawns=46, apiCalls=51, firstApiError=ado error: Value 2026 of type java.lang.Integer cannot be converted to JSONObject, bytes=98304, elapsedMs=19391
```
