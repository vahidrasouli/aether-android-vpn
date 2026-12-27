# Diagnostic Session Summary

## Active Core & Session
- **Core**: `xray` (v`v26.12.22`)
- **Tunnel Chain**: `TUN (172.19.0.1) -> HEV -> Xray (127.0.0.1:1825) -> vless (ws+tls)`
- **Outbound Protocol / Transport**: `vless (ws+tls)`
- **Profile**: `Decoy222 ID 🇮🇩 | OK`
- **Build**: `v1.1.0-debug-b241` (`1.1.0-debug-b241`)
- **Device**: Android API `28` / ABI `arm64-v8a`
- **Network**: `cellular` | iface=`rmnet0` | MTU=`1400`
- **DPI Evasion Spec**: mode=`Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)` method=`swap` sni=`chatgpt.com` ttl=`10` drop=`auto` dns_redirect=`true`
- **Session Start (UTC)**: `2026-12-27T12:31:18Z`
- **Session End (UTC)**: `2026-12-27T12:34:14Z`
- **Duration**: `2m 56s`

## Aggregated Counters
| Metric | Count |
|---|---|
| `ssl-fail` | 6 |
| `no-answer` | 2 |
| `eof-step` | 2 |
| `eof-reset` | 0 |
| `settle-cap` | 6 |
| `fallback-drop` | 6 |
| `eof_cooldown` | 0 |
| `reached` | 0 |
| `fallback-plain` | 7 |
| `churn` | 0 |
| `redirects_10s (peak)` | 29 |

## Per-Host End-of-Session State
| Host | Drop | eff_ttl | ttl_fails | ipopt_fails |
|---|---|---|---|---|
| `104.18.32.47` | `plain` | `10` | `1` | `0` |

## Top Repeated Destinations
- `188.114.99.0:443` — 208x
- `104.18.32.47:443` — 26x
- `149.154.165.136:443` — 12x
- `149.154.167.92:443` — 9x
- `127.0.0.1:1825` — 8x

## Updater (Last 5)
```text
13:31:18.341 [APP][UPDATER] [Updater] App updated to v1.1.0-debug-b241; relaunching MainActivity
```

## DPI_EVASION Timeline (146 events)
```text
13:31:59.197 [XRAY][DPI_EVASION] [Xray] Starting xray-core on 127.0.0.1:1825 [dpiEvasion=Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)] [iface=rmnet0 netType=cellular epoch=1]
13:32:00.406 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=loaded-spec epoch=0 iface=rmnet0 loaded mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=auto strict=false dns_redirect=true
13:32:00.525 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=rmnet0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
13:32:00.533 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=rmnet0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
13:32:00.549 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=rmnet0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
13:32:00.630 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=rmnet0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
13:32:00.660 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:32:00.667 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=rmnet0 cid=1 ip=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto
13:32:00.676 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:32:00.679 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=rmnet0 cid=2 ip=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto
13:32:00.682 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:32:00.685 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=rmnet0 cid=3 ip=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto
13:32:00.698 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:32:00.704 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=rmnet0 cid=4 ip=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto
13:32:00.734 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=rmnet0 swap_ms=81 settle_ms=80 settle_capped=false rtt_ms=160 pre_ms=0 post_ms=80 wmem_ms=0
13:32:00.745 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=rmnet0 fired cid=2 tcp=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=1913 swap_ms=81 settle_ms=80
13:32:00.758 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=rmnet0 swap_ms=80 settle_ms=80 settle_capped=false rtt_ms=160 pre_ms=0 post_ms=80 wmem_ms=0
13:32:00.783 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=rmnet0 fired cid=3 tcp=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=2009 swap_ms=80 settle_ms=80
13:32:00.799 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=rmnet0 swap_ms=80 settle_ms=79 settle_capped=false rtt_ms=158 pre_ms=0 post_ms=79 wmem_ms=0
13:32:00.813 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=rmnet0 fired cid=1 tcp=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=2009 swap_ms=80 settle_ms=79
13:32:00.817 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=rmnet0 swap_ms=75 settle_ms=74 settle_capped=false rtt_ms=148 pre_ms=0 post_ms=74 wmem_ms=0
13:32:00.819 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=rmnet0 fired cid=4 tcp=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=1945 swap_ms=75 settle_ms=74
13:32:00.975 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=rmnet0 first_rx_ms=322 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
13:32:00.984 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=rmnet0 first_rx_ms=325 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
13:32:01.004 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=rmnet0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
13:32:01.034 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=rmnet0 first_rx_ms=329 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
13:32:01.060 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=rmnet0 first_rx_ms=328 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
13:32:01.084 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:32:01.090 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=rmnet0 cid=5 ip=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto
13:32:01.103 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:32:01.105 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:32:01.132 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:32:01.158 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=rmnet0 swap_ms=72 settle_ms=71 settle_capped=false rtt_ms=142 pre_ms=0 post_ms=72 wmem_ms=0
13:32:01.161 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=rmnet0 fired cid=5 tcp=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=1913 swap_ms=72 settle_ms=71
13:32:01.407 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=rmnet0 first_rx_ms=317 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
13:32:01.723 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:32:01.732 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:32:01.739 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:32:01.752 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:32:02.614 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:32:02.621 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:32:02.626 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:32:02.635 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:32:03.650 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:32:03.660 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:32:03.664 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:32:03.671 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:32:05.051 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:32:05.060 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:32:05.246 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:32:05.485 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:32:05.493 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:32:05.682 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:32:05.976 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=rmnet0 tcp=104.18.32.47:443 sni=chatgpt.com drop=ipopt ttl=10 rx=3341 tx=2009 dur_ms=5329 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=26 reason=short_confirmed_close
13:32:05.985 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=3 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=2009 rx_bytes=3341 duration_ms=5329 stage=confirmed_timeout err=short_confirmed_close
13:32:05.991 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=rmnet0 tcp=104.18.32.47:443 sni=chatgpt.com drop=ipopt ttl=10 rx=3342 tx=1913 dur_ms=5336 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=26 reason=short_confirmed_close
13:32:05.997 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-drop epoch=0 iface=rmnet0 tcp=104.18.32.47:443 sni=chatgpt.com from=ipopt to=frag reason=short_confirmed_close
13:32:06.004 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=2 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1913 rx_bytes=3342 duration_ms=5336 stage=confirmed_timeout err=short_confirmed_close
13:32:06.009 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=rmnet0 tcp=104.18.32.47:443 sni=chatgpt.com drop=ipopt ttl=10 rx=3342 tx=2009 dur_ms=5343 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=59 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=26 reason=short_confirmed_close
13:32:06.015 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=1 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=2009 rx_bytes=3342 duration_ms=5344 stage=confirmed_timeout err=short_confirmed_close
13:32:06.049 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=rmnet0 tcp=104.18.32.47:443 sni=chatgpt.com drop=ipopt ttl=10 rx=3341 tx=1945 dur_ms=5332 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=59 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=28 reason=short_confirmed_close
13:32:06.054 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-drop epoch=0 iface=rmnet0 tcp=104.18.32.47:443 sni=chatgpt.com from=ipopt to=frag reason=short_confirmed_close
13:32:06.058 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=4 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1945 rx_bytes=3341 duration_ms=5333 stage=confirmed_timeout err=short_confirmed_close
13:32:06.110 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=frag cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:32:06.117 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-frag epoch=0 iface=rmnet0 cid=27 host=104.18.32.47 sni=chatgpt.com split=true cut=139 bytes=1913
13:32:06.124 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=frag cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:32:06.129 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-frag epoch=0 iface=rmnet0 cid=28 host=104.18.32.47 sni=chatgpt.com split=true cut=1963 bytes=1977
13:32:06.375 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=frag cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:32:06.383 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-frag epoch=0 iface=rmnet0 cid=29 host=104.18.32.47 sni=chatgpt.com split=true cut=156 bytes=2009
13:32:06.409 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=rmnet0 tcp=104.18.32.47:443 sni=chatgpt.com drop=ipopt ttl=10 rx=3341 tx=2009 dur_ms=5326 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=119 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=29 reason=short_confirmed_close
13:32:06.414 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=6 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=2009 rx_bytes=3341 duration_ms=5326 stage=confirmed_timeout err=short_confirmed_close
13:32:06.420 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-drop epoch=0 iface=rmnet0 tcp=104.18.32.47:443 sni=chatgpt.com from=ipopt to=frag reason=short_confirmed_close
13:32:06.425 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=7 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1945 rx_bytes=3340 duration_ms=5332 stage=confirmed_timeout err=short_confirmed_close
13:32:06.430 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=5 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1913 rx_bytes=3342 duration_ms=5341 stage=confirmed_timeout err=short_confirmed_close
13:32:06.437 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-drop epoch=0 iface=rmnet0 tcp=104.18.32.47:443 sni=chatgpt.com from=ipopt to=frag reason=short_confirmed_close
13:32:06.441 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=8 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=2009 rx_bytes=3341 duration_ms=5299 stage=confirmed_timeout err=short_confirmed_close
13:32:07.100 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=9 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=2009 rx_bytes=3340 duration_ms=5377 stage=confirmed_timeout err=short_confirmed_close
13:32:07.123 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-drop epoch=0 iface=rmnet0 tcp=104.18.32.47:443 sni=chatgpt.com from=ipopt to=frag reason=short_confirmed_close
13:32:07.135 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=12 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1977 rx_bytes=3340 duration_ms=5349 stage=confirmed_timeout err=short_confirmed_close
13:32:07.145 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=10 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1913 rx_bytes=3340 duration_ms=5371 stage=confirmed_timeout err=short_confirmed_close
13:32:07.150 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=11 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1945 rx_bytes=3341 duration_ms=5363 stage=confirmed_timeout err=short_confirmed_close
13:32:07.952 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=14 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=2009 rx_bytes=3340 duration_ms=5330 stage=confirmed_timeout err=short_confirmed_close
13:32:07.966 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=13 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1913 rx_bytes=3342 duration_ms=5336 stage=confirmed_timeout err=short_confirmed_close
13:32:07.978 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=16 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1913 rx_bytes=3342 duration_ms=5332 stage=confirmed_timeout err=short_confirmed_close
13:32:07.984 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=15 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=2009 rx_bytes=3341 duration_ms=5332 stage=confirmed_timeout err=short_confirmed_close
13:32:08.204 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=28 dst_ip=104.18.32.47 real_sni=chatgpt.com drop_mode=frag cfg_ttl=10 eff_ttl=0 measured_hops=14 tx_bytes=0 rx_bytes=9652 duration_ms=2078 stage=short_confirmed_close err=short_confirmed_close
13:32:08.537 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=hops-measured epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com cfg_ttl=10 measured=14 ceiling=10 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached prev_ttl=10
13:32:08.546 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=hops-measured epoch=0 iface=rmnet0 hops host=104.18.32.47 measured=14 eff_ttl=10 mark=0
13:32:08.953 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=17 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1913 rx_bytes=3342 duration_ms=5302 stage=confirmed_timeout err=short_confirmed_close
13:32:08.972 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=19 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1913 rx_bytes=3341 duration_ms=5313 stage=confirmed_timeout err=short_confirmed_close
13:32:08.984 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=18 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1913 rx_bytes=3342 duration_ms=5316 stage=confirmed_timeout err=short_confirmed_close
13:32:08.991 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=20 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=2009 rx_bytes=3340 duration_ms=5309 stage=confirmed_timeout err=short_confirmed_close
13:32:10.383 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=22 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=2009 rx_bytes=3341 duration_ms=5328 stage=confirmed_timeout err=short_confirmed_close
13:32:10.396 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=21 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1977 rx_bytes=3341 duration_ms=5337 stage=confirmed_timeout err=short_confirmed_close
13:32:10.571 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=23 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1913 rx_bytes=3342 duration_ms=5324 stage=confirmed_timeout err=short_confirmed_close
13:32:10.803 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=24 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1913 rx_bytes=3342 duration_ms=5317 stage=confirmed_timeout err=short_confirmed_close
13:32:10.823 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=25 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1945 rx_bytes=3341 duration_ms=5331 stage=confirmed_timeout err=short_confirmed_close
13:32:11.063 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=26 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1977 rx_bytes=3341 duration_ms=5379 stage=confirmed_timeout err=short_confirmed_close
13:32:11.228 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 iface=rmnet0 net_type=cellular host=104.18.32.47 sni=chatgpt.com ttl_s=90 reason=short_confirmed_close
13:32:11.234 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=27 dst_ip=104.18.32.47 real_sni=chatgpt.com drop_mode=frag cfg_ttl=10 eff_ttl=0 measured_hops=14 tx_bytes=0 rx_bytes=9593 duration_ms=5117 stage=confirmed_timeout err=short_confirmed_close
13:32:11.513 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=29 dst_ip=104.18.32.47 real_sni=chatgpt.com drop_mode=frag cfg_ttl=10 eff_ttl=0 measured_hops=14 tx_bytes=0 rx_bytes=7358 duration_ms=5138 stage=confirmed_timeout err=short_confirmed_close
13:32:14.865 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=25 suppressed=24 iface=rmnet0
13:32:14.959 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 iface=rmnet0 comp=fallback-plain host=104.18.32.47 sni=chatgpt.com iface=rmnet0 net_type=cellular reason=short_confirmed_close ttl_s=90
13:32:14.968 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=0 dst_ip=104.18.32.47 real_sni=- drop_mode=plain cfg_ttl=10 eff_ttl=0 measured_hops=0 tx_bytes=0 rx_bytes=0 duration_ms=0 stage=wrap_bypass err=plain_fallback:short_confirmed_close
13:32:33.069 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=2 suppressed=1 iface=rmnet0
13:32:33.176 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 iface=rmnet0 comp=fallback-plain host=104.18.32.47 sni=chatgpt.com iface=rmnet0 net_type=cellular reason=short_confirmed_close ttl_s=90
13:32:33.181 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=0 dst_ip=104.18.32.47 real_sni=- drop_mode=plain cfg_ttl=10 eff_ttl=0 measured_hops=0 tx_bytes=0 rx_bytes=0 duration_ms=0 stage=wrap_bypass err=plain_fallback:short_confirmed_close
13:32:52.820 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=7 suppressed=6 iface=rmnet0
13:32:53.013 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 iface=rmnet0 comp=fallback-plain host=104.18.32.47 sni=chatgpt.com iface=rmnet0 net_type=cellular reason=short_confirmed_close ttl_s=90
13:32:53.016 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=0 dst_ip=104.18.32.47 real_sni=- drop_mode=plain cfg_ttl=10 eff_ttl=0 measured_hops=0 tx_bytes=0 rx_bytes=0 duration_ms=0 stage=wrap_bypass err=plain_fallback:short_confirmed_close
13:33:03.327 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=14 suppressed=13 iface=rmnet0
13:33:03.415 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 iface=rmnet0 comp=fallback-plain host=104.18.32.47 sni=chatgpt.com iface=rmnet0 net_type=cellular reason=short_confirmed_close ttl_s=90
13:33:03.419 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=0 dst_ip=104.18.32.47 real_sni=- drop_mode=plain cfg_ttl=10 eff_ttl=0 measured_hops=0 tx_bytes=0 rx_bytes=0 duration_ms=0 stage=wrap_bypass err=plain_fallback:short_confirmed_close
13:33:26.399 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=3 suppressed=2 iface=rmnet0
13:33:26.499 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 iface=rmnet0 comp=fallback-plain host=104.18.32.47 sni=chatgpt.com iface=rmnet0 net_type=cellular reason=short_confirmed_close ttl_s=90
13:33:26.507 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=0 dst_ip=104.18.32.47 real_sni=- drop_mode=plain cfg_ttl=10 eff_ttl=0 measured_hops=0 tx_bytes=0 rx_bytes=0 duration_ms=0 stage=wrap_bypass err=plain_fallback:short_confirmed_close
13:33:41.143 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=2 suppressed=1 iface=rmnet0
13:33:41.237 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:33:41.244 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 cid=30 ip=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto count=25 suppressed=24 iface=rmnet0
13:33:41.293 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 swap_ms=42 settle_ms=41 settle_capped=false rtt_ms=167 pre_ms=0 post_ms=42 wmem_ms=0 count=22 suppressed=21 iface=rmnet0
13:33:41.300 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 fired cid=30 tcp=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl path=memfd+ttl real_bytes=1977 swap_ms=42 settle_ms=41 count=22 suppressed=21 iface=rmnet0
13:33:41.535 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 first_rx_ms=284 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real count=25 suppressed=24 iface=rmnet0
13:33:41.638 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:33:42.612 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:33:43.009 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:33:43.693 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:33:44.479 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:33:44.690 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=no-answer epoch=0 iface=rmnet0 no-answer tcp=104.18.32.47:443 sni=chatgpt.com drop=ttl ttl=10 window=3s
13:33:45.464 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:33:46.536 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 tcp=104.18.32.47:443 sni=chatgpt.com drop=ttl ttl=10 rx=3342 tx=1977 dur_ms=5298 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=204 ttl_fails=1 ipopt_fails=0 eof_fails=0 redirects_10s=7 reason=short_confirmed_close count=25 suppressed=24 iface=rmnet0
13:33:46.544 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=eof-step epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com from_ttl=10 to_ttl=11 hops=14 reason=short_confirmed_close
13:33:46.551 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=30 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1977 rx_bytes=3342 duration_ms=5299 stage=confirmed_timeout err=short_confirmed_close
13:33:46.688 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:33:47.080 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:33:47.899 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=32 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=2009 rx_bytes=3340 duration_ms=5286 stage=confirmed_timeout err=short_confirmed_close
13:33:48.382 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=eof-step epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com from_ttl=10 to_ttl=11 hops=14 reason=short_confirmed_close
13:33:48.389 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=33 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1913 rx_bytes=3340 duration_ms=5372 stage=confirmed_timeout err=short_confirmed_close
13:33:48.972 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=34 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1977 rx_bytes=3342 duration_ms=5279 stage=confirmed_timeout err=short_confirmed_close
13:33:49.757 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-drop epoch=0 tcp=104.18.32.47:443 sni=chatgpt.com from=ttl to=frag reason=short_confirmed_close count=9 suppressed=8 iface=rmnet0
13:33:49.760 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=35 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1977 rx_bytes=3341 duration_ms=5279 stage=confirmed_timeout err=short_confirmed_close
13:33:50.129 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=no-answer epoch=0 iface=rmnet0 no-answer tcp=104.18.32.47:443 sni=chatgpt.com drop=ttl ttl=10 window=3s
13:33:50.279 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 iface=rmnet0 comp=fallback-plain host=104.18.32.47 sni=chatgpt.com iface=rmnet0 net_type=cellular reason=eof_ipopt_cooldown_exhausted ttl_s=90
13:33:50.286 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=0 dst_ip=104.18.32.47 real_sni=- drop_mode=plain cfg_ttl=10 eff_ttl=0 measured_hops=0 tx_bytes=0 rx_bytes=0 duration_ms=0 stage=wrap_bypass err=plain_fallback:eof_ipopt_cooldown_exhausted
13:33:50.760 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=36 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=2009 rx_bytes=3340 duration_ms=5296 stage=confirmed_timeout err=short_confirmed_close
13:33:51.963 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=37 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=2009 rx_bytes=3342 duration_ms=5274 stage=confirmed_timeout err=short_confirmed_close
13:33:58.294 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=11 suppressed=10 iface=rmnet0
```

## Errors (47)
```text
13:31:59.636 [XRAY][ERROR] [Xray] 2026/12/27 12:31:59.635368 [Warning] common/errors: The feature WebSocket transport (with ALPN http/1.1, etc.) is deprecated, not recommended for using and might be removed. Please migrate to XHTTP H2 & H3 as soon as possible.
13:31:59.641 [XRAY][ERROR] [Xray] 2026/12/27 12:31:59.639236 [Warning] common/errors: This feature "host" in "headers" is deprecated, will be removed soon and being migrated to independent "host". Please update your config(s) according to release note and documentation before removal.
13:31:59.869 [XRAY][ERROR] [Xray] 2026/12/27 12:31:59.868437 from tcp:127.0.0.1:32808 rejected  proxy/socks: failed to read request > EOF
13:31:59.873 [XRAY][ERROR] [Xray] 2026/12/27 12:31:59.868489 [Info] [241224531] app/proxyman/inbound: connection ends > proxy/socks: failed to read request > proxy/socks: failed to read request > EOF
13:32:00.990 [XRAY][ERROR] [Xray] 2026/12/27 12:32:00.979545 [Error] [1649120894] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:32:01.015 [XRAY][ERROR] [Xray] 2026/12/27 12:32:00.981236 [Error] [3838126610] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:32:01.042 [XRAY][ERROR] [Xray] 2026/12/27 12:32:00.986637 [Error] [755871433] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:32:01.064 [XRAY][ERROR] [Xray] 2026/12/27 12:32:01.033391 [Error] [178513903] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:32:01.411 [XRAY][ERROR] [Xray] 2026/12/27 12:32:01.409199 [Error] [755871433] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:32:01.426 [XRAY][ERROR] [Xray] 2026/12/27 12:32:01.417023 [Error] [3838126610] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:32:01.437 [XRAY][ERROR] [Xray] 2026/12/27 12:32:01.420737 [Error] [1649120894] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:32:01.446 [XRAY][ERROR] [Xray] 2026/12/27 12:32:01.431118 [Error] [178513903] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:32:02.102 [XRAY][ERROR] [Xray] 2026/12/27 12:32:02.101131 [Error] [755871433] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:32:02.109 [XRAY][ERROR] [Xray] 2026/12/27 12:32:02.102781 [Error] [1649120894] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:32:02.114 [XRAY][ERROR] [Xray] 2026/12/27 12:32:02.102895 [Error] [3838126610] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:32:02.120 [XRAY][ERROR] [Xray] 2026/12/27 12:32:02.105256 [Error] [178513903] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:32:02.953 [XRAY][ERROR] [Xray] 2026/12/27 12:32:02.952150 [Error] [178513903] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:32:02.961 [XRAY][ERROR] [Xray] 2026/12/27 12:32:02.954582 [Error] [1649120894] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:32:02.968 [XRAY][ERROR] [Xray] 2026/12/27 12:32:02.954878 [Error] [755871433] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:32:02.976 [XRAY][ERROR] [Xray] 2026/12/27 12:32:02.956963 [Error] [3838126610] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:32:03.960 [XRAY][ERROR] [Xray] 2026/12/27 12:32:03.959184 [Error] [1649120894] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:32:03.974 [XRAY][ERROR] [Xray] 2026/12/27 12:32:03.972984 [Error] [755871433] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:32:03.985 [XRAY][ERROR] [Xray] 2026/12/27 12:32:03.975636 [Error] [3838126610] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:32:03.992 [XRAY][ERROR] [Xray] 2026/12/27 12:32:03.978052 [Error] [178513903] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:32:04.762 [XRAY][ERROR] [Xray] 2026/12/27 12:32:04.760498 [Info] [1649120894] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
13:32:04.774 [XRAY][ERROR] [Xray] 2026/12/27 12:32:04.773898 [Info] [755871433] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
13:32:04.776 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=1/3 duration_ms=4528 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
13:32:04.782 [XRAY][ERROR] [Xray] 2026/12/27 12:32:04.777463 [Info] [3838126610] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
13:32:04.792 [XRAY][ERROR] [Xray] 2026/12/27 12:32:04.779296 [Info] [178513903] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
13:32:05.382 [XRAY][ERROR] [Xray] 2026/12/27 12:32:05.381531 [Error] [70525307] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:32:05.401 [XRAY][ERROR] [Xray] 2026/12/27 12:32:05.384602 [Error] [3749724487] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:32:05.572 [XRAY][ERROR] [Xray] 2026/12/27 12:32:05.571618 [Error] [3783029361] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:32:05.804 [XRAY][ERROR] [Xray] 2026/12/27 12:32:05.803198 [Error] [3749724487] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:32:05.823 [XRAY][ERROR] [Xray] 2026/12/27 12:32:05.822593 [Error] [70525307] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:32:06.064 [XRAY][ERROR] [Xray] 2026/12/27 12:32:06.062913 [Error] [3783029361] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:32:19.536 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=2/5 duration_ms=14405 localProxy=127.0.0.1:1825 err=java.net.SocketTimeoutException: Read timed out cause=none
13:32:22.222 [XRAY][ERROR] [Xray] 2026/12/27 12:32:22.220808 [Info] [744608675] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer request payload > websocket: close sent
13:33:01.184 [XRAY][ERROR] [Xray] 2026/12/27 12:33:01.183352 [Info] [3994569185] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > write tcp 127.0.0.1:1825->127.0.0.1:33166: write: broken pipe
13:33:41.542 [XRAY][ERROR] [Xray] 2026/12/27 12:33:41.539858 [Error] [1883246510] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:33:42.905 [XRAY][ERROR] [Xray] 2026/12/27 12:33:42.902684 [Error] [2719014737] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:33:43.387 [XRAY][ERROR] [Xray] 2026/12/27 12:33:43.386005 [Error] [2719014737] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:33:43.978 [XRAY][ERROR] [Xray] 2026/12/27 12:33:43.976436 [Error] [2719014737] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:33:44.762 [XRAY][ERROR] [Xray] 2026/12/27 12:33:44.761372 [Error] [2719014737] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:33:45.764 [XRAY][ERROR] [Xray] 2026/12/27 12:33:45.763405 [Error] [2719014737] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:33:46.566 [XRAY][ERROR] [Xray] 2026/12/27 12:33:46.565013 [Info] [2719014737] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
13:33:46.983 [XRAY][ERROR] [Xray] 2026/12/27 12:33:46.981277 [Error] [3078795516] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:33:52.082 [XRAY][ERROR] [Xray] 2026/12/27 12:33:52.081032 [Info] [3347126877] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer request payload > websocket: close sent
```
