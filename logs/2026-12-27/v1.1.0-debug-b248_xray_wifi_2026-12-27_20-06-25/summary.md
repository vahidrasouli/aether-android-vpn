# Diagnostic Session Summary

## Active Core & Session
- **Core**: `xray` (v`v26.12.22`)
- **Tunnel Chain**: `TUN (172.19.0.1) -> HEV -> Xray (127.0.0.1:1825) -> vless (ws+tls)`
- **Outbound Protocol / Transport**: `vless (ws+tls)`
- **Profile**: `F&F SG 🇸🇬 | @Raydikalx | BE1932 | 621916`
- **Build**: `v1.1.0-debug-b248` (`1.1.0-debug-b248`)
- **Device**: Android API `28` / ABI `arm64-v8a`
- **Network**: `wifi` | iface=`wlan0` | MTU=`1500`
- **DPI Evasion Spec**: mode=`Decoy SNI (chatgpt.com, swap, TTL 10)` method=`swap` sni=`chatgpt.com` ttl=`10` drop=`auto` dns_redirect=`false`
- **Session Start (UTC)**: `2026-12-27T19:52:58Z`
- **Session End (UTC)**: `2026-12-27T20:06:25Z`
- **Duration**: `13m 26s`

## Aggregated Counters
| Metric | Count |
|---|---|
| `ssl-fail` | 6 |
| `no-answer` | 0 |
| `eof-step` | 2 |
| `eof-reset` | 0 |
| `settle-cap` | 7 |
| `fallback-drop` | 0 |
| `eof_cooldown` | 0 |
| `reached` | 0 |
| `fallback-plain` | 0 |
| `churn` | 0 |
| `redirects_10s (peak)` | 0 |

## Per-Host End-of-Session State
| Host | Drop | eff_ttl | ttl_fails | ipopt_fails |
|---|---|---|---|---|
| `172.64.155.209` | `-` | `-` | `-` | `-` |
| `188.114.99.0` | `ttl` | `10` | `0` | `0` |

## Top Repeated Destinations
- `188.114.99.0:443` — 116x
- `149.154.167.92:443` — 21x
- `127.0.0.1:1825` — 7x
- `149.154.175.56:443` — 3x

## Updater (Last 5)
_No UPDATER lines recorded._

## DPI_EVASION Timeline (117 events)
```text
20:54:35.218 [XRAY][DPI_EVASION] [Xray] Starting xray-core on 127.0.0.1:1825 [dpiEvasion=Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)] [iface=wlan0 netType=wifi epoch=1]
20:54:36.483 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=loaded-spec epoch=0 iface=wlan0 loaded mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=auto strict=false dns_redirect=true
20:54:39.793 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=hops-measured epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com cfg_ttl=10 measured=13 ceiling=10 cached_ttl=9 eof_fails=0 final_eff_ttl=9 src=cached prev_ttl=9
21:00:50.736 [XRAY][DPI_EVASION] [Xray] Starting xray-core on 127.0.0.1:1825 [dpiEvasion=Decoy SNI (chatgpt.com, swap, TTL 10)] [iface=wlan0 netType=wifi epoch=1]
21:00:51.657 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=loaded-spec epoch=0 iface=wlan0 loaded mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=auto strict=false dns_redirect=false
21:03:43.275 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=49 dst_ip=188.114.99.0 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=6031 rx_bytes=12684 duration_ms=126750 stage=confirmed_close err=clean_close
21:03:44.509 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=46 dst_ip=188.114.99.0 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=17522 rx_bytes=46068 duration_ms=129193 stage=confirmed_close err=clean_close
21:03:46.653 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=52 dst_ip=188.114.99.0 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=5361 rx_bytes=17866 duration_ms=128911 stage=confirmed_close err=clean_close
21:03:51.253 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=61 dst_ip=188.114.99.0 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=11 measured_hops=13 tx_bytes=5142 rx_bytes=17084 duration_ms=126838 stage=confirmed_close err=clean_close
21:03:53.669 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=measured
21:03:53.671 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=89 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto
21:03:53.709 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=35 settle_ms=34 settle_capped=false rtt_ms=138 pre_ms=0 post_ms=35 wmem_ms=0
21:03:53.710 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=89 tcp=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl path=memfd+ttl real_bytes=1595 swap_ms=35 settle_ms=34
21:03:53.867 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=measured
21:03:54.215 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=343 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
21:03:54.218 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=57 dst_ip=188.114.99.0 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=11 measured_hops=13 tx_bytes=8523 rx_bytes=70693 duration_ms=131782 stage=confirmed_close err=clean_close
21:03:56.421 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=62 dst_ip=188.114.99.0 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=11 measured_hops=13 tx_bytes=4722 rx_bytes=11302 duration_ms=130351 stage=confirmed_close err=clean_close
21:03:56.987 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=65 dst_ip=188.114.99.0 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=11 measured_hops=13 tx_bytes=5962 rx_bytes=19459 duration_ms=127586 stage=confirmed_close err=clean_close
21:03:57.758 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=66 dst_ip=188.114.99.0 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=11 measured_hops=13 tx_bytes=4637 rx_bytes=7203 duration_ms=126313 stage=confirmed_close err=clean_close
21:03:58.345 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=67 dst_ip=188.114.99.0 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=11 measured_hops=13 tx_bytes=6284 rx_bytes=14767 duration_ms=126611 stage=confirmed_close err=clean_close
21:03:58.586 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 tcp=188.114.99.0:443 sni=chatgpt.com drop=ttl ttl=10 rx=4670 tx=3650 dur_ms=4908 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=0 reason=short_confirmed_close
21:03:58.592 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=89 dst_ip=188.114.99.0 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=3650 rx_bytes=4670 duration_ms=4908 stage=short_confirmed_close err=short_confirmed_close
21:04:00.109 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=64 dst_ip=188.114.99.0 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=11 measured_hops=13 tx_bytes=7912 rx_bytes=25548 duration_ms=130711 stage=confirmed_close err=clean_close
21:04:00.947 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=59 dst_ip=188.114.99.0 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=11 measured_hops=13 tx_bytes=22385 rx_bytes=13474 duration_ms=137128 stage=confirmed_close err=clean_close
21:04:01.543 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=eof-step epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com from_ttl=10 to_ttl=11 hops=13 reason=short_confirmed_close
21:04:01.546 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=90 dst_ip=188.114.99.0 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=2667 rx_bytes=4664 duration_ms=7668 stage=short_confirmed_close err=short_confirmed_close
21:04:01.687 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:04:03.253 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=58 dst_ip=188.114.99.0 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=11 measured_hops=13 tx_bytes=5534 rx_bytes=31596 duration_ms=139913 stage=confirmed_close err=clean_close
21:04:04.976 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=48 dst_ip=188.114.99.0 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=5700 rx_bytes=87908 duration_ms=149577 stage=confirmed_close err=clean_close
21:04:07.680 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:04:07.682 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 cid=92 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto count=3 suppressed=2 iface=wlan0
21:04:07.720 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 swap_ms=34 settle_ms=33 settle_capped=false rtt_ms=134 pre_ms=0 post_ms=34 wmem_ms=0 count=3 suppressed=2 iface=wlan0
21:04:07.722 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 fired cid=92 tcp=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl path=memfd+ttl real_bytes=1595 swap_ms=34 settle_ms=33 count=3 suppressed=2 iface=wlan0
21:04:07.949 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 first_rx_ms=263 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real count=3 suppressed=2 iface=wlan0
21:04:07.966 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=91 dst_ip=188.114.99.0 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=2746 rx_bytes=4866 duration_ms=6271 stage=short_confirmed_close err=short_confirmed_close
21:04:10.975 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=2 dst_ip=188.114.99.0 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=9 measured_hops=13 tx_bytes=4781 rx_bytes=8964 duration_ms=198945 stage=confirmed_close err=clean_close
21:04:17.951 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 tcp=188.114.99.0:443 sni=chatgpt.com drop=ttl ttl=10 rx=4882 tx=2726 dur_ms=10270 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=0 reason=short_confirmed_close count=3 suppressed=2 iface=wlan0
21:04:17.954 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=92 dst_ip=188.114.99.0 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=2726 rx_bytes=4882 duration_ms=10270 stage=confirmed_timeout err=short_confirmed_close
21:04:18.124 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:04:18.127 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=93 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto
21:04:18.164 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=34 settle_ms=33 settle_capped=false rtt_ms=135 pre_ms=0 post_ms=34 wmem_ms=0
21:04:18.167 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=93 tcp=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl path=memfd+ttl real_bytes=1595 swap_ms=34 settle_ms=33
21:04:18.393 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=263 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
21:04:24.017 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=measured
21:04:24.021 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=measured
21:04:24.364 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=measured
21:04:24.395 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=measured
21:04:26.298 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=97 dst_ip=188.114.99.0 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=4195 rx_bytes=8357 duration_ms=1903 stage=confirmed_close err=clean_close
21:04:26.384 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=75 dst_ip=188.114.99.0 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=11 measured_hops=13 tx_bytes=6283 rx_bytes=14340 duration_ms=127057 stage=confirmed_close err=clean_close
21:04:28.148 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=95 dst_ip=188.114.99.0 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=4744 rx_bytes=6232 duration_ms=4128 stage=confirmed_close err=clean_close
21:04:28.935 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 tcp=188.114.99.0:443 sni=chatgpt.com drop=ttl ttl=10 rx=4682 tx=2500 dur_ms=4904 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=0 reason=short_confirmed_close
21:04:28.938 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=94 dst_ip=188.114.99.0 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=2500 rx_bytes=4682 duration_ms=4904 stage=short_confirmed_close err=short_confirmed_close
21:05:10.160 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=measured
21:05:10.162 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 cid=98 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto count=5 suppressed=4 iface=wlan0
21:05:10.193 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 swap_ms=35 settle_ms=34 settle_capped=false rtt_ms=136 pre_ms=0 post_ms=34 wmem_ms=0 count=5 suppressed=4 iface=wlan0
21:05:10.196 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 fired cid=98 tcp=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl path=memfd+ttl real_bytes=1595 swap_ms=35 settle_ms=34 count=5 suppressed=4 iface=wlan0
21:05:10.437 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 first_rx_ms=278 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real count=5 suppressed=4 iface=wlan0
21:05:15.673 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=measured
21:05:25.957 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 tcp=188.114.99.0:443 sni=chatgpt.com drop=ttl ttl=10 rx=4878 tx=2774 dur_ms=10282 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=0 reason=short_confirmed_close
21:05:25.960 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=99 dst_ip=188.114.99.0 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=2774 rx_bytes=4878 duration_ms=10283 stage=confirmed_timeout err=short_confirmed_close
21:05:27.712 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=98 dst_ip=188.114.99.0 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=11307 rx_bytes=36155 duration_ms=17558 stage=confirmed_close err=clean_close
21:05:30.698 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=measured
21:05:30.702 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 cid=100 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto count=2 suppressed=1 iface=wlan0
21:05:30.771 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 swap_ms=51 settle_ms=50 settle_capped=true rtt_ms=215 pre_ms=0 post_ms=51 wmem_ms=0 count=2 suppressed=1 iface=wlan0
21:05:30.775 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 fired cid=100 tcp=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl path=memfd+ttl real_bytes=1595 swap_ms=51 settle_ms=50 count=2 suppressed=1 iface=wlan0
21:05:30.995 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 first_rx_ms=288 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real count=2 suppressed=1 iface=wlan0
21:05:34.861 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=measured
21:05:43.710 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=measured
21:05:43.713 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 cid=102 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto count=2 suppressed=1 iface=wlan0
21:05:43.754 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 swap_ms=39 settle_ms=38 settle_capped=false rtt_ms=154 pre_ms=0 post_ms=38 wmem_ms=0 count=2 suppressed=1 iface=wlan0
21:05:43.756 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 fired cid=102 tcp=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl path=memfd+ttl real_bytes=1595 swap_ms=39 settle_ms=38 count=2 suppressed=1 iface=wlan0
21:05:43.987 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 first_rx_ms=272 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real count=2 suppressed=1 iface=wlan0
21:05:44.209 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=100 dst_ip=188.114.99.0 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=33546 rx_bytes=173597 duration_ms=13510 stage=confirmed_close err=clean_close
21:05:44.526 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=measured
21:05:44.590 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=measured
21:05:44.684 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=measured
21:05:44.696 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=measured
21:05:45.053 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=measured
21:05:45.844 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=measured
21:05:46.752 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=101 dst_ip=188.114.99.0 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=5003 rx_bytes=10034 duration_ms=11890 stage=confirmed_close err=clean_close
21:05:47.609 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=107 dst_ip=188.114.99.0 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=4628 rx_bytes=6181 duration_ms=2556 stage=confirmed_close err=clean_close
21:05:49.857 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=68 dst_ip=188.114.99.0 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=11 measured_hops=13 tx_bytes=1532954 rx_bytes=227598 duration_ms=234065 stage=confirmed_close err=clean_close
21:05:50.061 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=measured
21:05:50.338 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=measured
21:05:50.339 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=measured
21:05:50.343 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=measured
21:05:50.378 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=measured
21:05:50.527 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=measured
21:05:50.612 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=measured
21:05:50.743 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=measured
21:05:51.659 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=measured
21:05:51.733 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 tcp=188.114.99.0:443 sni=chatgpt.com drop=ttl ttl=10 rx=8269 tx=4219 dur_ms=1218 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=0 reason=short_confirmed_close
21:05:51.735 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=114 dst_ip=188.114.99.0 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=4219 rx_bytes=8269 duration_ms=1219 stage=short_confirmed_close err=short_confirmed_close
21:05:51.818 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=116 dst_ip=188.114.99.0 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=4123 rx_bytes=8585 duration_ms=1071 stage=short_confirmed_close err=short_confirmed_close
21:05:51.829 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=eof-step epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com from_ttl=10 to_ttl=11 hops=13 reason=short_confirmed_close
21:05:51.831 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=115 dst_ip=188.114.99.0 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=4219 rx_bytes=8640 duration_ms=1221 stage=short_confirmed_close err=short_confirmed_close
21:05:52.890 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=104 dst_ip=188.114.99.0 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=22609 rx_bytes=28122 duration_ms=8297 stage=confirmed_close err=clean_close
21:05:53.043 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:05:53.538 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=110 dst_ip=188.114.99.0 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=4289 rx_bytes=11144 duration_ms=3199 stage=confirmed_close err=clean_close
21:05:53.556 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=113 dst_ip=188.114.99.0 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=4155 rx_bytes=10169 duration_ms=3177 stage=confirmed_close err=clean_close
21:05:53.895 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=measured
21:05:53.897 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 cid=119 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto count=17 suppressed=16 iface=wlan0
21:05:53.942 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 swap_ms=42 settle_ms=41 settle_capped=false rtt_ms=166 pre_ms=0 post_ms=42 wmem_ms=0 count=17 suppressed=16 iface=wlan0
21:05:53.944 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 fired cid=119 tcp=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl path=memfd+ttl real_bytes=1595 swap_ms=42 settle_ms=41 count=17 suppressed=16 iface=wlan0
21:05:54.194 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 first_rx_ms=294 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real count=17 suppressed=16 iface=wlan0
21:05:57.134 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=111 dst_ip=188.114.99.0 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=11988 rx_bytes=16129 duration_ms=6792 stage=confirmed_close err=clean_close
21:05:58.518 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=118 dst_ip=188.114.99.0 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=6175 rx_bytes=4665 duration_ms=5472 stage=short_confirmed_close err=short_confirmed_close
21:06:00.568 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=measured
21:06:01.240 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=measured
21:06:01.589 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=105 dst_ip=188.114.99.0 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=17536 rx_bytes=4666 duration_ms=16903 stage=short_confirmed_close err=short_confirmed_close
21:06:01.784 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 tcp=188.114.99.0:443 sni=chatgpt.com drop=ttl ttl=10 rx=4002 tx=2268 dur_ms=7888 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=0 reason=short_confirmed_close count=5 suppressed=4 iface=wlan0
21:06:01.787 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=119 dst_ip=188.114.99.0 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=2268 rx_bytes=4002 duration_ms=7888 stage=short_confirmed_close err=read tcp 10.0.0.2:48220->188.114.99.0:443: i/o timeout
21:06:01.886 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:06:01.932 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=measured
21:06:02.754 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=102 dst_ip=188.114.99.0 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=21079 rx_bytes=241308 duration_ms=19044 stage=confirmed_close err=clean_close
21:06:07.073 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=122 dst_ip=188.114.99.0 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=12794 rx_bytes=4670 duration_ms=5168 stage=short_confirmed_close err=short_confirmed_close
21:06:07.294 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=121 dst_ip=188.114.99.0 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=6184 rx_bytes=8571 duration_ms=6049 stage=confirmed_close err=clean_close
```

## Errors (22)
```text
21:03:43.281 [XRAY][ERROR] [Xray] 2026/12/27 20:03:43.275826 [Info] [3307778689] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > websocket: close 1006 (abnormal closure): unexpected EOF
21:03:44.514 [XRAY][ERROR] [Xray] 2026/12/27 20:03:44.507679 [Info] [3064946246] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > websocket: close 1006 (abnormal closure): unexpected EOF
21:03:46.656 [XRAY][ERROR] [Xray] 2026/12/27 20:03:46.653396 [Info] [2658669842] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > websocket: close 1006 (abnormal closure): unexpected EOF
21:03:51.259 [XRAY][ERROR] [Xray] 2026/12/27 20:03:51.253675 [Info] [893552095] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > websocket: close 1006 (abnormal closure): unexpected EOF
21:03:54.222 [XRAY][ERROR] [Xray] 2026/12/27 20:03:54.217195 [Info] [2095166624] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > websocket: close 1006 (abnormal closure): unexpected EOF
21:03:56.425 [XRAY][ERROR] [Xray] 2026/12/27 20:03:56.409298 [Info] [584615889] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > websocket: close 1006 (abnormal closure): unexpected EOF
21:03:56.992 [XRAY][ERROR] [Xray] 2026/12/27 20:03:56.987949 [Info] [710337082] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > websocket: close 1006 (abnormal closure): unexpected EOF
21:03:57.763 [XRAY][ERROR] [Xray] 2026/12/27 20:03:57.759174 [Info] [144539994] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > websocket: close 1006 (abnormal closure): unexpected EOF
21:03:58.347 [XRAY][ERROR] [Xray] 2026/12/27 20:03:58.345538 [Info] [1822791674] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > websocket: close 1006 (abnormal closure): unexpected EOF
21:04:00.131 [XRAY][ERROR] [Xray] 2026/12/27 20:04:00.107907 [Info] [3488474194] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > websocket: close 1006 (abnormal closure): unexpected EOF
21:04:00.951 [XRAY][ERROR] [Xray] 2026/12/27 20:04:00.948049 [Info] [1598114205] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > websocket: close 1006 (abnormal closure): unexpected EOF
21:04:03.268 [XRAY][ERROR] [Xray] 2026/12/27 20:04:03.230115 [Info] [3875050665] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > websocket: close 1006 (abnormal closure): unexpected EOF
21:04:03.533 [XRAY][ERROR] [Xray] 2026/12/27 20:04:03.530546 [Info] [2943956685] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > websocket: close 1006 (abnormal closure): unexpected EOF
21:04:04.979 [XRAY][ERROR] [Xray] 2026/12/27 20:04:04.977042 [Info] [3022309699] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > websocket: close 1006 (abnormal closure): unexpected EOF
21:04:10.978 [XRAY][ERROR] [Xray] 2026/12/27 20:04:10.974926 [Info] [2238375911] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > websocket: close 1006 (abnormal closure): unexpected EOF
21:04:26.301 [XRAY][ERROR] [Xray] 2026/12/27 20:04:26.299314 [Info] [1876104940] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > write tcp 127.0.0.1:1825->127.0.0.1:43746: write: broken pipe
21:04:26.389 [XRAY][ERROR] [Xray] 2026/12/27 20:04:26.385315 [Info] [4065324464] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > websocket: close 1006 (abnormal closure): unexpected EOF
21:05:11.529 [XRAY][ERROR] [Xray] 2026/12/27 20:05:11.528421 [Info] [2870465701] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > websocket: close 1006 (abnormal closure): unexpected EOF
21:05:51.738 [XRAY][ERROR] [Xray] 2026/12/27 20:05:51.734175 [Info] [1279843498] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > write tcp 127.0.0.1:1825->127.0.0.1:43846: write: broken pipe
21:05:51.822 [XRAY][ERROR] [Xray] 2026/12/27 20:05:51.819158 [Info] [1737850070] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > write tcp 127.0.0.1:1825->127.0.0.1:43858: write: broken pipe
21:05:51.834 [XRAY][ERROR] [Xray] 2026/12/27 20:05:51.830620 [Info] [2466677448] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > write tcp 127.0.0.1:1825->127.0.0.1:43852: write: broken pipe
21:06:02.755 [XRAY][ERROR] [Xray] 2026/12/27 20:06:02.755570 [Info] [1062971848] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > write tcp 127.0.0.1:1825->127.0.0.1:43776: write: broken pipe
```
