# Diagnostic Session Summary

## Active Core & Session
- **Core**: `xray` (v`v26.12.22`)
- **Tunnel Chain**: `TUN (172.19.0.1) -> HEV -> Xray (127.0.0.1:1825) -> vless (ws+tls)`
- **Outbound Protocol / Transport**: `vless (ws+tls)`
- **Profile**: `Decoy222 🌐 Anycast-IP | 🇦🇺 🇩🇪 🇸🇬 🇺🇸 | [BL] | 5bcdbe`
- **Build**: `v1.1.0-debug-b251` (`1.1.0-debug-b251`)
- **Device**: Android API `28` / ABI `arm64-v8a`
- **Network**: `wifi` | iface=`wlan0` | MTU=`1500`
- **DPI Evasion Spec**: mode=`Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)` method=`swap` sni=`chatgpt.com` ttl=`10` drop=`auto` dns_redirect=`true`
- **Session Start (UTC)**: `2026-12-27T20:40:13Z`
- **Session End (UTC)**: `2026-12-27T20:42:50Z`
- **Duration**: `2m 37s`

## Aggregated Counters
| Metric | Count |
|---|---|
| `ssl-fail` | 8 |
| `no-answer` | 1 |
| `eof-step` | 0 |
| `eof-reset` | 0 |
| `settle-cap` | 11 |
| `fallback-drop` | 3 |
| `eof_cooldown` | 1 |
| `reached` | 0 |
| `fallback-plain` | 2 |
| `churn` | 0 |
| `redirects_10s (peak)` | 9 |

## Per-Host End-of-Session State
| Host | Drop | eff_ttl | ttl_fails | ipopt_fails |
|---|---|---|---|---|
| `172.64.155.209` | `ttl` | `10` | `0` | `0` |
| `104.18.32.47` | `frag_tcp` | `0` | `0` | `0` |

## Top Repeated Destinations
- `188.114.99.0:443` — 122x
- `104.18.32.47:443` — 19x
- `149.154.167.92:443` — 18x
- `172.64.155.209:443` — 14x
- `149.154.167.222:5222` — 9x

## Updater (Last 5)
```text
21:40:13.335 [APP][UPDATER] [Updater] App updated to v1.1.0-debug-b251; relaunching MainActivity
```

## DPI_EVASION Timeline (235 events)
```text
21:40:46.613 [XRAY][DPI_EVASION] [Xray] Starting xray-core on 127.0.0.1:1825 [dpiEvasion=Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)] [iface=wlan0 netType=wifi epoch=1]
21:40:47.346 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=loaded-spec epoch=0 iface=wlan0 loaded mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=auto strict=false dns_redirect=true
21:40:47.480 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
21:40:47.586 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:40:47.605 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=1 ip=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto
21:40:47.668 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
21:40:47.670 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=68 settle_ms=67 settle_capped=false rtt_ms=135 pre_ms=0 post_ms=67 wmem_ms=0
21:40:47.672 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=1 tcp=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=1977 swap_ms=68 settle_ms=67
21:40:47.730 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:40:47.734 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=2 ip=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto
21:40:47.792 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
21:40:47.859 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=69 settle_ms=67 settle_capped=false rtt_ms=135 pre_ms=0 post_ms=69 wmem_ms=0
21:40:47.866 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=2 tcp=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=1945 swap_ms=69 settle_ms=67
21:40:47.892 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=302 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=neither
21:40:47.904 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
21:40:47.911 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:40:47.914 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=3 ip=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto
21:40:47.990 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:40:47.994 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=4 ip=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto
21:40:47.998 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=87 settle_ms=81 settle_capped=false rtt_ms=162 pre_ms=0 post_ms=87 wmem_ms=0
21:40:48.001 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=3 tcp=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=1977 swap_ms=87 settle_ms=81
21:40:48.064 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=69 settle_ms=67 settle_capped=false rtt_ms=135 pre_ms=0 post_ms=68 wmem_ms=0
21:40:48.068 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=4 tcp=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=1945 swap_ms=69 settle_ms=67
21:40:48.162 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
21:40:48.390 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:40:48.394 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=5 ip=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto
21:40:48.401 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:40:48.407 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:40:48.525 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=120 settle_ms=120 settle_capped=true rtt_ms=417 pre_ms=0 post_ms=120 wmem_ms=0
21:40:48.534 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=5 tcp=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=1977 swap_ms=120 settle_ms=120
21:40:48.594 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 net_type=wifi conn_id=4 dst_ip=172.64.155.209 real_sni=xx.jimobenpao.com decoy_sni=chatgpt.com path=memfd+ipopt eff_ttl=10 hops=13 swap_ms=69 settle_ms=67 rx_bytes=7 rst=false match=neither err_class=alert rtt_ms=120 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=7 reason=alert
21:40:48.602 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 iface=wlan0 net_type=wifi host=172.64.155.209 sni=chatgpt.com ttl_s=600 rotated=true rtt_ms=120 plain_rem_s=599 ipopt_cd_s=59 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=7 reason=alert_immediate
21:40:48.610 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=596 srv_sid_len=-1 decoy_sid_len=32 real_sid_len=32 match=neither
21:40:48.624 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 net_type=wifi conn_id=3 dst_ip=172.64.155.209 real_sni=xx.jimobenpao.com decoy_sni=chatgpt.com path=memfd+ipopt eff_ttl=10 hops=13 swap_ms=87 settle_ms=81 rx_bytes=7 rst=false match=neither err_class=alert rtt_ms=143 plain_rem_s=599 ipopt_cd_s=59 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=7 reason=alert
21:40:48.641 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=695 srv_sid_len=-1 decoy_sid_len=32 real_sid_len=32 match=neither
21:40:48.698 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:40:48.816 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=402 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
21:40:48.825 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=415 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
21:40:48.884 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:40:49.639 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 tcp=172.64.155.209:443 sni=chatgpt.com drop=ipopt ttl=10 rx=11157 tx=3651 dur_ms=1235 rtt_ms=0 plain_rem_s=598 ipopt_cd_s=58 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=9 reason=short_confirmed_close
... (76 intermediate DPI_EVASION lines omitted; see full.log) ...
21:41:18.341 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=12 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=8020 rx_bytes=24614 duration_ms=26979 stage=confirmed_close err=clean_close
21:41:18.351 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=20 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=4817 rx_bytes=8014 duration_ms=6439 stage=confirmed_close err=clean_close
21:41:18.493 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=hit host=104.18.32.47 net=wlan0|wifi hits=15 misses=9 hit_rate=0.62 pool=1
21:41:18.554 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:41:18.561 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=warm host=104.18.32.47 net=wlan0|wifi warmed=18 pool=2
21:41:25.116 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 tcp=104.18.32.47:443 sni=chatgpt.com drop=ipopt ttl=10 rx=6086 tx=5929 dur_ms=10717 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=9 reason=short_confirmed_close count=3 suppressed=2 iface=wlan0
21:41:25.128 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=23 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=5929 rx_bytes=6086 duration_ms=10720 stage=confirmed_timeout err=short_confirmed_close
21:41:25.795 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=19 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=15159 rx_bytes=16540 duration_ms=14022 stage=confirmed_close err=clean_close
21:41:26.086 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=22 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=8664 rx_bytes=12495 duration_ms=11807 stage=confirmed_close err=clean_close
21:41:28.250 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=9 suppressed=8 iface=wlan0
21:41:28.254 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=hit host=104.18.32.47 net=wlan0|wifi hits=16 misses=9 hit_rate=0.64 pool=1
21:41:28.288 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 swap_ms=68 settle_ms=67 settle_capped=false rtt_ms=134 pre_ms=0 post_ms=68 wmem_ms=0 count=9 suppressed=8 iface=wlan0
21:41:28.292 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 fired cid=25 tcp=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=1945 swap_ms=68 settle_ms=67 count=9 suppressed=8 iface=wlan0
21:41:28.311 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:41:28.316 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 cid=27 ip=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto count=9 suppressed=8 iface=wlan0
21:41:28.321 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=warm host=104.18.32.47 net=wlan0|wifi warmed=19 pool=2
21:41:28.522 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 first_rx_ms=301 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real count=9 suppressed=8 iface=wlan0
21:41:29.838 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=hit host=104.18.32.47 net=wlan0|wifi hits=17 misses=9 hit_rate=0.65 pool=1
21:41:29.884 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:41:29.889 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=warm host=104.18.32.47 net=wlan0|wifi warmed=20 pool=2
21:41:33.239 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=25 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=2904 rx_bytes=4544 duration_ms=18336 stage=short_confirmed_close err=short_confirmed_close
21:41:33.251 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-drop epoch=0 iface=wlan0 tcp=104.18.32.47:443 sni=chatgpt.com from=ipopt to=frag reason=short_confirmed_close
21:41:34.812 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=26 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=2849 rx_bytes=4545 duration_ms=16238 stage=short_confirmed_close err=short_confirmed_close
21:41:37.001 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=hit host=104.18.32.47 net=wlan0|wifi hits=18 misses=9 hit_rate=0.67 pool=1
21:41:37.082 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=frag cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:41:37.089 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=warm host=104.18.32.47 net=wlan0|wifi warmed=21 pool=2
21:41:40.232 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=3 suppressed=2 iface=wlan0
21:41:40.233 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=hit host=104.18.32.47 net=wlan0|wifi hits=19 misses=9 hit_rate=0.68 pool=1
21:41:40.293 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 swap_ms=70 settle_ms=69 settle_capped=false rtt_ms=138 pre_ms=0 post_ms=70 wmem_ms=0 count=3 suppressed=2 iface=wlan0
21:41:40.298 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 fired cid=28 tcp=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=1977 swap_ms=70 settle_ms=69 count=3 suppressed=2 iface=wlan0
21:41:40.310 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=frag cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:41:40.313 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 cid=30 ip=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=frag cfg_drop=auto count=3 suppressed=2 iface=wlan0
21:41:40.315 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=warm host=104.18.32.47 net=wlan0|wifi warmed=22 pool=2
21:41:40.522 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 first_rx_ms=300 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real count=3 suppressed=2 iface=wlan0
21:41:42.515 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=hit host=104.18.32.47 net=wlan0|wifi hits=20 misses=9 hit_rate=0.69 pool=1
21:41:42.520 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-frag epoch=0 iface=wlan0 cid=29 variant=tls_rec host=104.18.32.47 sni=chatgpt.com sni_found=true sni_start=1987 sni_end=2004 cuts=[1991 1995 1999] segs=4 delay_ms=6 tx=2009 bytes=2009
21:41:42.560 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:41:42.565 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=warm host=104.18.32.47 net=wlan0|wifi warmed=23 pool=2
21:41:48.028 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 tcp=104.18.32.47:443 sni=chatgpt.com drop=ipopt ttl=10 rx=4541 tx=4244 dur_ms=18136 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=2 reason=short_confirmed_close count=3 suppressed=2 iface=wlan0
21:41:48.034 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=28 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=4244 rx_bytes=4541 duration_ms=18136 stage=short_confirmed_close err=short_confirmed_close
21:41:49.742 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=29 dst_ip=104.18.32.47 real_sni=chatgpt.com drop_mode=frag cfg_ttl=10 eff_ttl=0 measured_hops=13 tx_bytes=3202 rx_bytes=4544 duration_ms=12636 stage=short_confirmed_close err=short_confirmed_close
21:41:49.752 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-drop epoch=0 iface=wlan0 tcp=104.18.32.47:443 sni=chatgpt.com from=frag to=frag_tcp reason=short_confirmed_close
21:41:50.241 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=2 suppressed=1 iface=wlan0
21:41:50.246 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=hit host=104.18.32.47 net=wlan0|wifi hits=21 misses=9 hit_rate=0.70 pool=1
21:41:50.277 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-frag epoch=0 iface=wlan0 cid=30 variant=tls_rec host=104.18.32.47 sni=chatgpt.com sni_found=true sni_start=367 sni_end=384 cuts=[371 375 379] segs=4 delay_ms=6 tx=1977 bytes=1977
21:41:50.323 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=frag_tcp cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:41:50.327 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 cid=32 ip=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=frag_tcp cfg_drop=auto count=2 suppressed=1 iface=wlan0
21:41:50.332 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=warm host=104.18.32.47 net=wlan0|wifi warmed=24 pool=2
21:41:50.554 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=hit host=104.18.32.47 net=wlan0|wifi hits=22 misses=9 hit_rate=0.71 pool=1
21:41:50.612 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=74 settle_ms=74 settle_capped=false rtt_ms=148 pre_ms=0 post_ms=74 wmem_ms=0
21:41:50.622 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=31 tcp=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=1977 swap_ms=74 settle_ms=74
21:41:50.734 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=frag_tcp cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:41:50.744 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=warm host=104.18.32.47 net=wlan0|wifi warmed=25 pool=2
21:41:50.895 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 first_rx_ms=359 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real count=3 suppressed=2 iface=wlan0
21:41:51.225 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=17 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=5888 rx_bytes=8994 duration_ms=48283 stage=confirmed_close err=clean_close
21:41:53.182 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=31 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=4802 rx_bytes=5970 duration_ms=10622 stage=short_confirmed_close err=short_confirmed_close
21:41:59.617 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=hit host=104.18.32.47 net=wlan0|wifi hits=23 misses=9 hit_rate=0.72 pool=1
21:41:59.664 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-frag epoch=0 iface=wlan0 cid=32 variant=tcp_seg host=104.18.32.47 sni=chatgpt.com sni_found=true sni_start=135 sni_end=152 cuts=[139 143 147] segs=4 delay_ms=75 tx=1945 bytes=1945
21:41:59.681 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=frag_tcp cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:41:59.689 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=warm host=104.18.32.47 net=wlan0|wifi warmed=26 pool=2
21:42:00.516 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=24 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=3307 rx_bytes=9025 duration_ms=46092 stage=confirmed_close err=clean_close
21:42:01.134 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=3 suppressed=2 iface=wlan0
21:42:01.144 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=hit host=104.18.32.47 net=wlan0|wifi hits=24 misses=9 hit_rate=0.73 pool=1
21:42:01.196 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-frag epoch=0 iface=wlan0 cid=33 variant=tcp_seg host=104.18.32.47 sni=chatgpt.com sni_found=true sni_start=1666 sni_end=1683 cuts=[1670 1674 1678] segs=4 delay_ms=75 tx=1945 bytes=1945
21:42:01.211 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=frag_tcp cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:42:01.217 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 cid=35 ip=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=frag_tcp cfg_drop=auto count=3 suppressed=2 iface=wlan0
21:42:01.223 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=warm host=104.18.32.47 net=wlan0|wifi warmed=27 pool=2
21:42:01.307 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 first_rx_ms=109 srv_sid_len=32 decoy_sid_len=0 real_sid_len=32 match=real count=2 suppressed=1 iface=wlan0
21:42:01.398 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=hit host=104.18.32.47 net=wlan0|wifi hits=25 misses=9 hit_rate=0.74 pool=1
21:42:01.417 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=hit host=104.18.32.47 net=wlan0|wifi hits=26 misses=9 hit_rate=0.74 pool=0
21:42:01.462 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-frag epoch=0 iface=wlan0 cid=34 variant=tcp_seg host=104.18.32.47 sni=chatgpt.com sni_found=true sni_start=1654 sni_end=1671 cuts=[1658 1662 1666] segs=4 delay_ms=75 tx=1977 bytes=1977
21:42:01.466 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-frag epoch=0 iface=wlan0 cid=35 variant=tcp_seg host=104.18.32.47 sni=chatgpt.com sni_found=true sni_start=1955 sni_end=1972 cuts=[1959 1963 1967] segs=4 delay_ms=75 tx=1977 bytes=1977
21:42:01.469 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=frag_tcp cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:42:01.473 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=warm host=104.18.32.47 net=wlan0|wifi warmed=28 pool=1
21:42:01.477 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=frag_tcp cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:42:01.479 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=warm host=104.18.32.47 net=wlan0|wifi warmed=29 pool=2
21:42:05.386 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 tcp=104.18.32.47:443 sni=chatgpt.com drop=frag ttl=0 rx=5965 tx=5764 dur_ms=25076 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=3 reason=short_confirmed_close count=3 suppressed=2 iface=wlan0
21:42:05.394 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=30 dst_ip=104.18.32.47 real_sni=chatgpt.com drop_mode=frag cfg_ttl=10 eff_ttl=0 measured_hops=13 tx_bytes=5764 rx_bytes=5965 duration_ms=25076 stage=confirmed_timeout err=short_confirmed_close
21:42:10.865 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=hit host=104.18.32.47 net=wlan0|wifi hits=27 misses=9 hit_rate=0.75 pool=1
21:42:10.878 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=hit host=104.18.32.47 net=wlan0|wifi hits=28 misses=9 hit_rate=0.76 pool=0
21:42:10.936 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-frag epoch=0 iface=wlan0 cid=36 variant=tcp_seg host=104.18.32.47 sni=chatgpt.com sni_found=true sni_start=1955 sni_end=1972 cuts=[1959 1963 1967] segs=4 delay_ms=75 tx=2009 bytes=2009
21:42:10.943 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-frag epoch=0 iface=wlan0 cid=37 variant=tcp_seg host=104.18.32.47 sni=chatgpt.com sni_found=true sni_start=143 sni_end=160 cuts=[147 151 155] segs=4 delay_ms=75 tx=1913 bytes=1913
21:42:10.949 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=frag_tcp cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:42:10.952 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=warm host=104.18.32.47 net=wlan0|wifi warmed=30 pool=1
21:42:10.969 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=frag_tcp cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:42:10.971 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=warm host=104.18.32.47 net=wlan0|wifi warmed=31 pool=2
21:42:11.308 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=33 dst_ip=104.18.32.47 real_sni=chatgpt.com drop_mode=frag_tcp cfg_ttl=10 eff_ttl=0 measured_hops=13 tx_bytes=4367 rx_bytes=4732 duration_ms=20575 stage=confirmed_timeout err=short_confirmed_close
21:42:18.676 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=5 suppressed=4 iface=wlan0
21:42:18.683 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=hit host=104.18.32.47 net=wlan0|wifi hits=29 misses=9 hit_rate=0.76 pool=1
21:42:18.731 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-frag epoch=0 iface=wlan0 cid=38 variant=tcp_seg host=104.18.32.47 sni=chatgpt.com sni_found=true sni_start=127 sni_end=144 cuts=[131 135 139] segs=4 delay_ms=75 tx=1977 bytes=1977
21:42:18.816 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=frag_tcp cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:42:18.822 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 cid=40 ip=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=frag_tcp cfg_drop=auto count=5 suppressed=4 iface=wlan0
21:42:18.835 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=warm host=104.18.32.47 net=wlan0|wifi warmed=32 pool=2
21:42:18.850 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 first_rx_ms=118 srv_sid_len=32 decoy_sid_len=0 real_sid_len=32 match=real count=5 suppressed=4 iface=wlan0
21:42:19.260 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=27 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=5072 rx_bytes=9049 duration_ms=50949 stage=confirmed_close err=clean_close
21:42:19.618 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=34 dst_ip=104.18.32.47 real_sni=chatgpt.com drop_mode=frag_tcp cfg_ttl=10 eff_ttl=0 measured_hops=13 tx_bytes=7834 rx_bytes=11074 duration_ms=19937 stage=confirmed_close err=clean_close
21:42:24.821 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=8 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=3349 rx_bytes=9807 duration_ms=96122 stage=confirmed_close err=clean_close
21:42:32.188 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
21:42:32.192 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=39 dst_ip=104.18.32.47 real_sni=- drop_mode=frag_tcp cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=0 rx_bytes=0 duration_ms=21203 stage=no_attempt_close err=clean_close
21:42:32.195 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=hit host=104.18.32.47 net=wlan0|wifi hits=30 misses=9 hit_rate=0.77 pool=0
21:42:32.261 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-frag epoch=0 iface=wlan0 cid=40 variant=tcp_seg host=104.18.32.47 sni=chatgpt.com sni_found=true sni_start=1655 sni_end=1672 cuts=[1659 1663 1667] segs=4 delay_ms=75 tx=1977 bytes=1977
21:42:32.271 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=frag_tcp cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:42:32.273 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=41 ip=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=frag_tcp cfg_drop=auto
21:42:32.278 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=warm host=104.18.32.47 net=wlan0|wifi warmed=33 pool=1
21:42:32.361 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=102 srv_sid_len=32 decoy_sid_len=0 real_sid_len=32 match=real
21:42:33.161 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=16 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=4573 rx_bytes=10010 duration_ms=92184 stage=confirmed_close err=clean_close
21:42:37.042 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=hit host=104.18.32.47 net=wlan0|wifi hits=31 misses=9 hit_rate=0.78 pool=0
21:42:37.108 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-frag epoch=0 iface=wlan0 cid=41 variant=tcp_seg host=104.18.32.47 sni=chatgpt.com sni_found=true sni_start=136 sni_end=153 cuts=[140 144 148] segs=4 delay_ms=75 tx=1945 bytes=1945
21:42:37.143 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=frag_tcp cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:42:37.149 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=warm host=104.18.32.47 net=wlan0|wifi warmed=34 pool=1
21:42:37.998 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=38 dst_ip=104.18.32.47 real_sni=chatgpt.com drop_mode=frag_tcp cfg_ttl=10 eff_ttl=0 measured_hops=13 tx_bytes=7489 rx_bytes=22447 duration_ms=27049 stage=confirmed_close err=clean_close
21:42:40.851 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=hit host=104.18.32.47 net=wlan0|wifi hits=32 misses=9 hit_rate=0.78 pool=0
21:42:40.924 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-frag epoch=0 iface=wlan0 cid=42 variant=tcp_seg host=104.18.32.47 sni=chatgpt.com sni_found=true sni_start=1593 sni_end=1610 cuts=[1597 1601 1605] segs=4 delay_ms=75 tx=1977 bytes=1977
21:42:40.938 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=frag_tcp cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:42:40.942 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=warm host=104.18.32.47 net=wlan0|wifi warmed=35 pool=1
21:42:40.945 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=frag_tcp cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:42:41.018 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-frag epoch=0 iface=wlan0 cid=44 variant=tcp_seg host=104.18.32.47 sni=chatgpt.com sni_found=true sni_start=127 sni_end=144 cuts=[131 135 139] segs=4 delay_ms=75 tx=2009 bytes=2009
21:42:41.830 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=37 dst_ip=104.18.32.47 real_sni=chatgpt.com drop_mode=frag_tcp cfg_ttl=10 eff_ttl=0 measured_hops=13 tx_bytes=8167 rx_bytes=71117 duration_ms=40357 stage=confirmed_close err=clean_close
21:42:41.843 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=36 dst_ip=104.18.32.47 real_sni=chatgpt.com drop_mode=frag_tcp cfg_ttl=10 eff_ttl=0 measured_hops=13 tx_bytes=9902 rx_bytes=69553 duration_ms=40361 stage=confirmed_close err=clean_close
```

## Errors (11)
```text
21:40:46.691 [XRAY][ERROR] [Xray] 2026/12/27 20:40:46.672758 [Warning] common/errors: The feature WebSocket transport (with ALPN http/1.1, etc.) is deprecated, not recommended for using and might be removed. Please migrate to XHTTP H2 & H3 as soon as possible.
21:40:46.695 [XRAY][ERROR] [Xray] 2026/12/27 20:40:46.673313 [Warning] common/errors: This feature "host" in "headers" is deprecated, will be removed soon and being migrated to independent "host". Please update your config(s) according to release note and documentation before removal.
21:40:46.749 [XRAY][ERROR] [Xray] 2026/12/27 20:40:46.747906 [Info] [3910180805] app/proxyman/inbound: connection ends > proxy/socks: failed to read request > proxy/socks: failed to read request > EOF
21:40:46.754 [XRAY][ERROR] [Xray] 2026/12/27 20:40:46.748001 from tcp:127.0.0.1:45612 rejected  proxy/socks: failed to read request > EOF
21:40:47.898 [XRAY][ERROR] [Xray] 2026/12/27 20:40:47.895876 [Error] [1745206389] transport/internet/websocket: failed to dial to 188.114.99.0:443 > tls: server did not echo the legacy session ID
21:40:48.616 [XRAY][ERROR] [Xray] 2026/12/27 20:40:48.591099 [Error] [1745206389] transport/internet/websocket: failed to dial to 188.114.99.0:443 > remote error: tls: protocol version not supported
21:40:48.648 [XRAY][ERROR] [Xray] 2026/12/27 20:40:48.607440 [Error] [3454618961] transport/internet/websocket: failed to dial to 188.114.99.0:443 > remote error: tls: error decoding message
21:40:49.656 [XRAY][ERROR] [Xray] 2026/12/27 20:40:49.639233 [Info] [1488354643] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > write tcp 127.0.0.1:1825->127.0.0.1:45650: write: broken pipe
21:40:50.515 [XRAY][ERROR] [Xray] 2026/12/27 20:40:50.477877 [Info] [1745206389] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer request payload > websocket: close sent
21:40:59.228 [XRAY][ERROR] [Xray] 2026/12/27 20:40:59.221207 [Info] [2703295708] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > write tcp 127.0.0.1:1825->127.0.0.1:45704: write: broken pipe
21:41:02.874 [XRAY][ERROR] [Xray] 2026/12/27 20:41:02.846482 [Error] [2310441447] transport/internet/websocket: failed to dial to 188.114.99.0:443 > EOF
```
