# Diagnostic Session Summary

## Active Core & Session
- **Core**: `xray` (v`v26.12.22`)
- **Tunnel Chain**: `TUN (172.19.0.1) -> HEV -> Xray (127.0.0.1:1825) -> vless (ws+tls)`
- **Outbound Protocol / Transport**: `vless (ws+tls)`
- **Profile**: `F&F SG 🇸🇬 | @Raydikalx | BE1932 | 621916`
- **Build**: `v1.1.0-debug-b245` (`1.1.0-debug-b245`)
- **Device**: Android API `28` / ABI `arm64-v8a`
- **Network**: `wifi` | iface=`wlan0` | MTU=`1500`
- **DPI Evasion Spec**: mode=`Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)` method=`swap` sni=`chatgpt.com` ttl=`10` drop=`auto` dns_redirect=`true`
- **Session Start (UTC)**: `2026-12-27T19:25:40Z`
- **Session End (UTC)**: `2026-12-27T19:27:44Z`
- **Duration**: `2m 3s`

## Aggregated Counters
| Metric | Count |
|---|---|
| `ssl-fail` | 6 |
| `no-answer` | 0 |
| `eof-step` | 2 |
| `eof-reset` | 0 |
| `settle-cap` | 5 |
| `fallback-drop` | 3 |
| `eof_cooldown` | 0 |
| `reached` | 0 |
| `fallback-plain` | 8 |
| `churn` | 0 |
| `redirects_10s (peak)` | 8 |

## Per-Host End-of-Session State
| Host | Drop | eff_ttl | ttl_fails | ipopt_fails |
|---|---|---|---|---|
| `104.18.32.47` | `plain` | `0` | `0` | `0` |

## Top Repeated Destinations
- `188.114.99.0:443` — 84x
- `10.0.0.1:80` — 70x
- `149.154.167.92:443` — 21x
- `104.18.32.47:443` — 20x
- `127.0.0.1:1825` — 13x

## Updater (Last 5)
_No UPDATER lines recorded._

## DPI_EVASION Timeline (95 events)
```text
20:25:40.515 [XRAY][DPI_EVASION] [Xray] Starting xray-core on 127.0.0.1:1825 [dpiEvasion=Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)] [iface=wlan0 netType=wifi epoch=1]
20:25:41.360 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=loaded-spec epoch=0 iface=wlan0 loaded mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=auto strict=false dns_redirect=true
20:25:41.492 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
20:25:41.542 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
20:25:41.603 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=13 ceiling=11 cached_ttl=9 eof_fails=0 final_eff_ttl=9 src=cached
20:25:41.605 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=1 ip=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=9 drop=ttl cfg_drop=auto
20:25:41.617 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=13 ceiling=11 cached_ttl=9 eof_fails=0 final_eff_ttl=9 src=cached
20:25:41.621 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=2 ip=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=9 drop=ttl cfg_drop=auto
20:25:41.654 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=34 settle_ms=33 settle_capped=false rtt_ms=134 pre_ms=0 post_ms=34 wmem_ms=0
20:25:41.656 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=2 tcp=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=9 drop=ttl path=memfd+ttl real_bytes=1595 swap_ms=34 settle_ms=33
20:25:41.659 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=40 settle_ms=39 settle_capped=false rtt_ms=156 pre_ms=0 post_ms=40 wmem_ms=0
20:25:41.667 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=1 tcp=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=9 drop=ttl path=memfd+ttl real_bytes=1595 swap_ms=40 settle_ms=39
20:25:41.766 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
20:25:41.852 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=13 ceiling=11 cached_ttl=9 eof_fails=0 final_eff_ttl=9 src=cached
20:25:41.854 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=3 ip=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=9 drop=ttl cfg_drop=auto
20:25:41.885 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=264 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
20:25:41.890 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=34 settle_ms=33 settle_capped=false rtt_ms=135 pre_ms=0 post_ms=34 wmem_ms=0
20:25:41.892 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=3 tcp=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=9 drop=ttl path=memfd+ttl real_bytes=1595 swap_ms=34 settle_ms=33
20:25:41.916 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=298 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
20:25:41.979 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
20:25:42.067 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=13 ceiling=11 cached_ttl=9 eof_fails=0 final_eff_ttl=9 src=cached
20:25:42.069 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=4 ip=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=9 drop=ttl cfg_drop=auto
20:25:42.104 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=33 settle_ms=33 settle_capped=false rtt_ms=134 pre_ms=0 post_ms=33 wmem_ms=0
20:25:42.107 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=4 tcp=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=9 drop=ttl path=memfd+ttl real_bytes=1595 swap_ms=33 settle_ms=33
20:25:42.129 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=273 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
20:25:42.326 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
20:25:42.334 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=264 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
20:25:42.415 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=13 ceiling=11 cached_ttl=9 eof_fails=0 final_eff_ttl=9 src=cached
20:25:42.419 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=5 ip=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=9 drop=ttl cfg_drop=auto
20:25:42.452 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=34 settle_ms=33 settle_capped=false rtt_ms=135 pre_ms=0 post_ms=33 wmem_ms=0
20:25:42.455 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=5 tcp=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=9 drop=ttl path=memfd+ttl real_bytes=1595 swap_ms=34 settle_ms=33
20:25:42.679 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=261 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
20:25:43.329 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 tcp=104.18.32.47:443 sni=chatgpt.com drop=ttl ttl=9 rx=8602 tx=2824 dur_ms=1725 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=5 reason=short_confirmed_close
20:25:43.334 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=1 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=9 measured_hops=13 tx_bytes=2824 rx_bytes=8602 duration_ms=1725 stage=short_confirmed_close err=short_confirmed_close
20:25:44.628 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=hops-measured epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com cfg_ttl=10 measured=13 ceiling=10 cached_ttl=9 eof_fails=0 final_eff_ttl=9 src=cached prev_ttl=9
20:25:44.634 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=hops-measured epoch=0 iface=wlan0 hops host=104.18.32.47 measured=13 eff_ttl=9 mark=0
20:25:45.419 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 tcp=104.18.32.47:443 sni=chatgpt.com drop=ttl ttl=9 rx=10545 tx=4163 dur_ms=3003 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=6 reason=short_confirmed_close
20:25:45.422 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=eof-step epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com from_ttl=9 to_ttl=10 hops=13 reason=short_confirmed_close
20:25:45.425 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=5 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=9 measured_hops=13 tx_bytes=4163 rx_bytes=10545 duration_ms=3004 stage=short_confirmed_close err=short_confirmed_close
20:25:45.444 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=13 ceiling=11 cached_ttl=9 eof_fails=0 final_eff_ttl=9 src=cached
20:25:46.886 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 tcp=104.18.32.47:443 sni=chatgpt.com drop=ttl ttl=9 rx=11741 tx=4639 dur_ms=5268 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=6 reason=short_confirmed_close
20:25:46.895 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=2 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=9 measured_hops=13 tx_bytes=4639 rx_bytes=11741 duration_ms=5268 stage=confirmed_timeout err=short_confirmed_close
20:25:47.130 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 tcp=104.18.32.47:443 sni=chatgpt.com drop=ttl ttl=9 rx=10146 tx=2969 dur_ms=5277 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=6 reason=short_confirmed_close
20:25:47.136 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=eof-step epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com from_ttl=9 to_ttl=10 hops=13 reason=short_confirmed_close
20:25:47.138 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=3 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=9 measured_hops=13 tx_bytes=2969 rx_bytes=10146 duration_ms=5277 stage=confirmed_timeout err=short_confirmed_close
20:25:47.252 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=13 ceiling=11 cached_ttl=9 eof_fails=0 final_eff_ttl=9 src=cached
20:25:48.163 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=13 ceiling=11 cached_ttl=9 eof_fails=0 final_eff_ttl=9 src=cached
20:25:48.969 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 tcp=104.18.32.47:443 sni=chatgpt.com drop=ttl ttl=9 rx=8623 tx=2824 dur_ms=1715 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=8 reason=short_confirmed_close
20:25:48.974 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=7 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=9 measured_hops=13 tx_bytes=2824 rx_bytes=8623 duration_ms=1715 stage=short_confirmed_close err=short_confirmed_close
20:25:50.729 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-drop epoch=0 iface=wlan0 tcp=104.18.32.47:443 sni=chatgpt.com from=ttl to=frag reason=short_confirmed_close
20:25:50.731 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=6 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=9 measured_hops=13 tx_bytes=2598 rx_bytes=4874 duration_ms=5284 stage=confirmed_timeout err=short_confirmed_close
20:25:53.515 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=8 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=9 measured_hops=13 tx_bytes=26464 rx_bytes=18540 duration_ms=5351 stage=confirmed_timeout err=short_confirmed_close
20:25:53.573 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=4 suppressed=3 iface=wlan0
20:25:53.661 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=frag cfg_ttl=10 measured=13 ceiling=11 cached_ttl=9 eof_fails=0 final_eff_ttl=9 src=cached
20:25:53.663 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 cid=9 ip=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=9 drop=frag cfg_drop=auto count=4 suppressed=3 iface=wlan0
20:25:53.672 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-frag epoch=0 iface=wlan0 cid=9 variant=tls_rec host=104.18.32.47 sni=chatgpt.com sni_found=true sni_start=117 sni_end=134 cuts=[121 125 129] segs=4 delay_ms=6 tx=1595 bytes=1595
20:25:53.785 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 first_rx_ms=113 srv_sid_len=32 decoy_sid_len=0 real_sid_len=32 match=real count=4 suppressed=3 iface=wlan0
20:25:55.003 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=frag cfg_ttl=10 measured=13 ceiling=11 cached_ttl=9 eof_fails=0 final_eff_ttl=9 src=cached
20:25:55.016 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-frag epoch=0 iface=wlan0 cid=10 variant=tls_rec host=104.18.32.47 sni=chatgpt.com sni_found=true sni_start=117 sni_end=134 cuts=[121 125 129] segs=4 delay_ms=6 tx=1595 bytes=1595
20:25:55.157 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=frag cfg_ttl=10 measured=13 ceiling=11 cached_ttl=9 eof_fails=0 final_eff_ttl=9 src=cached
20:25:55.171 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-frag epoch=0 iface=wlan0 cid=11 variant=tls_rec host=104.18.32.47 sni=chatgpt.com sni_found=true sni_start=117 sni_end=134 cuts=[121 125 129] segs=4 delay_ms=6 tx=1595 bytes=1595
20:25:58.149 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=frag cfg_ttl=10 measured=13 ceiling=11 cached_ttl=9 eof_fails=0 final_eff_ttl=9 src=cached
20:25:58.160 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-frag epoch=0 iface=wlan0 cid=12 variant=tls_rec host=104.18.32.47 sni=chatgpt.com sni_found=true sni_start=117 sni_end=134 cuts=[121 125 129] segs=4 delay_ms=6 tx=1595 bytes=1595
20:25:58.786 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-drop epoch=0 iface=wlan0 tcp=104.18.32.47:443 sni=chatgpt.com from=frag to=frag_tcp reason=short_confirmed_close
20:25:58.790 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=9 dst_ip=104.18.32.47 real_sni=chatgpt.com drop_mode=frag cfg_ttl=10 eff_ttl=0 measured_hops=13 tx_bytes=2268 rx_bytes=4002 duration_ms=5124 stage=confirmed_timeout err=short_confirmed_close
20:26:00.130 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 tcp=104.18.32.47:443 sni=chatgpt.com drop=frag ttl=0 rx=8039 tx=4835 dur_ms=5127 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=4 reason=short_confirmed_close count=4 suppressed=3 iface=wlan0
20:26:00.134 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=10 dst_ip=104.18.32.47 real_sni=chatgpt.com drop_mode=frag cfg_ttl=10 eff_ttl=0 measured_hops=13 tx_bytes=4835 rx_bytes=8039 duration_ms=5127 stage=confirmed_timeout err=short_confirmed_close
20:26:00.296 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-drop epoch=0 iface=wlan0 tcp=104.18.32.47:443 sni=chatgpt.com from=frag to=frag_tcp reason=short_confirmed_close
20:26:00.302 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=11 dst_ip=104.18.32.47 real_sni=chatgpt.com drop_mode=frag cfg_ttl=10 eff_ttl=0 measured_hops=13 tx_bytes=5247 rx_bytes=11241 duration_ms=5137 stage=confirmed_timeout err=short_confirmed_close
20:26:01.673 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=frag_tcp cfg_ttl=10 measured=13 ceiling=11 cached_ttl=9 eof_fails=0 final_eff_ttl=9 src=cached
20:26:01.765 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-frag epoch=0 iface=wlan0 cid=13 variant=tcp_seg host=104.18.32.47 sni=chatgpt.com sni_found=true sni_start=117 sni_end=134 cuts=[121 125 129] segs=4 delay_ms=75 tx=1595 bytes=1595
20:26:03.276 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=12 dst_ip=104.18.32.47 real_sni=chatgpt.com drop_mode=frag cfg_ttl=10 eff_ttl=0 measured_hops=13 tx_bytes=5569 rx_bytes=6217 duration_ms=5126 stage=confirmed_timeout err=short_confirmed_close
20:26:06.902 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 iface=wlan0 net_type=wifi host=104.18.32.47 sni=chatgpt.com ttl_s=90 reason=short_confirmed_close
20:26:06.908 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=13 dst_ip=104.18.32.47 real_sni=chatgpt.com drop_mode=frag_tcp cfg_ttl=10 eff_ttl=0 measured_hops=13 tx_bytes=4257 rx_bytes=10184 duration_ms=5228 stage=confirmed_timeout err=short_confirmed_close
20:26:10.647 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=5 suppressed=4 iface=wlan0
20:26:10.737 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 iface=wlan0 comp=fallback-plain host=104.18.32.47 sni=chatgpt.com iface=wlan0 net_type=wifi reason=short_confirmed_close ttl_s=90
20:26:10.740 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=0 dst_ip=104.18.32.47 real_sni=- drop_mode=plain cfg_ttl=10 eff_ttl=0 measured_hops=0 tx_bytes=0 rx_bytes=0 duration_ms=0 stage=wrap_bypass err=plain_fallback:short_confirmed_close
20:26:25.481 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=2 suppressed=1 iface=wlan0
20:26:26.064 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 iface=wlan0 comp=fallback-plain host=104.18.32.47 sni=chatgpt.com iface=wlan0 net_type=wifi reason=short_confirmed_close ttl_s=90
20:26:26.068 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=0 dst_ip=104.18.32.47 real_sni=- drop_mode=plain cfg_ttl=10 eff_ttl=0 measured_hops=0 tx_bytes=0 rx_bytes=0 duration_ms=0 stage=wrap_bypass err=plain_fallback:short_confirmed_close
20:26:35.979 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=2 suppressed=1 iface=wlan0
20:26:36.302 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 iface=wlan0 comp=fallback-plain host=104.18.32.47 sni=chatgpt.com iface=wlan0 net_type=wifi reason=short_confirmed_close ttl_s=90
20:26:36.306 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=0 dst_ip=104.18.32.47 real_sni=- drop_mode=plain cfg_ttl=10 eff_ttl=0 measured_hops=0 tx_bytes=0 rx_bytes=0 duration_ms=0 stage=wrap_bypass err=plain_fallback:short_confirmed_close
20:26:47.696 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
20:26:47.794 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 iface=wlan0 comp=fallback-plain host=104.18.32.47 sni=chatgpt.com iface=wlan0 net_type=wifi reason=short_confirmed_close ttl_s=90
20:26:47.797 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=0 dst_ip=104.18.32.47 real_sni=- drop_mode=plain cfg_ttl=10 eff_ttl=0 measured_hops=0 tx_bytes=0 rx_bytes=0 duration_ms=0 stage=wrap_bypass err=plain_fallback:short_confirmed_close
20:26:59.986 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
20:27:00.074 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 iface=wlan0 comp=fallback-plain host=104.18.32.47 sni=chatgpt.com iface=wlan0 net_type=wifi reason=short_confirmed_close ttl_s=90
20:27:00.077 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=0 dst_ip=104.18.32.47 real_sni=- drop_mode=plain cfg_ttl=10 eff_ttl=0 measured_hops=0 tx_bytes=0 rx_bytes=0 duration_ms=0 stage=wrap_bypass err=plain_fallback:short_confirmed_close
20:27:15.513 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=3 suppressed=2 iface=wlan0
20:27:15.613 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 iface=wlan0 comp=fallback-plain host=104.18.32.47 sni=chatgpt.com iface=wlan0 net_type=wifi reason=short_confirmed_close ttl_s=90
20:27:15.617 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=0 dst_ip=104.18.32.47 real_sni=- drop_mode=plain cfg_ttl=10 eff_ttl=0 measured_hops=0 tx_bytes=0 rx_bytes=0 duration_ms=0 stage=wrap_bypass err=plain_fallback:short_confirmed_close
20:27:28.894 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=2 suppressed=1 iface=wlan0
20:27:29.054 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 iface=wlan0 comp=fallback-plain host=104.18.32.47 sni=chatgpt.com iface=wlan0 net_type=wifi reason=short_confirmed_close ttl_s=90
20:27:29.058 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=0 dst_ip=104.18.32.47 real_sni=- drop_mode=plain cfg_ttl=10 eff_ttl=0 measured_hops=0 tx_bytes=0 rx_bytes=0 duration_ms=0 stage=wrap_bypass err=plain_fallback:short_confirmed_close
```

## Errors (14)
```text
20:25:40.902 [XRAY][ERROR] [Xray] 2026/12/27 19:25:40.899541 [Warning] common/errors: The feature WebSocket transport (with ALPN http/1.1, etc.) is deprecated, not recommended for using and might be removed. Please migrate to XHTTP H2 & H3 as soon as possible.
20:25:40.906 [XRAY][ERROR] [Xray] 2026/12/27 19:25:40.899857 [Warning] common/errors: This feature "host" in "headers" is deprecated, will be removed soon and being migrated to independent "host". Please update your config(s) according to release note and documentation before removal.
20:25:40.995 [XRAY][ERROR] [Xray] 2026/12/27 19:25:40.994847 from tcp:127.0.0.1:41344 rejected  proxy/socks: failed to read request > EOF
20:25:40.998 [XRAY][ERROR] [Xray] 2026/12/27 19:25:40.994869 [Info] [2631304416] app/proxyman/inbound: connection ends > proxy/socks: failed to read request > proxy/socks: failed to read request > EOF
20:25:43.341 [XRAY][ERROR] [Xray] 2026/12/27 19:25:43.329601 [Info] [4097316676] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer request payload > websocket: close sent
20:25:48.978 [XRAY][ERROR] [Xray] 2026/12/27 19:25:48.969397 [Info] [2133583964] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer request payload > websocket: close sent
20:26:35.486 [XRAY][ERROR] [Xray] 2026/12/27 19:26:35.480232 [Info] [2346995685] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/freedom: connection ends > readfrom tcp 127.0.0.1:1825->127.0.0.1:41490: splice: broken pipe
20:26:36.408 [XRAY][ERROR] [Xray] 2026/12/27 19:26:36.387465 [Info] [967984883] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/freedom: connection ends > readfrom tcp 127.0.0.1:1825->127.0.0.1:41532: splice: broken pipe
20:26:36.457 [XRAY][ERROR] [Xray] 2026/12/27 19:26:36.416896 [Info] [1310895178] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/freedom: connection ends > readfrom tcp 127.0.0.1:1825->127.0.0.1:41542: splice: broken pipe
20:26:36.474 [XRAY][ERROR] [Xray] 2026/12/27 19:26:36.436268 [Info] [3119128941] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/freedom: connection ends > readfrom tcp 127.0.0.1:1825->127.0.0.1:41550: splice: broken pipe
20:26:37.409 [XRAY][ERROR] [Xray] 2026/12/27 19:26:37.407641 [Info] [2110477599] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/freedom: connection ends > readfrom tcp 127.0.0.1:1825->127.0.0.1:41556: splice: broken pipe
20:26:37.495 [XRAY][ERROR] [Xray] 2026/12/27 19:26:37.441033 [Info] [1502599740] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/freedom: connection ends > readfrom tcp 127.0.0.1:1825->127.0.0.1:41562: splice: broken pipe
20:26:37.497 [XRAY][ERROR] [Xray] 2026/12/27 19:26:37.446871 [Info] [1326417600] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/freedom: connection ends > readfrom tcp 127.0.0.1:1825->127.0.0.1:41568: splice: broken pipe
20:26:37.499 [XRAY][ERROR] [Xray] 2026/12/27 19:26:37.449143 [Info] [4002668709] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/freedom: connection ends > readfrom tcp 127.0.0.1:1825->127.0.0.1:41570: splice: broken pipe
```
