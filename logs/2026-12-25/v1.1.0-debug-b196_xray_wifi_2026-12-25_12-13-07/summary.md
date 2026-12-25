# Diagnostic Session Summary

## Active Core & Session
- **Core**: `xray` (v`v26.12.22`)
- **Tunnel Chain**: `TUN (172.19.0.1) -> HEV -> Xray (127.0.0.1:1825) -> vless (tcp+tls)`
- **Outbound Protocol / Transport**: `vless (tcp+tls)`
- **Profile**: `🇺🇸 USA | VLESS | XHTTP • TLS 35 | 8755b6`
- **Build**: `v1.1.0-debug-b196` (`1.1.0-debug-b196`)
- **Device**: Android API `28` / ABI `arm64-v8a`
- **Network**: `wifi` | iface=`wlan0` | MTU=`1500`
- **DPI Evasion Spec**: mode=`Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)` method=`swap` sni=`chatgpt.com` ttl=`10` drop=`auto` dns_redirect=`true`
- **Session Start (UTC)**: `2026-12-25T11:28:20Z`
- **Session End (UTC)**: `2026-12-25T12:13:06Z`
- **Duration**: `44m 46s`

## Aggregated Counters
| Metric | Count |
|---|---|
| `ssl-fail` | 2 |
| `no-answer` | 2 |
| `eof-step` | 2 |
| `eof-reset` | 0 |
| `settle-cap` | 0 |
| `fallback-drop` | 2 |
| `eof_cooldown` | 0 |
| `reached` | 0 |
| `fallback-plain` | 0 |
| `churn` | 3 |
| `redirects_10s (peak)` | 1 |

## DPI_EVASION Timeline (57 events)
```text
14:59:18.471 [XRAY][DPI_EVASION] [Xray] Starting xray-core on 127.0.0.1:1825 [dpiEvasion=Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)]
14:59:19.873 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=loaded-spec epoch=0 iface=- loaded mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=auto strict=false dns_redirect=true
14:59:23.324 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=hops-measured epoch=0 iface=wlan0 hops host=172.64.155.209 measured=13 eff_ttl=11 mark=0
14:59:20.199 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=- dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
14:59:20.494 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
14:59:20.818 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
14:59:23.730 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
15:15:16.889 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
15:18:56.451 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
15:29:11.444 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
15:29:44.456 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
15:33:33.710 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
15:33:53.152 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com count=2 suppressed=1 iface=wlan0
15:34:31.035 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com count=2 suppressed=1 iface=wlan0
15:35:08.794 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
15:35:31.230 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com count=2 suppressed=1 iface=wlan0
15:35:34.378 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=no-answer epoch=0 iface=wlan0 no-answer tcp=172.64.155.209:443 sni=chatgpt.com drop=ttl ttl=11 window=3s
15:35:41.341 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 net_type=wifi ssl_fail conn_id=16 dst_ip=172.64.155.209 real_sni=usa.fortunate.de5.net decoy_sni=chatgpt.com path=memfd+ttl eff_ttl=11 hops=13 swap_ms=38 settle_ms=37 rx_bytes=0 rst=false match=none err_class=eof rtt_ms=151 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=1 ipopt_fails=0 eof_fails=0 redirects_10s=1 reason=eof
15:35:41.357 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=eof-step epoch=0 iface=wlan0 eof-step host=172.64.155.209 old_ttl=11 new_ttl=12 eof_fails=1
15:35:41.361 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-drop epoch=0 iface=wlan0 lvl=WARN comp=fallback-drop epoch=0 iface=wlan0 tcp=172.64.155.209:443 sni=chatgpt.com from=ttl to=ipopt forgiven=false rtt_ms=151 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=2 ipopt_fails=0 eof_fails=1 redirects_10s=1 reason=eof
15:35:41.369 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
15:35:44.680 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=hops-measured epoch=0 iface=wlan0 hops host=104.18.32.47 measured=13 eff_ttl=11 mark=0
15:36:12.259 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=2 suppressed=1 iface=wlan0
15:36:15.400 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=no-answer epoch=0 iface=wlan0 no-answer tcp=104.18.32.47:443 sni=chatgpt.com drop=ttl ttl=11 window=3s
15:36:22.360 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 net_type=wifi ssl_fail conn_id=18 dst_ip=104.18.32.47 real_sni=usa.fortunate.de5.net decoy_sni=chatgpt.com path=memfd+ttl eff_ttl=11 hops=13 swap_ms=35 settle_ms=34 rx_bytes=0 rst=false match=none err_class=eof rtt_ms=138 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=1 ipopt_fails=0 eof_fails=0 redirects_10s=1 reason=eof
15:36:22.367 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=eof-step epoch=0 iface=wlan0 eof-step host=104.18.32.47 old_ttl=11 new_ttl=12 eof_fails=1
15:36:22.374 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-drop epoch=0 iface=wlan0 lvl=WARN comp=fallback-drop epoch=0 iface=wlan0 tcp=104.18.32.47:443 sni=chatgpt.com from=ttl to=ipopt forgiven=false rtt_ms=138 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=2 ipopt_fails=0 eof_fails=1 redirects_10s=1 reason=eof
15:36:22.378 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
15:36:33.415 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=2 suppressed=1 iface=wlan0
15:36:51.976 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
15:37:04.600 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
15:37:14.968 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
15:37:29.997 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
15:37:40.883 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
15:37:55.643 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
15:38:11.134 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
15:38:22.439 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
15:38:37.886 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
15:38:49.215 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
15:39:06.418 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
15:39:12.076 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=churn epoch=0 iface=wlan0 churn ip=104.18.32.47:443 count=15 window=10s avg_dur_ms=60836 rx_bytes=170880 tx_bytes=29895 reason=close
15:39:21.405 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
15:39:39.900 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=2 suppressed=1 iface=wlan0
15:39:50.252 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=churn epoch=0 iface=wlan0 churn ip=104.18.32.47:443 count=15 window=10s avg_dur_ms=60944 rx_bytes=300780 tx_bytes=30375 reason=close
15:39:51.209 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
15:40:06.085 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=3 suppressed=2 iface=wlan0
15:40:18.755 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=2 suppressed=1 iface=wlan0
15:40:23.627 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=churn epoch=0 iface=wlan0 churn ip=104.18.32.47:443 count=15 window=10s avg_dur_ms=60850 rx_bytes=193088 tx_bytes=29543 reason=close
15:40:33.285 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=3 suppressed=2 iface=wlan0
15:40:48.844 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=2 suppressed=1 iface=wlan0
15:41:04.103 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=2 suppressed=1 iface=wlan0
15:41:23.472 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
15:41:43.565 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
15:41:57.706 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
15:42:13.944 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=2 suppressed=1 iface=wlan0
15:42:32.147 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
15:42:53.110 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=2 suppressed=1 iface=wlan0
```

## Errors (1)
```text
14:59:19.243 [XRAY][ERROR] [Xray] 2026/12/25 11:29:19.242125 from tcp:127.0.0.1:57198 rejected  proxy/socks: failed to read request > EOF
```
