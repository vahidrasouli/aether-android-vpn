# Diagnostic Session Summary

## Active Core & Session
- **Core**: `xray` (v`v26.12.22`)
- **Tunnel Chain**: `TUN (172.19.0.1) -> HEV -> Xray (127.0.0.1:1825) -> vless (tcp+tls)`
- **Outbound Protocol / Transport**: `vless (tcp+tls)`
- **Profile**: `🇺🇸 USA | VLESS | XHTTP • TLS 35 | 8755b6`
- **Build**: `v1.1.0-debug-b202` (`1.1.0-debug-b202`)
- **Device**: Android API `28` / ABI `arm64-v8a`
- **Network**: `wifi` | iface=`wlan0` | MTU=`1500`
- **DPI Evasion Spec**: mode=`Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)` method=`swap` sni=`chatgpt.com` ttl=`10` drop=`auto` dns_redirect=`true`
- **Session Start (UTC)**: `2026-12-25T18:52:38Z`
- **Session End (UTC)**: `2026-12-25T19:08:02Z`
- **Duration**: `15m 23s`

## Aggregated Counters
| Metric | Count |
|---|---|
| `ssl-fail` | 10 |
| `no-answer` | 10 |
| `eof-step` | 4 |
| `eof-reset` | 1 |
| `settle-cap` | 6 |
| `fallback-drop` | 4 |
| `eof_cooldown` | 0 |
| `reached` | 0 |
| `fallback-plain` | 0 |
| `churn` | 8 |
| `redirects_10s (peak)` | 719 |

## Per-Host End-of-Session State
| Host | Drop | eff_ttl | ttl_fails | ipopt_fails |
|---|---|---|---|---|
| `104.18.32.47` | `ipopt` | `12` | `2` | `0` |
| `172.64.155.209` | `ipopt` | `12` | `2` | `0` |
| `188.114.99.0` | `-` | `-` | `-` | `-` |

## Top Repeated Destinations
- `188.114.99.0:443` — 36x
- `104.18.32.47:443` — 14x
- `127.0.0.1:1825` — 12x
- `172.64.155.209:443` — 9x
- `198.18.0.2:53` — 3x

## Updater (Last 5)
_No UPDATER lines recorded._

## DPI_EVASION Timeline (90 events)
```text
19:52:38.530 [XRAY][DPI_EVASION] [Xray] Starting xray-core on 127.0.0.1:1825 [dpiEvasion=Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)]
19:52:39.103 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=loaded-spec epoch=0 iface=- loaded mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=auto strict=false dns_redirect=true
19:52:39.220 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=- dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
19:52:39.565 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
19:52:42.340 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=hops-measured epoch=0 iface=wlan0 hops host=172.64.155.209 measured=13 eff_ttl=12 mark=0
19:52:43.038 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
19:55:24.432 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=churn epoch=0 iface=wlan0 churn ip=172.64.155.209:443 count=15 window=10s avg_dur_ms=164884 rx_bytes=68523093 tx_bytes=29895 reason=close
19:55:24.776 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
19:55:24.785 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
19:55:30.490 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=net-reset epoch=1 iface=wlan0 network-change local=10.0.0.2->192.168.1.149 iface="wlan0"->"wlan0" net_type=wifi; reset ttl/dns/ip caches
19:55:33.619 [XRAY][DPI_EVASION] [Xray] Starting xray-core on 127.0.0.1:1825 [dpiEvasion=Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)]
19:55:34.606 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=loaded-spec epoch=0 iface=wlan0 loaded mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=auto strict=false dns_redirect=true
19:55:34.785 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
19:55:34.890 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
19:55:35.205 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
19:55:37.941 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=settle-cap epoch=0 iface=wlan0 transient no-answer ignored tcp=104.18.32.47:443 sni=chatgpt.com drop=ttl ttl=10 settle_capped=false grace=true suppressed=1/2
19:55:38.147 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=settle-cap epoch=0 iface=wlan0 transient no-answer ignored tcp=104.18.32.47:443 sni=chatgpt.com drop=ttl ttl=10 settle_capped=true grace=true suppressed=2/2
19:55:42.830 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=hops-measured epoch=0 iface=wlan0 hops host=104.18.32.47 measured=14 eff_ttl=14 mark=0
19:55:44.894 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 net_type=wifi conn_id=1 dst_ip=104.18.32.47 real_sni=usa.fortunate.de5.net decoy_sni=chatgpt.com path=memfd+ttl eff_ttl=10 hops=0 swap_ms=42 settle_ms=39 rx_bytes=0 rst=false match=none err_class=eof rtt_ms=155 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=3 reason=eof
19:55:44.905 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
19:55:44.970 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
19:55:45.090 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 net_type=wifi conn_id=2 dst_ip=104.18.32.47 real_sni=usa.fortunate.de5.net decoy_sni=chatgpt.com path=memfd+ttl eff_ttl=10 hops=0 swap_ms=51 settle_ms=50 rx_bytes=0 rst=false match=none err_class=eof rtt_ms=304 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=1 ipopt_fails=0 eof_fails=1 redirects_10s=2 reason=eof
19:55:45.096 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-drop epoch=0 iface=wlan0 tcp=104.18.32.47:443 sni=chatgpt.com from=ttl to=ipopt forgiven=false rtt_ms=304 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=2 ipopt_fails=0 eof_fails=2 redirects_10s=2 reason=eof
19:55:48.119 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=no-answer epoch=0 iface=wlan0 no-answer tcp=104.18.32.47:443 sni=chatgpt.com drop=ttl ttl=14 window=3s
19:55:48.124 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-drop epoch=0 iface=wlan0 tcp=104.18.32.47:443 sni=chatgpt.com from=ttl to=ipopt forgiven=false
19:55:55.076 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 net_type=wifi conn_id=4 dst_ip=104.18.32.47 real_sni=usa.fortunate.de5.net decoy_sni=chatgpt.com path=memfd+ttl eff_ttl=14 hops=14 swap_ms=39 settle_ms=37 rx_bytes=0 rst=false match=none err_class=eof rtt_ms=147 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=3 ipopt_fails=0 eof_fails=2 redirects_10s=3 reason=eof
19:55:55.102 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com count=2 suppressed=1 iface=wlan0
19:56:03.104 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=hops-measured epoch=0 iface=wlan0 hops host=172.64.155.209 measured=14 eff_ttl=13 mark=0
19:56:09.662 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com count=2 suppressed=1 iface=wlan0
19:57:34.835 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=churn epoch=0 iface=wlan0 churn ip=104.18.32.47:443 count=15 window=10s avg_dur_ms=118621 rx_bytes=111488262 tx_bytes=29479 reason=close
19:57:34.862 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=churn epoch=0 iface=wlan0 churn ip=172.64.155.209:443 count=15 window=10s avg_dur_ms=90042 rx_bytes=88898150 tx_bytes=29351 reason=close
19:57:35.208 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
19:57:37.075 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=net-reset epoch=1 iface=wlan0 network-change local=192.168.1.149->10.0.0.2 iface="wlan0"->"wlan0" net_type=wifi; reset ttl/dns/ip caches
19:57:39.777 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=settle-cap epoch=1 iface=wlan0 transient no-answer ignored tcp=172.64.155.209:443 sni=chatgpt.com drop=ttl ttl=10 settle_capped=false grace=true suppressed=1/2
19:57:39.788 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=1 iface=wlan0 net_type=wifi conn_id=12 dst_ip=172.64.155.209 real_sni=usa.fortunate.de5.net decoy_sni=chatgpt.com path=memfd+ttl eff_ttl=10 hops=0 swap_ms=32 settle_ms=31 rx_bytes=0 rst=false match=none err_class=eof rtt_ms=173 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=5 reason=eof
19:57:39.795 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=eof-step epoch=1 iface=wlan0 eof-step host=172.64.155.209 old_ttl=10 new_ttl=11 eof_fails=1
19:57:40.034 [XRAY][DPI_EVASION] [Xray] Starting xray-core on 127.0.0.1:1825 [dpiEvasion=Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)]
19:57:40.792 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=loaded-spec epoch=0 iface=wlan0 loaded mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=auto strict=false dns_redirect=true
19:57:41.101 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
19:57:41.105 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
19:57:41.248 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
19:57:41.702 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
19:57:42.075 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=settle-cap epoch=0 iface=wlan0 transient no-answer ignored tcp=104.18.32.47:443 sni=chatgpt.com drop=ttl ttl=10 settle_capped=true grace=true suppressed=1/2
19:57:42.080 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 net_type=wifi conn_id=4 dst_ip=104.18.32.47 real_sni=usa.fortunate.de5.net decoy_sni=chatgpt.com path=memfd+ttl eff_ttl=10 hops=0 swap_ms=51 settle_ms=50 rx_bytes=0 rst=false match=none err_class=eof rtt_ms=276 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=4 reason=eof
19:57:42.084 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=eof-step epoch=0 iface=wlan0 eof-step host=104.18.32.47 old_ttl=10 new_ttl=11 eof_fails=1
19:57:42.087 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
19:57:42.449 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=eof-reset epoch=0 iface=wlan0 host=104.18.32.47 drop=ttl old_eof_fails=1 used_ttl=11 cur_ttl=11 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=5 reason=tls_handshake_progress
19:57:44.319 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=hops-measured epoch=0 iface=wlan0 hops host=104.18.32.47 measured=13 eff_ttl=12 mark=0
19:59:49.502 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
20:02:28.613 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
20:02:38.791 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=no-answer epoch=0 iface=wlan0 no-answer tcp=104.18.32.47:443 sni=chatgpt.com drop=ttl ttl=12 window=3s
20:02:42.008 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=no-answer epoch=0 iface=wlan0 no-answer tcp=104.18.32.47:443 sni=chatgpt.com drop=ttl ttl=12 window=3s
20:02:42.015 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-drop epoch=0 iface=wlan0 tcp=104.18.32.47:443 sni=chatgpt.com from=ttl to=ipopt forgiven=false
20:02:45.740 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 net_type=wifi conn_id=7 dst_ip=104.18.32.47 real_sni=usa.fortunate.de5.net decoy_sni=chatgpt.com path=memfd+ttl eff_ttl=12 hops=13 swap_ms=38 settle_ms=37 rx_bytes=0 rst=false match=none err_class=eof rtt_ms=138 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=2 ipopt_fails=0 eof_fails=0 redirects_10s=2 reason=eof
20:02:45.757 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=eof-step epoch=0 iface=wlan0 eof-step host=104.18.32.47 old_ttl=12 new_ttl=13 eof_fails=1
20:02:45.824 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com count=2 suppressed=1 iface=wlan0
20:02:48.972 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 net_type=wifi conn_id=8 dst_ip=104.18.32.47 real_sni=usa.fortunate.de5.net decoy_sni=chatgpt.com path=memfd+ttl eff_ttl=12 hops=13 swap_ms=33 settle_ms=33 rx_bytes=0 rst=false match=none err_class=eof rtt_ms=128 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=2 ipopt_fails=0 eof_fails=1 redirects_10s=3 reason=eof
20:02:51.144 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=settle-cap epoch=0 iface=wlan0 transient no-answer ignored tcp=172.64.155.209:443 sni=chatgpt.com drop=ttl ttl=12 settle_capped=true grace=true suppressed=1/2
20:02:51.983 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=settle-cap epoch=0 iface=wlan0 transient no-answer ignored tcp=172.64.155.209:443 sni=chatgpt.com drop=ttl ttl=12 settle_capped=true grace=true suppressed=2/2
20:02:54.242 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=no-answer epoch=0 iface=wlan0 no-answer tcp=172.64.155.209:443 sni=chatgpt.com drop=ttl ttl=12 window=3s
20:02:55.862 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=hops-measured epoch=0 iface=wlan0 hops host=172.64.155.209 measured=30 eff_ttl=29 mark=0
20:02:58.080 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 net_type=wifi conn_id=9 dst_ip=172.64.155.209 real_sni=usa.fortunate.de5.net decoy_sni=chatgpt.com path=memfd+ttl eff_ttl=12 hops=13 swap_ms=55 settle_ms=50 rx_bytes=0 rst=false match=none err_class=eof rtt_ms=3360 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=5 reason=eof
20:02:58.104 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=eof-step epoch=0 iface=wlan0 eof-step host=172.64.155.209 old_ttl=12 new_ttl=30 eof_fails=1
20:02:58.111 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=5 suppressed=4 iface=wlan0
20:02:58.916 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 net_type=wifi conn_id=10 dst_ip=172.64.155.209 real_sni=usa.fortunate.de5.net decoy_sni=chatgpt.com path=memfd+ttl eff_ttl=12 hops=13 swap_ms=50 settle_ms=50 rx_bytes=0 rst=false match=none err_class=eof rtt_ms=4644 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=1 ipopt_fails=0 eof_fails=1 redirects_10s=12 reason=eof
20:02:58.922 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-drop epoch=0 iface=wlan0 tcp=172.64.155.209:443 sni=chatgpt.com from=ttl to=ipopt forgiven=false rtt_ms=4644 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=2 ipopt_fails=0 eof_fails=2 redirects_10s=12 reason=eof
20:03:01.167 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 net_type=wifi conn_id=11 dst_ip=172.64.155.209 real_sni=usa.fortunate.de5.net decoy_sni=chatgpt.com path=memfd+ttl eff_ttl=12 hops=13 swap_ms=52 settle_ms=50 rx_bytes=0 rst=false match=none err_class=eof rtt_ms=3210 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=2 ipopt_fails=0 eof_fails=2 redirects_10s=40 reason=eof
20:03:08.083 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=100 suppressed=99 iface=wlan0
20:03:10.654 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=churn epoch=0 iface=wlan0 churn ip=104.18.32.47:443 count=15 window=10s avg_dur_ms=328269 rx_bytes=5756487 tx_bytes=29703 reason=close
20:03:16.054 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=dns-redirect-storm epoch=0 iface=wlan0 net_type=wifi host=188.114.99.0 sni=chatgpt.com resolved=172.64.155.209:443 redirects_10s=201 rotated=true reason=reconnect_storm
20:03:16.072 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=dns-redirect-storm-summary epoch=0 cid=0 iface=wlan0 ip=- path=- ttl=0 ms=0 res=suppressed suppressed_10s=1 redirects_10s=202
20:03:21.044 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=churn epoch=0 iface=wlan0 churn ip=104.18.32.47:443 count=15 window=10s avg_dur_ms=211434 rx_bytes=2817300 tx_bytes=29415 reason=close
20:03:26.081 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=dns-redirect-storm-summary epoch=0 cid=0 iface=wlan0 ip=- path=- ttl=0 ms=0 res=suppressed suppressed_10s=672 redirects_10s=719
20:03:39.749 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=dns-redirect-storm-summary epoch=0 cid=0 iface=wlan0 ip=- path=- ttl=0 ms=0 res=suppressed suppressed_10s=558 redirects_10s=587
20:03:52.738 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=201 suppressed=200 iface=wlan0
20:04:07.596 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=2 suppressed=1 iface=wlan0
20:04:28.921 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=2 suppressed=1 iface=wlan0
20:04:43.371 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=churn epoch=0 iface=wlan0 churn ip=172.64.155.209:443 count=15 window=10s avg_dur_ms=61475 rx_bytes=1115655 tx_bytes=28935 reason=close
20:05:03.022 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=3 suppressed=2 iface=wlan0
20:05:13.573 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=2 suppressed=1 iface=wlan0
20:05:33.012 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=churn epoch=0 iface=wlan0 churn ip=104.18.32.47:443 count=15 window=10s avg_dur_ms=63870 rx_bytes=352589 tx_bytes=29351 reason=close
20:05:40.089 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
20:05:53.380 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=3 suppressed=2 iface=wlan0
20:06:15.566 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
20:06:33.024 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=2 suppressed=1 iface=wlan0
20:07:03.578 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
20:07:16.711 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=churn epoch=0 iface=wlan0 churn ip=104.18.32.47:443 count=15 window=10s avg_dur_ms=61032 rx_bytes=237285 tx_bytes=29415 reason=close
20:07:16.897 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=3 suppressed=2 iface=wlan0
20:07:30.609 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=2 suppressed=1 iface=wlan0
20:07:41.905 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=3 suppressed=2 iface=wlan0
```

## Errors (5)
```text
19:52:38.704 [XRAY][ERROR] [Xray] 2026/12/25 18:52:38.703855 from tcp:127.0.0.1:48176 rejected  proxy/socks: failed to read request > EOF
19:55:34.090 [XRAY][ERROR] [Xray] 2026/12/25 18:55:34.090101 from tcp:127.0.0.1:49218 rejected  proxy/socks: failed to read request > EOF
19:57:40.331 [XRAY][ERROR] [Xray] 2026/12/25 18:57:40.330411 from tcp:127.0.0.1:49946 rejected  proxy/socks: failed to read request > EOF
19:57:48.788 [XRAY][ERROR] [Xray] 2026/12/25 18:57:48.788056 from tcp:127.0.0.1:50008 accepted tcp:firebase-settings.crashlytics.com:443 [socks-in >> proxy]
19:57:49.224 [XRAY][ERROR] [Xray] 2026/12/25 18:57:49.222937 from tcp:127.0.0.1:50012 accepted tcp:crashlyticsreports-pa.googleapis.com:443 [socks-in >> proxy]
```
