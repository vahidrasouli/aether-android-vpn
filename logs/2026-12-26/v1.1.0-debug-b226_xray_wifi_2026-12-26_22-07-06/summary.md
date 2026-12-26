# Diagnostic Session Summary

## Active Core & Session
- **Core**: `xray` (v`v26.12.22`)
- **Tunnel Chain**: `TUN (172.19.0.1) -> HEV -> Xray (127.0.0.1:1825) -> vless (ws+tls)`
- **Outbound Protocol / Transport**: `vless (ws+tls)`
- **Profile**: `Decoy222 ID 🇮🇩 | OK`
- **Build**: `v1.1.0-debug-b226` (`1.1.0-debug-b226`)
- **Device**: Android API `28` / ABI `arm64-v8a`
- **Network**: `wifi` | iface=`wlan0` | MTU=`1500`
- **DPI Evasion Spec**: mode=`Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)` method=`swap` sni=`chatgpt.com` ttl=`10` drop=`auto` dns_redirect=`true`
- **Session Start (UTC)**: `2026-12-26T22:04:07Z`
- **Session End (UTC)**: `2026-12-26T22:07:06Z`
- **Duration**: `2m 59s`

## Aggregated Counters
| Metric | Count |
|---|---|
| `ssl-fail` | 2 |
| `no-answer` | 3 |
| `eof-step` | 0 |
| `eof-reset` | 0 |
| `settle-cap` | 0 |
| `fallback-drop` | 1 |
| `eof_cooldown` | 0 |
| `reached` | 0 |
| `fallback-plain` | 0 |
| `churn` | 0 |
| `redirects_10s (peak)` | 3 |

## Per-Host End-of-Session State
| Host | Drop | eff_ttl | ttl_fails | ipopt_fails |
|---|---|---|---|---|
| `172.64.155.209` | `ipopt` | `10` | `2` | `0` |

## Top Repeated Destinations
- `127.0.0.1:1825` — 4x
- `172.64.155.209:443` — 3x
- `188.114.99.0:443` — 2x

## Updater (Last 5)
_No UPDATER lines recorded._

## DPI_EVASION Timeline (6 events)
```text
23:04:07.449 [XRAY][DPI_EVASION] [Xray] Starting xray-core on 127.0.0.1:1825 [dpiEvasion=Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)]
23:04:14.896 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=no-answer epoch=0 iface=wlan0 no-answer tcp=172.64.155.209:443 sni=chatgpt.com drop=ttl ttl=10 window=3s
23:04:18.172 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=no-answer epoch=0 iface=wlan0 no-answer tcp=172.64.155.209:443 sni=chatgpt.com drop=ttl ttl=10 window=3s
23:04:18.184 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-drop epoch=0 iface=wlan0 tcp=172.64.155.209:443 sni=chatgpt.com from=ttl to=ipopt rotated=true reason=no_answer_window
23:04:41.876 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 net_type=wifi conn_id=7 dst_ip=172.64.155.209 real_sni=xx.jimobenpao.com decoy_sni=chatgpt.com path=memfd+ttl eff_ttl=10 hops=13 swap_ms=20 settle_ms=20 rx_bytes=0 rst=false match=none err_class=eof rtt_ms=160 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=2 ipopt_fails=0 eof_fails=0 redirects_10s=3 reason=eof
23:04:45.162 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 net_type=wifi conn_id=9 dst_ip=172.64.155.209 real_sni=xx.jimobenpao.com decoy_sni=chatgpt.com path=memfd+ttl eff_ttl=10 hops=13 swap_ms=10 settle_ms=10 rx_bytes=0 rst=false match=none err_class=eof rtt_ms=134 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=2 ipopt_fails=0 eof_fails=0 redirects_10s=1 reason=eof
```

## Errors (5)
```text
23:04:07.553 [XRAY][ERROR] [Xray] 2026/12/26 22:04:07.550660 [Warning] common/errors: The feature WebSocket transport (with ALPN http/1.1, etc.) is deprecated, not recommended for using and might be removed. Please migrate to XHTTP H2 & H3 as soon as possible.
23:04:07.556 [XRAY][ERROR] [Xray] 2026/12/26 22:04:07.551543 [Warning] common/errors: This feature "host" in "headers" is deprecated, will be removed soon and being migrated to independent "host". Please update your config(s) according to release note and documentation before removal.
23:04:07.661 [XRAY][ERROR] [Xray] 2026/12/26 22:04:07.660776 from tcp:127.0.0.1:45006 rejected  proxy/socks: failed to read request > EOF
23:04:41.887 [XRAY][ERROR] [Xray] 2026/12/26 22:04:41.878173 [Error] [3184878008] transport/internet/websocket: failed to dial to 188.114.99.0:443 > context deadline exceeded
23:04:45.184 [XRAY][ERROR] [Xray] 2026/12/26 22:04:45.162421 [Error] [1941529724] transport/internet/websocket: failed to dial to 188.114.99.0:443 > context deadline exceeded
```
