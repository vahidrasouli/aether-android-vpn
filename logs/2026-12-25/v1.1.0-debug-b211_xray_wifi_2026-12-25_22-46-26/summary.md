# Diagnostic Session Summary

## Active Core & Session
- **Core**: `xray` (v`v26.12.22`)
- **Tunnel Chain**: `TUN (172.19.0.1) -> HEV -> Xray (127.0.0.1:1825) -> vless (tcp+tls)`
- **Outbound Protocol / Transport**: `vless (tcp+tls)`
- **Profile**: `🇺🇸 USA | VLESS | XHTTP • TLS 35 | 8755b6`
- **Build**: `v1.1.0-debug-b211` (`1.1.0-debug-b211`)
- **Device**: Android API `28` / ABI `arm64-v8a`
- **Network**: `wifi` | iface=`wlan0` | MTU=`1500`
- **DPI Evasion Spec**: mode=`Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)` method=`swap` sni=`chatgpt.com` ttl=`10` drop=`auto` dns_redirect=`true`
- **Session Start (UTC)**: `2026-12-25T22:43:14Z`
- **Session End (UTC)**: `2026-12-25T22:46:26Z`
- **Duration**: `3m 11s`

## Aggregated Counters
| Metric | Count |
|---|---|
| `ssl-fail` | 4 |
| `no-answer` | 4 |
| `eof-step` | 3 |
| `eof-reset` | 0 |
| `settle-cap` | 0 |
| `fallback-drop` | 1 |
| `eof_cooldown` | 0 |
| `reached` | 0 |
| `fallback-plain` | 0 |
| `churn` | 0 |
| `redirects_10s (peak)` | 4 |

## Per-Host End-of-Session State
| Host | Drop | eff_ttl | ttl_fails | ipopt_fails |
|---|---|---|---|---|
| `172.64.155.209` | `-` | `10` | `-` | `-` |
| `104.18.32.47` | `ttl` | `11` | `1` | `0` |

## Top Repeated Destinations
- `188.114.99.0:443` — 12x
- `127.0.0.1:1825` — 8x
- `104.18.32.47:443` — 4x
- `198.18.0.2:53` — 2x

## Updater (Last 5)
```text
23:43:14.170 [APP][UPDATER] [Updater] App updated to v1.1.0-debug-b211; relaunching MainActivity
```

## DPI_EVASION Timeline (30 events)
```text
23:43:20.087 [XRAY][DPI_EVASION] [Xray] Starting xray-core on 127.0.0.1:1825 [dpiEvasion=Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)]
23:43:21.389 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=loaded-spec epoch=0 iface=- loaded mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=auto strict=false dns_redirect=true
23:43:21.528 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=- dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
23:43:21.884 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
23:43:22.909 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
23:43:24.708 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=hops-measured epoch=0 iface=wlan0 hops host=104.18.32.47 measured=13 eff_ttl=10 mark=0
23:43:26.030 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=no-answer epoch=0 iface=wlan0 no-answer tcp=104.18.32.47:443 sni=chatgpt.com drop=ttl ttl=10 window=3s
23:43:32.991 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 net_type=wifi conn_id=3 dst_ip=104.18.32.47 real_sni=usa.fortunate.de5.net decoy_sni=chatgpt.com path=memfd+ttl eff_ttl=10 hops=13 swap_ms=35 settle_ms=33 rx_bytes=0 rst=false match=none err_class=eof rtt_ms=134 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=1 ipopt_fails=0 eof_fails=0 redirects_10s=3 reason=eof
23:43:33.003 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=eof-step epoch=0 iface=wlan0 eof-step host=104.18.32.47 old_ttl=10 new_ttl=11 eof_fails=1
23:43:33.012 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
23:43:33.725 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
23:43:36.100 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=hops-measured epoch=0 iface=wlan0 hops host=172.64.155.209 measured=13 eff_ttl=10 mark=0
23:44:31.974 [XRAY][DPI_EVASION] [Xray] Starting xray-core on 127.0.0.1:1825 [dpiEvasion=Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)]
23:44:32.584 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=loaded-spec epoch=0 iface=- loaded mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=auto strict=false dns_redirect=true
23:44:32.720 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=- dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
23:44:32.925 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
23:44:33.157 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 net_type=wifi conn_id=1 dst_ip=104.18.32.47 real_sni=usa.fortunate.de5.net decoy_sni=chatgpt.com path=memfd+ttl eff_ttl=10 hops=13 swap_ms=36 settle_ms=33 rx_bytes=1440 rst=false match=neither err_class=eof rtt_ms=124 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=2 reason=eof
23:44:33.168 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
23:44:33.534 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=no-answer epoch=0 iface=wlan0 no-answer tcp=104.18.32.47:443 sni=chatgpt.com drop=ttl ttl=10 window=3s
23:44:33.541 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
23:44:33.551 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-drop epoch=0 iface=wlan0 tcp=104.18.32.47:443 sni=chatgpt.com from=ttl to=ipopt rotated=true reason=no_answer_window
23:44:33.559 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 net_type=wifi conn_id=3 dst_ip=104.18.32.47 real_sni=usa.fortunate.de5.net decoy_sni=chatgpt.com path=memfd+ttl eff_ttl=10 hops=13 swap_ms=34 settle_ms=33 rx_bytes=0 rst=false match=none err_class=eof rtt_ms=116 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=2 ipopt_fails=0 eof_fails=0 redirects_10s=4 reason=eof
23:44:33.569 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=eof-step epoch=0 iface=wlan0 eof-step host=104.18.32.47 old_ttl=10 new_ttl=11 eof_fails=1
23:44:34.827 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
23:44:35.877 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=hops-measured epoch=0 iface=wlan0 hops host=104.18.32.47 measured=13 eff_ttl=10 mark=0
23:44:51.324 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
23:44:54.466 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=no-answer epoch=0 iface=wlan0 no-answer tcp=104.18.32.47:443 sni=chatgpt.com drop=ttl ttl=10 window=3s
23:45:01.426 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 net_type=wifi conn_id=6 dst_ip=104.18.32.47 real_sni=usa.fortunate.de5.net decoy_sni=chatgpt.com path=memfd+ttl eff_ttl=10 hops=13 swap_ms=38 settle_ms=37 rx_bytes=0 rst=false match=none err_class=eof rtt_ms=151 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=1 ipopt_fails=0 eof_fails=1 redirects_10s=1 reason=eof
23:45:01.455 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=eof-step epoch=0 iface=wlan0 eof-step host=104.18.32.47 old_ttl=10 new_ttl=11 eof_fails=2
23:45:01.471 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
```

## Errors (4)
```text
23:43:20.795 [XRAY][ERROR] [Xray] 2026/12/25 22:43:20.793451 from tcp:127.0.0.1:43430 rejected  proxy/socks: failed to read request > EOF
23:43:38.113 [APP][ERROR] [System] Error: SSLHandshakeException: Connection closed by peer (NativeCrypto.java:-2)
23:44:32.173 [XRAY][ERROR] [Xray] 2026/12/25 22:44:32.172423 from tcp:127.0.0.1:43544 rejected  proxy/socks: failed to read request > EOF
23:45:01.613 [APP][ERROR] [System] Error: SSLHandshakeException: Connection closed by peer (NativeCrypto.java:-2)
```
