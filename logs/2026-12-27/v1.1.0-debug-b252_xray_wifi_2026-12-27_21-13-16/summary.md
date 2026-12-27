# Diagnostic Session Summary

## Active Core & Session
- **Core**: `xray` (v`v26.12.22`)
- **Tunnel Chain**: `TUN (172.19.0.1) -> HEV -> Xray (127.0.0.1:1825) -> vless (httpupgrade+tls)`
- **Outbound Protocol / Transport**: `vless (httpupgrade+tls)`
- **Profile**: `F&F DE 🇩🇪 | @Raydikalx | 6653b2`
- **Build**: `v1.1.0-debug-b252` (`1.1.0-debug-b252`)
- **Device**: Android API `28` / ABI `arm64-v8a`
- **Network**: `wifi` | iface=`wlan0` | MTU=`1500`
- **DPI Evasion Spec**: mode=`Decoy SNI (chatgpt.com, swap, TTL 10)` method=`swap` sni=`chatgpt.com` ttl=`10` drop=`auto` dns_redirect=`false`
- **Session Start (UTC)**: `2026-12-27T21:11:59Z`
- **Session End (UTC)**: `2026-12-27T21:13:16Z`
- **Duration**: `1m 16s`

## Aggregated Counters
| Metric | Count |
|---|---|
| `ssl-fail` | 3 |
| `no-answer` | 0 |
| `eof-step` | 0 |
| `eof-reset` | 0 |
| `settle-cap` | 5 |
| `fallback-drop` | 1 |
| `eof_cooldown` | 0 |
| `reached` | 0 |
| `fallback-plain` | 0 |
| `churn` | 0 |
| `redirects_10s (peak)` | 0 |

## Per-Host End-of-Session State
| Host | Drop | eff_ttl | ttl_fails | ipopt_fails |
|---|---|---|---|---|
| `188.114.99.0` | `frag` | `0` | `0` | `0` |

## Top Repeated Destinations
- `188.114.99.0:443` — 51x
- `149.154.167.92:443` — 9x
- `127.0.0.1:1825` — 7x
- `149.154.165.136:443` — 6x
- `1.1.1.1:443` — 4x

## Updater (Last 5)
_No UPDATER lines recorded._

## DPI_EVASION Timeline (71 events)
```text
22:11:59.664 [XRAY][DPI_EVASION] [Xray] Starting xray-core on 127.0.0.1:1825 [dpiEvasion=Decoy SNI (chatgpt.com, swap, TTL 10)] [iface=wlan0 netType=wifi epoch=1]
22:12:00.078 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=loaded-spec epoch=0 iface=wlan0 loaded mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=auto strict=false dns_redirect=false
22:12:00.182 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
22:12:00.191 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=1 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto
22:12:00.328 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
22:12:00.348 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=68 settle_ms=67 settle_capped=false rtt_ms=135 pre_ms=0 post_ms=68 wmem_ms=0
22:12:00.350 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=1 tcp=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=1605 swap_ms=68 settle_ms=67
22:12:00.506 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
22:12:00.508 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
22:12:00.511 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=2 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto
22:12:00.591 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=313 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
22:12:00.604 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=91 settle_ms=88 settle_capped=false rtt_ms=176 pre_ms=0 post_ms=91 wmem_ms=0
22:12:00.607 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=2 tcp=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=1605 swap_ms=91 settle_ms=88
22:12:00.720 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
22:12:00.725 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
22:12:00.727 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=3 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto
22:12:00.793 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=68 settle_ms=67 settle_capped=false rtt_ms=135 pre_ms=0 post_ms=68 wmem_ms=0
22:12:00.796 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=3 tcp=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=1605 swap_ms=68 settle_ms=67
22:12:00.839 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=329 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
22:12:01.022 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=297 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
22:12:03.288 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=hops-measured epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com cfg_ttl=10 measured=13 ceiling=10 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached prev_ttl=10
22:12:03.293 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=hops-measured epoch=0 iface=wlan0 hops host=188.114.99.0 measured=13 eff_ttl=10 mark=0
22:12:04.122 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
22:12:04.125 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
22:12:04.128 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=4 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto
22:12:04.196 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=69 settle_ms=67 settle_capped=false rtt_ms=135 pre_ms=0 post_ms=69 wmem_ms=0
22:12:04.198 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=4 tcp=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=1605 swap_ms=69 settle_ms=67
22:12:04.435 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=308 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
22:12:12.830 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
22:12:12.832 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
22:12:12.835 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=5 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto
22:12:12.913 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=74 settle_ms=73 settle_capped=false rtt_ms=147 pre_ms=0 post_ms=74 wmem_ms=0
22:12:12.916 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=5 tcp=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=1605 swap_ms=74 settle_ms=73
22:12:13.096 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=1 dst_ip=188.114.99.0 real_sni=bugfreenet.outlineishere.cv drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=4524 rx_bytes=7814 duration_ms=12914 stage=confirmed_close err=clean_close
22:12:13.145 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=307 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
22:12:14.438 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 tcp=188.114.99.0:443 sni=chatgpt.com drop=ipopt ttl=10 rx=6023 tx=2969 dur_ms=10315 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=0 reason=short_confirmed_close
22:12:14.442 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=4 dst_ip=188.114.99.0 real_sni=bugfreenet.outlineishere.cv drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=2969 rx_bytes=6023 duration_ms=10316 stage=confirmed_timeout err=short_confirmed_close
22:12:15.548 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=5 dst_ip=188.114.99.0 real_sni=bugfreenet.outlineishere.cv drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=3059 rx_bytes=9714 duration_ms=2717 stage=confirmed_close err=clean_close
22:12:19.790 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
22:12:20.879 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 tcp=188.114.99.0:443 sni=chatgpt.com drop=ipopt ttl=10 rx=9701 tx=3078 dur_ms=1087 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=0 reason=short_confirmed_close
22:12:20.888 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-drop epoch=0 iface=wlan0 tcp=188.114.99.0:443 sni=chatgpt.com from=ipopt to=frag reason=short_confirmed_close
22:12:20.893 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=6 dst_ip=188.114.99.0 real_sni=bugfreenet.outlineishere.cv drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=3078 rx_bytes=9701 duration_ms=1088 stage=short_confirmed_close err=short_confirmed_close
22:12:23.813 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off) count=2 suppressed=1 iface=wlan0
22:12:23.818 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=frag cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
22:12:23.820 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 cid=7 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=frag cfg_drop=auto count=2 suppressed=1 iface=wlan0
22:12:23.828 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-frag epoch=0 iface=wlan0 cid=7 variant=tls_rec host=188.114.99.0 sni=chatgpt.com sni_found=true sni_start=117 sni_end=144 cuts=[123 130 137] segs=4 delay_ms=6 tx=1605 bytes=1605
22:12:23.960 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 first_rx_ms=131 srv_sid_len=32 decoy_sid_len=0 real_sid_len=32 match=real count=2 suppressed=1 iface=wlan0
22:12:25.875 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=frag cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
22:12:25.881 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=frag cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
22:12:25.888 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-frag epoch=0 iface=wlan0 cid=8 variant=tls_rec host=188.114.99.0 sni=chatgpt.com sni_found=true sni_start=117 sni_end=144 cuts=[123 130 137] segs=4 delay_ms=6 tx=1605 bytes=1605
22:12:25.894 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-frag epoch=0 iface=wlan0 cid=9 variant=tls_rec host=188.114.99.0 sni=chatgpt.com sni_found=true sni_start=117 sni_end=144 cuts=[123 130 137] segs=4 delay_ms=6 tx=1605 bytes=1605
22:12:31.398 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=frag cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
22:12:31.410 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-frag epoch=0 iface=wlan0 cid=10 variant=tls_rec host=188.114.99.0 sni=chatgpt.com sni_found=true sni_start=117 sni_end=144 cuts=[123 130 137] segs=4 delay_ms=6 tx=1605 bytes=1605
22:12:32.515 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=frag cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
22:12:32.528 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-frag epoch=0 iface=wlan0 cid=11 variant=tls_rec host=188.114.99.0 sni=chatgpt.com sni_found=true sni_start=117 sni_end=144 cuts=[123 130 137] segs=4 delay_ms=6 tx=1605 bytes=1605
22:12:32.578 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=frag cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
22:12:32.591 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-frag epoch=0 iface=wlan0 cid=12 variant=tls_rec host=188.114.99.0 sni=chatgpt.com sni_found=true sni_start=117 sni_end=144 cuts=[123 130 137] segs=4 delay_ms=6 tx=1605 bytes=1605
22:12:40.073 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=7 dst_ip=188.114.99.0 real_sni=chatgpt.com drop_mode=frag cfg_ttl=10 eff_ttl=0 measured_hops=13 tx_bytes=5532 rx_bytes=28411 duration_ms=16257 stage=confirmed_close err=clean_close
22:12:40.081 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=8 dst_ip=188.114.99.0 real_sni=chatgpt.com drop_mode=frag cfg_ttl=10 eff_ttl=0 measured_hops=13 tx_bytes=4213 rx_bytes=64136 duration_ms=14196 stage=confirmed_close err=clean_close
22:12:40.089 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=9 dst_ip=188.114.99.0 real_sni=chatgpt.com drop_mode=frag cfg_ttl=10 eff_ttl=0 measured_hops=13 tx_bytes=3185 rx_bytes=38893 duration_ms=14189 stage=confirmed_close err=clean_close
22:12:50.697 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=11 dst_ip=188.114.99.0 real_sni=chatgpt.com drop_mode=frag cfg_ttl=10 eff_ttl=0 measured_hops=13 tx_bytes=5264 rx_bytes=9139 duration_ms=18181 stage=confirmed_close err=clean_close
22:12:52.972 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off) count=6 suppressed=5 iface=wlan0
22:12:52.975 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=frag cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
22:12:52.978 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 cid=13 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=frag cfg_drop=auto count=6 suppressed=5 iface=wlan0
22:12:52.988 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-frag epoch=0 iface=wlan0 cid=13 variant=tls_rec host=188.114.99.0 sni=chatgpt.com sni_found=true sni_start=117 sni_end=144 cuts=[123 130 137] segs=4 delay_ms=6 tx=1605 bytes=1605
22:12:53.106 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 first_rx_ms=115 srv_sid_len=32 decoy_sid_len=0 real_sid_len=32 match=real count=6 suppressed=5 iface=wlan0
22:12:59.120 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=frag cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
22:12:59.133 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-frag epoch=0 iface=wlan0 cid=14 variant=tls_rec host=188.114.99.0 sni=chatgpt.com sni_found=true sni_start=117 sni_end=144 cuts=[123 130 137] segs=4 delay_ms=6 tx=1605 bytes=1605
22:13:02.904 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=12 dst_ip=188.114.99.0 real_sni=chatgpt.com drop_mode=frag cfg_ttl=10 eff_ttl=0 measured_hops=13 tx_bytes=5890 rx_bytes=12275 duration_ms=30326 stage=confirmed_close err=clean_close
22:13:03.105 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 tcp=188.114.99.0:443 sni=chatgpt.com drop=frag ttl=0 rx=5781 tx=4186 dur_ms=10132 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=17 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=0 reason=short_confirmed_close
22:13:03.111 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=13 dst_ip=188.114.99.0 real_sni=chatgpt.com drop_mode=frag cfg_ttl=10 eff_ttl=0 measured_hops=13 tx_bytes=4186 rx_bytes=5781 duration_ms=10133 stage=confirmed_timeout err=short_confirmed_close
```

## Errors (5)
```text
22:11:59.736 [XRAY][ERROR] [Xray] 2026/12/27 21:11:59.735900 [Warning] common/errors: The feature HTTPUpgrade transport (with ALPN http/1.1, etc.) is deprecated, not recommended for using and might be removed. Please migrate to XHTTP H2 & H3 as soon as possible.
22:11:59.780 [XRAY][ERROR] [Xray] 2026/12/27 21:11:59.779481 from tcp:127.0.0.1:48808 rejected  proxy/socks: failed to read request > EOF
22:11:59.780 [XRAY][ERROR] [Xray] 2026/12/27 21:11:59.779488 [Info] [2943105612] app/proxyman/inbound: connection ends > proxy/socks: failed to read request > proxy/socks: failed to read request > EOF
22:12:12.095 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=1/3 duration_ms=12031 localProxy=127.0.0.1:1825 err=java.net.SocketTimeoutException: SSL handshake timed out cause=none
22:12:20.898 [XRAY][ERROR] [Xray] 2026/12/27 21:12:20.881978 [Info] [2927419448] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer request payload > read tcp 127.0.0.1:1825->127.0.0.1:48860: read: connection reset by peer
```
