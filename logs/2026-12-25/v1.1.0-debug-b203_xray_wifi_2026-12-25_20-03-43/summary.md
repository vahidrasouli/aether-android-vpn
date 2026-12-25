# Diagnostic Session Summary

## Active Core & Session
- **Core**: `xray` (v`v26.12.22`)
- **Tunnel Chain**: `TUN (172.19.0.1) -> HEV -> Xray (127.0.0.1:1825) -> vless (tcp+tls)`
- **Outbound Protocol / Transport**: `vless (tcp+tls)`
- **Profile**: `🇺🇸 USA | VLESS | XHTTP • TLS 35 | 8755b6`
- **Build**: `v1.1.0-debug-b203` (`1.1.0-debug-b203`)
- **Device**: Android API `28` / ABI `arm64-v8a`
- **Network**: `wifi` | iface=`wlan0` | MTU=`1500`
- **DPI Evasion Spec**: mode=`Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)` method=`swap` sni=`chatgpt.com` ttl=`10` drop=`auto` dns_redirect=`true`
- **Session Start (UTC)**: `2026-12-25T19:46:03Z`
- **Session End (UTC)**: `2026-12-25T20:03:43Z`
- **Duration**: `17m 39s`

## Aggregated Counters
| Metric | Count |
|---|---|
| `ssl-fail` | 5 |
| `no-answer` | 4 |
| `eof-step` | 2 |
| `eof-reset` | 1 |
| `settle-cap` | 1 |
| `fallback-drop` | 0 |
| `eof_cooldown` | 0 |
| `reached` | 0 |
| `fallback-plain` | 0 |
| `churn` | 1 |
| `redirects_10s (peak)` | 3 |

## Per-Host End-of-Session State
| Host | Drop | eff_ttl | ttl_fails | ipopt_fails |
|---|---|---|---|---|
| `172.64.155.209` | `ttl` | `14` | `1` | `0` |
| `104.18.32.47` | `ttl` | `14` | `0` | `0` |

## Top Repeated Destinations
- `188.114.99.0:443` — 13x
- `127.0.0.1:1825` — 4x
- `104.18.32.47:443` — 3x
- `127.0.0.1:32954` — 2x
- `127.0.0.1:35676` — 2x

## Updater (Last 5)
```text
20:46:03.501 [APP][UPDATER] [Updater] App updated to v1.1.0-debug-b203; relaunching MainActivity
```

## DPI_EVASION Timeline (30 events)
```text
20:46:27.620 [XRAY][DPI_EVASION] [Xray] Starting xray-core on 127.0.0.1:1825 [dpiEvasion=Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)]
20:46:28.180 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=loaded-spec epoch=0 iface=- loaded mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=auto strict=false dns_redirect=true
20:46:28.314 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=- dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
20:46:28.648 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
20:46:32.130 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
20:46:36.313 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=hops-measured epoch=0 iface=wlan0 hops host=172.64.155.209 measured=14 eff_ttl=13 mark=0
20:51:49.569 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
20:52:01.514 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
20:52:15.514 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com count=2 suppressed=1 iface=wlan0
20:52:16.693 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 net_type=wifi conn_id=8 dst_ip=172.64.155.209 real_sni=usa.fortunate.de5.net decoy_sni=chatgpt.com path=memfd+ttl eff_ttl=13 hops=14 swap_ms=42 settle_ms=41 rx_bytes=0 rst=true match=none err_class=reset rtt_ms=247 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=2 reason=reset
20:52:16.700 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=no-answer epoch=0 iface=wlan0 no-answer tcp=172.64.155.209:443 sni=chatgpt.com drop=ttl ttl=13 window=3s
20:52:25.697 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=hops-measured epoch=0 iface=wlan0 hops host=104.18.32.47 measured=14 eff_ttl=13 mark=0
20:54:24.359 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=6 suppressed=5 iface=wlan0
20:54:47.670 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
20:54:48.247 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 net_type=wifi conn_id=14 dst_ip=104.18.32.47 real_sni=usa.fortunate.de5.net decoy_sni=chatgpt.com path=memfd+ttl eff_ttl=13 hops=14 swap_ms=50 settle_ms=50 rx_bytes=0 rst=true match=none err_class=reset rtt_ms=280 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=2 reason=reset
20:54:48.252 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=settle-cap epoch=0 iface=wlan0 transient no-answer ignored tcp=104.18.32.47:443 sni=chatgpt.com drop=ttl ttl=13 settle_capped=true grace=false suppressed=1/2
20:54:48.427 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 net_type=wifi conn_id=13 dst_ip=104.18.32.47 real_sni=usa.fortunate.de5.net decoy_sni=chatgpt.com path=memfd+ttl eff_ttl=13 hops=14 swap_ms=50 settle_ms=50 rx_bytes=7 rst=false match=neither err_class=alert rtt_ms=262 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=3 reason=alert
21:01:44.652 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com count=5 suppressed=4 iface=wlan0
21:01:47.867 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=no-answer epoch=0 iface=wlan0 no-answer tcp=172.64.155.209:443 sni=chatgpt.com drop=ttl ttl=13 window=3s
21:01:54.763 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 net_type=wifi conn_id=18 dst_ip=172.64.155.209 real_sni=usa.fortunate.de5.net decoy_sni=chatgpt.com path=memfd+ttl eff_ttl=13 hops=14 swap_ms=35 settle_ms=34 rx_bytes=0 rst=false match=none err_class=eof rtt_ms=137 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=1 ipopt_fails=0 eof_fails=0 redirects_10s=1 reason=eof
21:01:54.789 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=eof-step epoch=0 iface=wlan0 eof-step host=172.64.155.209 old_ttl=13 new_ttl=14 eof_fails=1
21:01:54.835 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
21:02:19.481 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
21:02:39.216 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
21:02:42.361 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=no-answer epoch=0 iface=wlan0 no-answer tcp=104.18.32.47:443 sni=chatgpt.com drop=ttl ttl=13 window=3s
21:02:49.311 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 net_type=wifi conn_id=21 dst_ip=104.18.32.47 real_sni=usa.fortunate.de5.net decoy_sni=chatgpt.com path=memfd+ttl eff_ttl=13 hops=14 swap_ms=36 settle_ms=34 rx_bytes=0 rst=false match=none err_class=eof rtt_ms=138 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=1 ipopt_fails=0 eof_fails=0 redirects_10s=1 reason=eof
21:02:49.323 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=eof-step epoch=0 iface=wlan0 eof-step host=104.18.32.47 old_ttl=13 new_ttl=14 eof_fails=1
21:02:49.330 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
21:02:49.576 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=eof-reset epoch=0 iface=wlan0 host=104.18.32.47 drop=ttl old_eof_fails=1 used_ttl=14 cur_ttl=14 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=2 reason=tls_handshake_progress
21:02:52.495 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=churn epoch=0 iface=wlan0 churn ip=104.18.32.47:443 count=15 window=10s avg_dur_ms=1448 rx_bytes=43309 tx_bytes=29703 reason=close
```

## Errors (1)
```text
20:46:27.741 [XRAY][ERROR] [Xray] 2026/12/25 19:46:27.741191 from tcp:127.0.0.1:59724 rejected  proxy/socks: failed to read request > EOF
```
