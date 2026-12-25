# Diagnostic Session Summary

## Active Core & Session
- **Core**: `xray` (v`v26.12.22`)
- **Tunnel Chain**: `TUN (172.19.0.1) -> HEV -> Xray (127.0.0.1:1825) -> vless (tcp+tls)`
- **Outbound Protocol / Transport**: `vless (tcp+tls)`
- **Profile**: `🇺🇸 USA | VLESS | XHTTP • TLS 35 | 8755b6`
- **Build**: `v1.1.0-debug-b206` (`1.1.0-debug-b206`)
- **Device**: Android API `28` / ABI `arm64-v8a`
- **Network**: `wifi` | iface=`wlan0` | MTU=`1500`
- **DPI Evasion Spec**: mode=`Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)` method=`swap` sni=`chatgpt.com` ttl=`10` drop=`auto` dns_redirect=`true`
- **Session Start (UTC)**: `2026-12-25T21:28:44Z`
- **Session End (UTC)**: `2026-12-25T21:30:38Z`
- **Duration**: `1m 54s`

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
| `172.64.155.209` | `memfd+ttl` | `11` | `0` | `0` |

## Top Repeated Destinations
- `127.0.0.1:1825` — 4x
- `188.114.99.0:443` — 4x

## Updater (Last 5)
```text
22:28:44.090 [APP][UPDATER] [Updater] App updated to v1.1.0-debug-b206; relaunching MainActivity
```

## DPI_EVASION Timeline (8 events)
```text
22:29:52.593 [XRAY][DPI_EVASION] [Xray] Starting xray-core on 127.0.0.1:1825 [dpiEvasion=Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)]
22:29:53.632 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=loaded-spec epoch=0 iface=- loaded mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=auto strict=false dns_redirect=true
22:29:53.769 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=- dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
22:29:54.020 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
22:29:54.441 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 net_type=wifi conn_id=1 dst_ip=172.64.155.209 real_sni=usa.fortunate.de5.net decoy_sni=chatgpt.com path=memfd+ttl eff_ttl=12 hops=14 swap_ms=55 settle_ms=33 rx_bytes=7 rst=false match=neither err_class=alert rtt_ms=124 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=2 reason=alert
22:29:54.832 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
22:29:56.119 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
22:29:56.958 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=hops-measured epoch=0 iface=wlan0 hops host=172.64.155.209 measured=13 eff_ttl=11 mark=0
```

## Errors (2)
```text
22:29:53.093 [XRAY][ERROR] [Xray] 2026/12/25 21:29:53.091109 from tcp:127.0.0.1:41248 rejected  proxy/socks: failed to read request > EOF
22:30:00.547 [APP][ERROR] [System] Error: SSLHandshakeException: Connection closed by peer (NativeCrypto.java:-2)
```
