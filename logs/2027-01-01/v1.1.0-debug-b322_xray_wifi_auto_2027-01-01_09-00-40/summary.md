# Diagnostic Session Summary

## Active Core & Session
- **Core**: `xray` (v`v26.12.22`)
- **Tunnel Chain**: `TUN (172.19.0.1) -> HEV -> Xray (127.0.0.1:1825) -> vless (xhttp+tls)`
- **Outbound Protocol / Transport**: `vless (xhttp+tls)`
- **Profile**: `F&F FR 🇫🇷 | @Raydikalx | C5E8F2 | 81bfc1`
- **Build**: `v1.1.0-debug-b322` (`1.1.0-debug-b322`)
- **Device**: Android API `28` / ABI `arm64-v8a`
- **Network**: `wifi` | iface=`wlan0` | MTU=`1500`
- **DPI Evasion Spec**: mode=`Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)` force_strategy=`auto` method=`swap` sni=`chatgpt.com` ttl=`10` drop=`auto` dns_redirect=`true`
- **Session Start (UTC)**: `2026-12-31T22:26:32Z`
- **Session End (UTC)**: `2027-01-01T09:00:40Z`
- **Duration**: `10h 34m 7s`

## Aggregated Counters
| Metric | Count |
|---|---|
| `ssl-fail` | 1 |
| `no-answer` | 0 |
| `eof-step` | 0 |
| `eof-reset` | 0 |
| `settle-cap` | 0 |
| `fallback-drop` | 0 |
| `eof_cooldown` | 0 |
| `reached` | 0 |
| `fallback-plain` | 0 |
| `churn` | 0 |
| `redirects_10s (peak)` | 2 |

## Per-Host End-of-Session State
| Host | Drop | eff_ttl | ttl_fails | ipopt_fails |
|---|---|---|---|---|
| `149.40.57.135` | `-` | `-` | `-` | `-` |
| `173.208.189.234` | `-` | `-` | `-` | `-` |
| `141.98.101.179` | `-` | `-` | `-` | `-` |
| `104.18.32.47` | `ttl` | `10` | `0` | `0` |

## Top Repeated Destinations
- `127.0.0.1:1825` — 12x
- `141.98.101.179:443` — 7x
- `127.0.0.1:39729` — 5x
- `127.0.0.1:46701` — 4x
- `198.18.0.2:53` — 3x

## Updater (Last 5)
```text
23:26:32.795 [APP][UPDATER] [Updater] App updated to v1.1.0-debug-b322; relaunching MainActivity
```

## DPI_EVASION Timeline (26 events)
```text
23:28:50.568 [XRAY][DPI_EVASION] [Xray] Starting xray-core on 127.0.0.1:1825 [dpiEvasion=Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)] [iface=wlan0 netType=wifi epoch=1]
00:10:29.247 [XRAY][DPI_EVASION] [Xray] [Tester] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=141.98.101.179 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
00:10:29.285 [XRAY][DPI_EVASION] [Xray] [Tester] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=149.40.57.135 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
00:10:29.290 [XRAY][DPI_EVASION] [Xray] [Tester] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=173.208.189.234 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
00:10:29.487 [XRAY][DPI_EVASION] [Xray] [Tester] [DpiEvasion] lvl=WARN comp=fallback-decoy epoch=0 iface=wlan0 fallback tcp=141.98.101.179:443 method=swap sni=chatgpt.com reason=first write is not a complete TLS ClientHello with SNI; sending unmodified
00:10:29.626 [XRAY][DPI_EVASION] [Xray] [Tester] [DpiEvasion] lvl=WARN comp=fallback-decoy epoch=0 iface=wlan0 fallback tcp=149.40.57.135:19999 method=swap sni=chatgpt.com reason=first write is not a complete TLS ClientHello with SNI; sending unmodified
00:10:29.643 [XRAY][DPI_EVASION] [Xray] [Tester] [DpiEvasion] lvl=WARN comp=fallback-decoy epoch=0 iface=wlan0 fallback tcp=173.208.189.234:19999 method=swap sni=chatgpt.com reason=first write is not a complete TLS ClientHello with SNI; sending unmodified
00:10:59.594 [XRAY][DPI_EVASION] [Xray] [Tester] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=149.40.57.135 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
00:10:59.600 [XRAY][DPI_EVASION] [Xray] [Tester] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=173.208.189.234 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
00:10:59.923 [XRAY][DPI_EVASION] [Xray] [Tester] [DpiEvasion] lvl=WARN comp=fallback-decoy epoch=0 iface=wlan0 fallback tcp=149.40.57.135:19999 method=swap sni=chatgpt.com reason=first write is not a complete TLS ClientHello with SNI; sending unmodified
00:10:59.942 [XRAY][DPI_EVASION] [Xray] [Tester] [DpiEvasion] lvl=WARN comp=fallback-decoy epoch=0 iface=wlan0 fallback tcp=173.208.189.234:19999 method=swap sni=chatgpt.com reason=first write is not a complete TLS ClientHello with SNI; sending unmodified
00:11:22.105 [XRAY][DPI_EVASION] [Xray] Starting xray-core on 127.0.0.1:1825 [dpiEvasion=Decoy SNI (chatgpt.com, swap, TTL 10)] [iface=wlan0 netType=wifi epoch=1]
00:11:22.723 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=141.98.101.179 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
00:11:22.974 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-decoy epoch=0 iface=wlan0 fallback tcp=141.98.101.179:443 method=swap sni=chatgpt.com reason=first write is not a complete TLS ClientHello with SNI; sending unmodified
00:11:22.978 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=141.98.101.179 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
00:11:23.178 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-decoy epoch=0 iface=wlan0 fallback tcp=141.98.101.179:443 method=swap sni=chatgpt.com reason=first write is not a complete TLS ClientHello with SNI; sending unmodified
00:11:23.271 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=141.98.101.179 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
00:11:23.449 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-decoy epoch=0 iface=wlan0 fallback tcp=141.98.101.179:443 method=swap sni=chatgpt.com reason=first write is not a complete TLS ClientHello with SNI; sending unmodified
00:11:23.604 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=141.98.101.179 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
00:11:23.773 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-decoy epoch=0 iface=wlan0 fallback tcp=141.98.101.179:443 method=swap sni=chatgpt.com reason=first write is not a complete TLS ClientHello with SNI; sending unmodified
00:11:33.704 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 warning target=141.98.101.179 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off) count=3 suppressed=2 iface=wlan0
00:11:37.242 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-decoy epoch=0 fallback tcp=141.98.101.179:443 method=swap sni=chatgpt.com reason=first write is not a complete TLS ClientHello with SNI; sending unmodified count=3 suppressed=2 iface=wlan0
00:11:52.153 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 warning target=141.98.101.179 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off) count=2 suppressed=1 iface=wlan0
00:11:52.409 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-decoy epoch=0 iface=wlan0 fallback tcp=141.98.101.179:443 method=swap sni=chatgpt.com reason=first write is not a complete TLS ClientHello with SNI; sending unmodified
00:12:11.991 [XRAY][DPI_EVASION] [Xray] Starting xray-core on 127.0.0.1:1825 [dpiEvasion=Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)] [iface=wlan0 netType=wifi epoch=1]
05:05:14.345 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 tcp=104.18.32.47:443 sni=chatgpt.com drop=ttl ttl=10 rx=4008 tx=2915 dur_ms=10260 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=2 reason=short_confirmed_close
```

## Errors (11)
```text
23:27:42.811 [XRAY][ERROR] [Xray] Persistent api-loop unavailable (ado error: Value 2026 of type java.lang.Integer cannot be converted to JSONObject); falling back to batched CLI API
23:27:46.712 [XRAY][ERROR] [Xray] Tester summary: alive=1/6, apiSpawns=15, apiCalls=14, firstApiError=ado error: Value 2026 of type java.lang.Integer cannot be converted to JSONObject, bytes=24576, elapsedMs=4113
23:28:50.664 [XRAY][ERROR] [Xray] 2026/12/31 22:28:50.663738 from tcp:127.0.0.1:60752 rejected  proxy/socks: failed to read request > EOF
00:08:38.767 [XRAY][ERROR] [Xray] Persistent api-loop unavailable (ado error: Value 2026 of type java.lang.Integer cannot be converted to JSONObject); falling back to batched CLI API
00:09:09.666 [XRAY][ERROR] [Xray] Tester summary: alive=0/204, apiSpawns=139, apiCalls=138, firstApiError=ado error: Value 2026 of type java.lang.Integer cannot be converted to JSONObject, bytes=24576, elapsedMs=31336
00:09:20.949 [XRAY][ERROR] [Xray] Persistent api-loop unavailable (ado error: Value 2026 of type java.lang.Integer cannot be converted to JSONObject); falling back to batched CLI API
00:10:09.527 [XRAY][ERROR] [Xray] Tester summary: alive=0/204, apiSpawns=139, apiCalls=138, firstApiError=ado error: Value 2026 of type java.lang.Integer cannot be converted to JSONObject, bytes=24576, elapsedMs=30697
00:10:28.302 [XRAY][ERROR] [Xray] Persistent api-loop unavailable (ado error: Value 2026 of type java.lang.Integer cannot be converted to JSONObject); falling back to batched CLI API
00:11:06.235 [XRAY][ERROR] [Xray] Tester summary: alive=3/204, apiSpawns=144, apiCalls=143, firstApiError=ado error: Value 2026 of type java.lang.Integer cannot be converted to JSONObject, bytes=24576, elapsedMs=38148
00:11:22.174 [XRAY][ERROR] [Xray] 2026/12/31 23:11:22.173517 [Warning] common/errors: The feature Shadowsocks (with no Forward Secrecy, etc.) is deprecated, not recommended for using and might be removed. Please migrate to VLESS Encryption as soon as possible.
00:11:22.205 [XRAY][ERROR] [Xray] 2026/12/31 23:11:22.205169 from tcp:127.0.0.1:60854 rejected  proxy/socks: failed to read request > EOF
```
