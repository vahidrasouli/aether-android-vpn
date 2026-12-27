# Diagnostic Session Summary

## Active Core & Session
- **Core**: `xray` (v`v26.12.22`)
- **Tunnel Chain**: `TUN (172.19.0.1) -> HEV -> Xray (127.0.0.1:1825) -> vless (httpupgrade+tls)`
- **Outbound Protocol / Transport**: `vless (httpupgrade+tls)`
- **Profile**: `F&F DE 🇩🇪 | @Raydikalx | 6653b2`
- **Build**: `v1.1.0-debug-b252` (`1.1.0-debug-b252`)
- **Device**: Android API `28` / ABI `arm64-v8a`
- **Network**: `wifi` | iface=`wlan0` | MTU=`1500`
- **DPI Evasion Spec**: mode=`Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)` method=`swap` sni=`chatgpt.com` ttl=`10` drop=`auto` dns_redirect=`true`
- **Session Start (UTC)**: `2026-12-27T20:58:34Z`
- **Session End (UTC)**: `2026-12-27T21:00:20Z`
- **Duration**: `1m 46s`

## Aggregated Counters
| Metric | Count |
|---|---|
| `ssl-fail` | 5 |
| `no-answer` | 0 |
| `eof-step` | 0 |
| `eof-reset` | 0 |
| `settle-cap` | 8 |
| `fallback-drop` | 2 |
| `eof_cooldown` | 0 |
| `reached` | 0 |
| `fallback-plain` | 0 |
| `churn` | 0 |
| `redirects_10s (peak)` | 5 |

## Per-Host End-of-Session State
| Host | Drop | eff_ttl | ttl_fails | ipopt_fails |
|---|---|---|---|---|
| `104.18.32.47` | `frag` | `10` | `0` | `0` |

## Top Repeated Destinations
- `188.114.99.0:443` — 89x
- `104.18.32.47:443` — 23x
- `149.154.167.92:5222` — 9x
- `149.154.167.92:443` — 9x
- `194.221.250.50:443` — 8x

## Updater (Last 5)
_No UPDATER lines recorded._

## DPI_EVASION Timeline (118 events)
```text
21:59:00.413 [XRAY][DPI_EVASION] [Xray] Starting xray-core on 127.0.0.1:1825 [dpiEvasion=Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)] [iface=wlan0 netType=wifi epoch=1]
21:59:00.886 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=loaded-spec epoch=0 iface=wlan0 loaded mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=auto strict=false dns_redirect=true
21:59:00.988 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
21:59:01.090 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:59:01.118 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=1 ip=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto
21:59:01.151 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
21:59:01.210 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:59:01.213 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=2 ip=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto
21:59:01.255 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=71 settle_ms=69 settle_capped=false rtt_ms=139 pre_ms=1 post_ms=70 wmem_ms=1
21:59:01.258 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=1 tcp=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=1605 swap_ms=71 settle_ms=69
21:59:01.282 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=68 settle_ms=67 settle_capped=false rtt_ms=135 pre_ms=0 post_ms=68 wmem_ms=0
21:59:01.284 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=2 tcp=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=1605 swap_ms=68 settle_ms=67
21:59:01.468 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
21:59:01.491 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=304 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
21:59:01.540 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=326 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
21:59:01.546 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:59:01.554 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=3 ip=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto
21:59:01.627 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=73 settle_ms=71 settle_capped=false rtt_ms=143 pre_ms=1 post_ms=72 wmem_ms=0
21:59:01.631 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=3 tcp=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=1605 swap_ms=73 settle_ms=71
21:59:01.859 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=306 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
21:59:04.193 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=hops-measured epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com cfg_ttl=10 measured=13 ceiling=10 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached prev_ttl=10
21:59:04.205 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=hops-measured epoch=0 iface=wlan0 hops host=104.18.32.47 measured=13 eff_ttl=10 mark=0
21:59:04.806 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
21:59:04.894 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:59:04.900 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=4 ip=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto
21:59:04.975 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=76 settle_ms=75 settle_capped=false rtt_ms=151 pre_ms=0 post_ms=76 wmem_ms=0
21:59:04.986 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=4 tcp=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=1605 swap_ms=76 settle_ms=75
21:59:05.212 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=313 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
21:59:14.830 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
21:59:14.946 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:59:14.954 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=5 ip=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto
21:59:15.047 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=86 settle_ms=85 settle_capped=false rtt_ms=170 pre_ms=0 post_ms=86 wmem_ms=0
21:59:15.053 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=5 tcp=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=1605 swap_ms=86 settle_ms=85
21:59:15.214 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=1 dst_ip=104.18.32.47 real_sni=bugfreenet.outlineishere.cv drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=4418 rx_bytes=12746 duration_ms=14116 stage=confirmed_close err=clean_close
21:59:15.217 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 tcp=104.18.32.47:443 sni=chatgpt.com drop=ipopt ttl=10 rx=6016 tx=3065 dur_ms=10318 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=3 reason=short_confirmed_close
21:59:15.226 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=4 dst_ip=104.18.32.47 real_sni=bugfreenet.outlineishere.cv drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=3065 rx_bytes=6016 duration_ms=10318 stage=confirmed_timeout err=short_confirmed_close
21:59:15.230 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:59:15.240 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:59:15.300 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=339 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
21:59:16.464 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:59:17.101 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=5 dst_ip=104.18.32.47 real_sni=bugfreenet.outlineishere.cv drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=3059 rx_bytes=9724 duration_ms=2156 stage=confirmed_close err=clean_close
21:59:23.970 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:59:25.090 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=5 suppressed=4 iface=wlan0
21:59:25.180 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:59:25.183 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 cid=10 ip=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto count=5 suppressed=4 iface=wlan0
21:59:25.268 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 swap_ms=70 settle_ms=69 settle_capped=false rtt_ms=138 pre_ms=0 post_ms=70 wmem_ms=0 count=5 suppressed=4 iface=wlan0
21:59:25.270 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 fired cid=10 tcp=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=1605 swap_ms=70 settle_ms=69 count=5 suppressed=4 iface=wlan0
21:59:25.317 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:59:25.330 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:59:25.493 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 first_rx_ms=307 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=neither count=5 suppressed=4 iface=wlan0
21:59:25.496 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 net_type=wifi conn_id=10 dst_ip=104.18.32.47 real_sni=bugfreenet.outlineishere.cv decoy_sni=chatgpt.com path=memfd+ipopt eff_ttl=10 hops=13 swap_ms=70 settle_ms=69 rx_bytes=1792 rst=false match=neither err_class=eof rtt_ms=118 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=3 reason=eof
21:59:25.499 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=10 dst_ip=104.18.32.47 real_sni=bugfreenet.outlineishere.cv drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=1612 rx_bytes=1792 duration_ms=312 stage=unverified_handshake_close err=io.EOF
21:59:25.588 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:59:26.549 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=6 dst_ip=104.18.32.47 real_sni=bugfreenet.outlineishere.cv drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=11245 rx_bytes=16380 duration_ms=11325 stage=confirmed_close err=clean_close
21:59:27.825 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=8 dst_ip=104.18.32.47 real_sni=bugfreenet.outlineishere.cv drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=11216 rx_bytes=86056 duration_ms=11359 stage=confirmed_close err=clean_close
21:59:28.621 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:59:33.538 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 tcp=104.18.32.47:443 sni=chatgpt.com drop=ipopt ttl=10 rx=5784 tx=2669 dur_ms=4911 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=5 reason=short_confirmed_close
21:59:33.541 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=14 dst_ip=104.18.32.47 real_sni=bugfreenet.outlineishere.cv drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=2669 rx_bytes=5784 duration_ms=4911 stage=short_confirmed_close err=short_confirmed_close
21:59:35.310 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=5 suppressed=4 iface=wlan0
21:59:35.402 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:59:35.405 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 cid=15 ip=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto count=5 suppressed=4 iface=wlan0
21:59:35.473 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 swap_ms=69 settle_ms=68 settle_capped=false rtt_ms=136 pre_ms=0 post_ms=68 wmem_ms=0 count=5 suppressed=4 iface=wlan0
21:59:35.477 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 fired cid=15 tcp=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=1605 swap_ms=69 settle_ms=68 count=5 suppressed=4 iface=wlan0
21:59:35.708 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 first_rx_ms=304 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real count=5 suppressed=4 iface=wlan0
21:59:35.818 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=11 dst_ip=104.18.32.47 real_sni=bugfreenet.outlineishere.cv drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=8129 rx_bytes=13593 duration_ms=10492 stage=confirmed_close err=clean_close
21:59:36.289 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=15 dst_ip=104.18.32.47 real_sni=bugfreenet.outlineishere.cv drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=4344 rx_bytes=40401 duration_ms=893 stage=confirmed_close err=clean_close
21:59:36.559 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:59:36.573 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:59:38.063 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=12 dst_ip=104.18.32.47 real_sni=bugfreenet.outlineishere.cv drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=5322 rx_bytes=12290 duration_ms=12731 stage=confirmed_close err=clean_close
21:59:38.150 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:59:42.567 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:59:43.390 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=13 dst_ip=104.18.32.47 real_sni=bugfreenet.outlineishere.cv drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=5001 rx_bytes=9141 duration_ms=17800 stage=confirmed_close err=clean_close
21:59:46.077 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=5 suppressed=4 iface=wlan0
21:59:46.173 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:59:46.177 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 cid=20 ip=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto count=5 suppressed=4 iface=wlan0
21:59:46.250 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 swap_ms=72 settle_ms=72 settle_capped=false rtt_ms=144 pre_ms=0 post_ms=72 wmem_ms=0 count=5 suppressed=4 iface=wlan0
21:59:46.254 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 fired cid=20 tcp=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=1605 swap_ms=72 settle_ms=72 count=5 suppressed=4 iface=wlan0
21:59:46.481 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 first_rx_ms=304 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real count=5 suppressed=4 iface=wlan0
21:59:47.073 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 tcp=104.18.32.47:443 sni=chatgpt.com drop=ipopt ttl=10 rx=5783 tx=4273 dur_ms=8922 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=1 reason=short_confirmed_close
21:59:47.078 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=18 dst_ip=104.18.32.47 real_sni=bugfreenet.outlineishere.cv drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=4273 rx_bytes=5783 duration_ms=8922 stage=short_confirmed_close err=short_confirmed_close
21:59:47.477 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 tcp=104.18.32.47:443 sni=chatgpt.com drop=ipopt ttl=10 rx=5782 tx=2669 dur_ms=4899 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=1 reason=short_confirmed_close
21:59:47.486 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-drop epoch=0 iface=wlan0 tcp=104.18.32.47:443 sni=chatgpt.com from=ipopt to=frag reason=short_confirmed_close
21:59:47.494 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=19 dst_ip=104.18.32.47 real_sni=bugfreenet.outlineishere.cv drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=2669 rx_bytes=5782 duration_ms=4899 stage=short_confirmed_close err=short_confirmed_close
21:59:48.062 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=frag cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:59:48.078 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-frag epoch=0 iface=wlan0 cid=21 variant=tls_rec host=104.18.32.47 sni=chatgpt.com sni_found=true sni_start=117 sni_end=144 cuts=[123 130 137] segs=4 delay_ms=6 tx=1605 bytes=1605
21:59:48.112 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=frag cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:59:48.126 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-frag epoch=0 iface=wlan0 cid=22 variant=tls_rec host=104.18.32.47 sni=chatgpt.com sni_found=true sni_start=117 sni_end=144 cuts=[123 130 137] segs=4 delay_ms=6 tx=1605 bytes=1605
21:59:54.249 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=frag cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:59:54.253 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-frag epoch=0 iface=wlan0 cid=23 variant=tls_rec host=104.18.32.47 sni=chatgpt.com sni_found=true sni_start=117 sni_end=144 cuts=[123 130 137] segs=4 delay_ms=6 tx=1605 bytes=1605
21:59:54.305 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=frag cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:59:54.318 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-frag epoch=0 iface=wlan0 cid=24 variant=tls_rec host=104.18.32.47 sni=chatgpt.com sni_found=true sni_start=117 sni_end=144 cuts=[123 130 137] segs=4 delay_ms=6 tx=1605 bytes=1605
21:59:54.972 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=frag cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:59:54.986 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-frag epoch=0 iface=wlan0 cid=25 variant=tls_rec host=104.18.32.47 sni=chatgpt.com sni_found=true sni_start=117 sni_end=144 cuts=[123 130 137] segs=4 delay_ms=6 tx=1605 bytes=1605
21:59:55.096 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=20 dst_ip=104.18.32.47 real_sni=bugfreenet.outlineishere.cv drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=4241 rx_bytes=5785 duration_ms=8921 stage=short_confirmed_close err=short_confirmed_close
21:59:55.237 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=frag cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:59:55.249 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-frag epoch=0 iface=wlan0 cid=26 variant=tls_rec host=104.18.32.47 sni=chatgpt.com sni_found=true sni_start=117 sni_end=144 cuts=[123 130 137] segs=4 delay_ms=6 tx=1605 bytes=1605
21:59:55.847 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=24 dst_ip=104.18.32.47 real_sni=chatgpt.com drop_mode=frag cfg_ttl=10 eff_ttl=0 measured_hops=13 tx_bytes=2906 rx_bytes=7054 duration_ms=1541 stage=confirmed_close err=clean_close
21:59:55.856 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=9 dst_ip=104.18.32.47 real_sni=bugfreenet.outlineishere.cv drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=4331 rx_bytes=11217 duration_ms=31878 stage=confirmed_close err=clean_close
21:59:55.861 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=21 dst_ip=104.18.32.47 real_sni=chatgpt.com drop_mode=frag cfg_ttl=10 eff_ttl=0 measured_hops=13 tx_bytes=4306 rx_bytes=5787 duration_ms=7791 stage=short_confirmed_close err=short_confirmed_close
21:59:55.867 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=22 dst_ip=104.18.32.47 real_sni=chatgpt.com drop_mode=frag cfg_ttl=10 eff_ttl=0 measured_hops=13 tx_bytes=5354 rx_bytes=12270 duration_ms=7746 stage=confirmed_close err=clean_close
21:59:56.122 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=16 dst_ip=104.18.32.47 real_sni=bugfreenet.outlineishere.cv drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=11738 rx_bytes=77681 duration_ms=19564 stage=confirmed_close err=clean_close
21:59:56.870 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-drop epoch=0 iface=wlan0 tcp=104.18.32.47:443 sni=chatgpt.com from=frag to=frag_tcp reason=short_confirmed_close
21:59:56.884 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=23 dst_ip=104.18.32.47 real_sni=chatgpt.com drop_mode=frag cfg_ttl=10 eff_ttl=0 measured_hops=13 tx_bytes=4241 rx_bytes=5789 duration_ms=2646 stage=short_confirmed_close err=short_confirmed_close
21:59:57.868 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=26 dst_ip=104.18.32.47 real_sni=chatgpt.com drop_mode=frag cfg_ttl=10 eff_ttl=0 measured_hops=13 tx_bytes=3115 rx_bytes=27678 duration_ms=2630 stage=confirmed_close err=clean_close
22:00:02.112 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=2 dst_ip=104.18.32.47 real_sni=bugfreenet.outlineishere.cv drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=9555 rx_bytes=9694 duration_ms=60903 stage=confirmed_close err=clean_close
22:00:02.999 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=7 suppressed=6 iface=wlan0
22:00:03.091 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=frag cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
22:00:03.094 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 cid=27 ip=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=frag cfg_drop=auto count=7 suppressed=6 iface=wlan0
22:00:03.112 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-frag epoch=0 iface=wlan0 cid=27 variant=tls_rec host=104.18.32.47 sni=chatgpt.com sni_found=true sni_start=117 sni_end=144 cuts=[123 130 137] segs=4 delay_ms=6 tx=1605 bytes=1605
22:00:03.232 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 first_rx_ms=119 srv_sid_len=32 decoy_sid_len=0 real_sid_len=32 match=real count=7 suppressed=6 iface=wlan0
22:00:05.587 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=frag cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
22:00:05.591 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=frag cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
22:00:05.598 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-frag epoch=0 iface=wlan0 cid=28 variant=tls_rec host=104.18.32.47 sni=chatgpt.com sni_found=true sni_start=117 sni_end=144 cuts=[123 130 137] segs=4 delay_ms=6 tx=1605 bytes=1605
22:00:05.605 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-frag epoch=0 iface=wlan0 cid=29 variant=tls_rec host=104.18.32.47 sni=chatgpt.com sni_found=true sni_start=117 sni_end=144 cuts=[123 130 137] segs=4 delay_ms=6 tx=1605 bytes=1605
22:00:08.717 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=frag cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
22:00:08.739 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-frag epoch=0 iface=wlan0 cid=30 variant=tls_rec host=104.18.32.47 sni=chatgpt.com sni_found=true sni_start=117 sni_end=144 cuts=[123 130 137] segs=4 delay_ms=6 tx=1605 bytes=1605
22:00:10.350 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=frag cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
22:00:10.360 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-frag epoch=0 iface=wlan0 cid=31 variant=tls_rec host=104.18.32.47 sni=chatgpt.com sni_found=true sni_start=117 sni_end=144 cuts=[123 130 137] segs=4 delay_ms=6 tx=1605 bytes=1605
```

## Errors (7)
```text
21:58:34.657 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=5/5 duration_ms=6 localProxy=127.0.0.1:1825 err=java.net.ConnectException: failed to connect to 127.0.0.1/127.0.0.1 (port 1825) from /127.0.0.1 (port 46468) after 12000ms: isConnected failed: ECONNREFUSED (Connection refused) cause=ErrnoException: isConnected failed: ECONNREFUSED (Connection refused)
21:58:34.666 [APP][ERROR] [System] Error: SSLHandshakeException: Connection closed by peer (NativeCrypto.java:-2)
21:59:00.482 [XRAY][ERROR] [Xray] 2026/12/27 20:59:00.477501 [Warning] common/errors: The feature HTTPUpgrade transport (with ALPN http/1.1, etc.) is deprecated, not recommended for using and might be removed. Please migrate to XHTTP H2 & H3 as soon as possible.
21:59:00.539 [XRAY][ERROR] [Xray] 2026/12/27 20:59:00.538447 from tcp:127.0.0.1:46476 rejected  proxy/socks: failed to read request > EOF
21:59:00.541 [XRAY][ERROR] [Xray] 2026/12/27 20:59:00.538472 [Info] [3399766445] app/proxyman/inbound: connection ends > proxy/socks: failed to read request > proxy/socks: failed to read request > EOF
21:59:14.205 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=1/3 duration_ms=13384 localProxy=127.0.0.1:1825 err=java.net.SocketTimeoutException: SSL handshake timed out cause=none
21:59:36.294 [XRAY][ERROR] [Xray] 2026/12/27 20:59:36.289344 [Info] [1908067334] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > write tcp 127.0.0.1:1825->127.0.0.1:46574: write: broken pipe
```
