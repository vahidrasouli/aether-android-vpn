# Diagnostic Session Summary

## Active Core & Session
- **Core**: `xray` (v`v26.12.22`)
- **Tunnel Chain**: `TUN (172.19.0.1) -> HEV -> Xray (127.0.0.1:1825) -> vless (tcp+tls)`
- **Outbound Protocol / Transport**: `vless (tcp+tls)`
- **Profile**: `🇺🇸 USA | VLESS | XHTTP • TLS 35 | 8755b6`
- **Build**: `v1.1.0-debug-b198` (`1.1.0-debug-b198`)
- **Device**: Android API `28` / ABI `arm64-v8a`
- **Network**: `wifi` | iface=`wlan0` | MTU=`1500`
- **DPI Evasion Spec**: mode=`Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)` method=`swap` sni=`chatgpt.com` ttl=`10` drop=`auto` dns_redirect=`true`
- **Session Start (UTC)**: `2026-12-25T15:45:57Z`
- **Session End (UTC)**: `2026-12-25T17:27:09Z`
- **Duration**: `1h 41m 11s`

## Aggregated Counters
| Metric | Count |
|---|---|
| `ssl-fail` | 4 |
| `no-answer` | 4 |
| `eof-step` | 4 |
| `eof-reset` | 3 |
| `settle-cap` | 1 |
| `fallback-drop` | 0 |
| `eof_cooldown` | 0 |
| `reached` | 0 |
| `fallback-plain` | 0 |
| `churn` | 1 |
| `redirects_10s (peak)` | 211 |

## Per-Host End-of-Session State
| Host | Drop | eff_ttl | ttl_fails | ipopt_fails |
|---|---|---|---|---|
| `104.18.32.47` | `ttl` | `13` | `1` | `0` |
| `188.114.99.0` | `-` | `-` | `-` | `-` |
| `172.64.155.209` | `ttl` | `13` | `0` | `0` |

## Top Repeated Destinations
- `188.114.99.0:443` — 30x
- `104.18.32.47:443` — 8x
- `127.0.0.1:1825` — 4x
- `172.64.155.209:443` — 3x
- `127.0.0.1:56960` — 2x

## Updater (Last 5)
```text
16:45:57.758 [APP][UPDATER] [Updater] PackageInstaller update committed successfully
16:46:00.742 [APP][UPDATER] [Updater] App updated to v1.1.0-debug-b198; relaunching MainActivity
```

## DPI_EVASION Timeline (56 events)
```text
16:54:33.392 [XRAY][DPI_EVASION] [Xray] Starting xray-core on 127.0.0.1:1825 [dpiEvasion=Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)]
16:54:34.872 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=loaded-spec epoch=0 iface=- loaded mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=auto strict=false dns_redirect=true
16:54:35.044 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=- dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
16:54:35.452 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
16:54:36.063 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
16:54:38.198 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=hops-measured epoch=0 iface=wlan0 hops host=172.64.155.209 measured=13 eff_ttl=11 mark=0
17:02:34.555 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
17:02:39.380 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
17:12:06.408 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com count=2 suppressed=1 iface=wlan0
17:16:39.253 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com count=2 suppressed=1 iface=wlan0
17:29:34.334 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
17:35:19.024 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
17:42:59.517 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
17:47:13.067 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
17:47:16.232 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=no-answer epoch=0 iface=wlan0 no-answer tcp=172.64.155.209:443 sni=chatgpt.com drop=ttl ttl=11 window=3s
17:47:23.170 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 net_type=wifi conn_id=13 dst_ip=172.64.155.209 real_sni=usa.fortunate.de5.net decoy_sni=chatgpt.com path=memfd+ttl eff_ttl=11 hops=13 swap_ms=37 settle_ms=34 rx_bytes=0 rst=false match=none err_class=eof rtt_ms=137 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=1 ipopt_fails=0 eof_fails=0 redirects_10s=1 reason=eof
17:47:23.181 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=eof-step epoch=0 iface=wlan0 eof-step host=172.64.155.209 old_ttl=11 new_ttl=12 eof_fails=1
17:47:23.194 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
17:47:26.348 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=no-answer epoch=0 iface=wlan0 no-answer tcp=104.18.32.47:443 sni=chatgpt.com drop=ttl ttl=10 window=3s
17:47:28.918 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=hops-measured epoch=0 iface=wlan0 hops host=104.18.32.47 measured=13 eff_ttl=11 mark=0
17:47:33.310 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 net_type=wifi conn_id=14 dst_ip=104.18.32.47 real_sni=usa.fortunate.de5.net decoy_sni=chatgpt.com path=memfd+ttl eff_ttl=10 hops=13 swap_ms=34 settle_ms=34 rx_bytes=0 rst=false match=none err_class=eof rtt_ms=136 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=2 reason=eof
17:47:33.324 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=eof-step epoch=0 iface=wlan0 eof-step host=104.18.32.47 old_ttl=10 new_ttl=12 eof_fails=1
17:47:33.331 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=2 suppressed=1 iface=wlan0
17:47:34.000 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=eof-reset epoch=0 iface=wlan0 host=104.18.32.47 drop=ttl old_eof_fails=1 used_ttl=12 cur_ttl=12 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=2 reason=tls_handshake_progress
17:51:08.696 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=2 suppressed=1 iface=wlan0
17:53:01.641 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
18:00:38.962 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
18:01:32.067 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=2 suppressed=1 iface=wlan0
18:01:35.258 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=no-answer epoch=0 iface=wlan0 no-answer tcp=104.18.32.47:443 sni=chatgpt.com drop=ttl ttl=12 window=3s
18:01:42.201 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 net_type=wifi conn_id=20 dst_ip=104.18.32.47 real_sni=usa.fortunate.de5.net decoy_sni=chatgpt.com path=memfd+ttl eff_ttl=12 hops=13 swap_ms=49 settle_ms=48 rx_bytes=0 rst=false match=none err_class=eof rtt_ms=193 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=1 ipopt_fails=0 eof_fails=0 redirects_10s=1 reason=eof
18:01:42.208 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=eof-step epoch=0 iface=wlan0 eof-step host=104.18.32.47 old_ttl=12 new_ttl=13 eof_fails=1
18:01:42.212 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
18:01:42.643 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=eof-reset epoch=0 iface=wlan0 host=172.64.155.209 drop=ttl old_eof_fails=1 used_ttl=12 cur_ttl=12 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=2 reason=tls_handshake_progress
18:02:35.612 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com count=2 suppressed=1 iface=wlan0
18:10:42.244 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
18:17:05.319 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
18:24:58.726 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
18:25:07.694 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=dns-redirect-storm epoch=0 iface=wlan0 net_type=wifi host=188.114.99.0 sni=chatgpt.com resolved=104.18.32.47:443 redirects_10s=201 rotated=true reason=reconnect_storm
18:25:08.732 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com count=335 suppressed=334 iface=wlan0
18:25:10.333 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=dns-redirect-storm epoch=0 iface=wlan0 net_type=wifi host=188.114.99.0 sni=chatgpt.com resolved=104.18.32.47:443 redirects_10s=201 rotated=true reason=reconnect_storm
18:25:18.739 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com count=978 suppressed=977 iface=wlan0
18:25:20.846 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=dns-redirect-storm epoch=0 iface=wlan0 net_type=wifi host=188.114.99.0 sni=chatgpt.com resolved=104.18.32.47:443 redirects_10s=201 rotated=true reason=reconnect_storm
18:25:26.219 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=churn epoch=0 iface=wlan0 churn ip=172.64.155.209:443 count=15 window=10s avg_dur_ms=794169 rx_bytes=130437597 tx_bytes=28935 reason=close
18:25:28.748 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com count=858 suppressed=857 iface=wlan0
18:25:32.978 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=dns-redirect-storm epoch=0 iface=wlan0 net_type=wifi host=188.114.99.0 sni=chatgpt.com resolved=104.18.32.47:443 redirects_10s=201 rotated=true reason=reconnect_storm
18:25:38.761 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com count=906 suppressed=905 iface=wlan0
18:25:40.266 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=dns-redirect-storm epoch=0 iface=wlan0 net_type=wifi host=188.114.99.0 sni=chatgpt.com resolved=104.18.32.47:443 redirects_10s=201 rotated=true reason=reconnect_storm
18:25:48.763 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com count=983 suppressed=982 iface=wlan0
18:25:51.039 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=dns-redirect-storm epoch=0 iface=wlan0 net_type=wifi host=188.114.99.0 sni=chatgpt.com resolved=104.18.32.47:443 redirects_10s=201 rotated=true reason=reconnect_storm
18:25:58.777 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com count=851 suppressed=850 iface=wlan0
18:26:13.381 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=settle-cap epoch=0 iface=wlan0 transient no-answer ignored tcp=172.64.155.209:443 sni=chatgpt.com drop=ttl ttl=12 settle_capped=false grace=true suppressed=1/2
18:26:20.316 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 net_type=wifi conn_id=26 dst_ip=172.64.155.209 real_sni=usa.fortunate.de5.net decoy_sni=chatgpt.com path=memfd+ttl eff_ttl=12 hops=13 swap_ms=40 settle_ms=39 rx_bytes=0 rst=false match=none err_class=eof rtt_ms=143 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=211 reason=eof
18:26:20.334 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=eof-step epoch=0 iface=wlan0 eof-step host=172.64.155.209 old_ttl=12 new_ttl=13 eof_fails=1
18:26:20.431 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com count=211 suppressed=210 iface=wlan0
18:26:20.867 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=eof-reset epoch=0 iface=wlan0 host=172.64.155.209 drop=ttl old_eof_fails=1 used_ttl=13 cur_ttl=13 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=1 reason=tls_handshake_progress
18:26:36.087 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com count=3 suppressed=2 iface=wlan0
```

## Errors (1)
```text
16:54:34.177 [XRAY][ERROR] [Xray] 2026/12/25 15:54:34.175750 from tcp:127.0.0.1:45906 rejected  proxy/socks: failed to read request > EOF
```
