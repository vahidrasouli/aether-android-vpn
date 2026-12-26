# Diagnostic Session Summary

## Active Core & Session
- **Core**: `xray` (v`v26.12.22`)
- **Tunnel Chain**: `TUN (172.19.0.1) -> HEV -> Xray (127.0.0.1:1825) -> vless (ws+tls)`
- **Outbound Protocol / Transport**: `vless (ws+tls)`
- **Profile**: `Decoy222 ID 🇮🇩 | OK`
- **Build**: `v1.1.0-debug-b227` (`1.1.0-debug-b227`)
- **Device**: Android API `28` / ABI `arm64-v8a`
- **Network**: `cellular` | iface=`rmnet0` | MTU=`1400`
- **DPI Evasion Spec**: mode=`Decoy SNI (chatgpt.com, swap, TTL 12, DNS redirect)` method=`swap` sni=`chatgpt.com` ttl=`12` drop=`ttl` dns_redirect=`true`
- **Session Start (UTC)**: `2026-12-26T23:17:31Z`
- **Session End (UTC)**: `2026-12-26T23:18:18Z`
- **Duration**: `0m 47s`

## Aggregated Counters
| Metric | Count |
|---|---|
| `ssl-fail` | 1 |
| `no-answer` | 4 |
| `eof-step` | 0 |
| `eof-reset` | 0 |
| `settle-cap` | 8 |
| `fallback-drop` | 0 |
| `eof_cooldown` | 0 |
| `reached` | 0 |
| `fallback-plain` | 0 |
| `churn` | 0 |
| `redirects_10s (peak)` | 7 |

## Per-Host End-of-Session State
| Host | Drop | eff_ttl | ttl_fails | ipopt_fails |
|---|---|---|---|---|
| `104.18.32.47` | `ttl` | `12` | `1` | `0` |
| `172.64.155.209` | `ttl` | `12` | `-` | `-` |

## Top Repeated Destinations
- `188.114.99.0:443` — 122x
- `104.18.32.47:443` — 17x
- `127.0.0.1:1825` — 10x
- `1.1.1.1:443` — 5x
- `149.154.167.92:443` — 4x

## Updater (Last 5)
_No UPDATER lines recorded._

## DPI_EVASION Timeline (85 events)
```text
00:17:31.094 [XRAY][DPI_EVASION] [Xray] Starting xray-core on 127.0.0.1:1825 [dpiEvasion=Decoy SNI (chatgpt.com, swap, TTL 12, DNS redirect)]
00:17:31.898 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=loaded-spec epoch=0 iface=rmnet0 loaded mode=decoy_sni method=swap sni=chatgpt.com ttl=12 drop=ttl strict=false dns_redirect=true
00:17:31.934 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=rmnet0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
00:17:32.030 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=12 measured=0 ceiling=12 cached_ttl=0 eof_fails=0 final_eff_ttl=12 src=init
00:17:32.036 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=rmnet0 cid=1 ip=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=12 drop=ttl cfg_drop=ttl
00:17:32.076 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=rmnet0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
00:17:32.087 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=rmnet0 swap_ms=36 settle_ms=34 settle_capped=false rtt_ms=139 pre_ms=0 post_ms=35 wmem_ms=0
00:17:32.090 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=rmnet0 fired cid=1 tcp=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=12 drop=ttl path=memfd+ttl real_bytes=1977 swap_ms=36 settle_ms=34
00:17:32.191 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=12 measured=0 ceiling=12 cached_ttl=0 eof_fails=0 final_eff_ttl=12 src=init
00:17:32.193 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=rmnet0 cid=2 ip=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=12 drop=ttl cfg_drop=ttl
00:17:32.243 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=rmnet0 swap_ms=49 settle_ms=48 settle_capped=false rtt_ms=193 pre_ms=0 post_ms=49 wmem_ms=0
00:17:32.245 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=rmnet0 fired cid=2 tcp=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=12 drop=ttl path=memfd+ttl real_bytes=1977 swap_ms=49 settle_ms=48
00:17:32.322 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=rmnet0 first_rx_ms=271 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
00:17:32.325 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=rmnet0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
00:17:32.419 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=12 measured=0 ceiling=12 cached_ttl=0 eof_fails=0 final_eff_ttl=12 src=init
00:17:32.422 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=rmnet0 cid=3 ip=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=12 drop=ttl cfg_drop=ttl
00:17:32.460 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=rmnet0 swap_ms=36 settle_ms=35 settle_capped=false rtt_ms=142 pre_ms=0 post_ms=36 wmem_ms=0
00:17:32.461 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=rmnet0 fired cid=3 tcp=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=12 drop=ttl path=memfd+ttl real_bytes=1977 swap_ms=36 settle_ms=35
00:17:32.530 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=rmnet0 first_rx_ms=336 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
00:17:32.537 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=rmnet0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
00:17:32.653 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=12 measured=0 ceiling=12 cached_ttl=0 eof_fails=0 final_eff_ttl=12 src=init
00:17:32.657 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=rmnet0 cid=4 ip=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=12 drop=ttl cfg_drop=ttl
00:17:32.685 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=rmnet0 first_rx_ms=262 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
00:17:32.703 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=rmnet0 swap_ms=45 settle_ms=44 settle_capped=false rtt_ms=179 pre_ms=0 post_ms=45 wmem_ms=0
00:17:32.705 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=rmnet0 fired cid=4 tcp=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=12 drop=ttl path=memfd+ttl real_bytes=1913 swap_ms=45 settle_ms=44
00:17:32.891 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=rmnet0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
00:17:32.996 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=rmnet0 first_rx_ms=338 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
00:17:33.007 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=12 measured=0 ceiling=12 cached_ttl=0 eof_fails=0 final_eff_ttl=12 src=init
00:17:33.009 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=rmnet0 cid=5 ip=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=12 drop=ttl cfg_drop=ttl
00:17:33.043 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=rmnet0 swap_ms=33 settle_ms=33 settle_capped=false rtt_ms=172 pre_ms=0 post_ms=33 wmem_ms=0
00:17:33.045 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=rmnet0 fired cid=5 tcp=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=12 drop=ttl path=memfd+ttl real_bytes=2009 swap_ms=33 settle_ms=33
00:17:33.308 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=rmnet0 first_rx_ms=298 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
00:17:33.317 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=12 measured=0 ceiling=12 cached_ttl=0 eof_fails=0 final_eff_ttl=12 src=init
00:17:33.805 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=12 measured=0 ceiling=12 cached_ttl=0 eof_fails=0 final_eff_ttl=12 src=init
00:17:34.144 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=12 measured=0 ceiling=12 cached_ttl=0 eof_fails=0 final_eff_ttl=12 src=init
00:17:34.763 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=12 measured=0 ceiling=12 cached_ttl=0 eof_fails=0 final_eff_ttl=12 src=init
00:17:35.147 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=12 measured=0 ceiling=12 cached_ttl=0 eof_fails=0 final_eff_ttl=12 src=init
00:17:36.001 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=12 measured=0 ceiling=12 cached_ttl=0 eof_fails=0 final_eff_ttl=12 src=init
00:17:36.355 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=12 measured=0 ceiling=12 cached_ttl=0 eof_fails=0 final_eff_ttl=12 src=init
00:17:36.360 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=12 measured=0 ceiling=12 cached_ttl=0 eof_fails=0 final_eff_ttl=12 src=init
00:17:36.866 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=12 measured=0 ceiling=12 cached_ttl=0 eof_fails=0 final_eff_ttl=12 src=init
00:17:36.921 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=12 measured=0 ceiling=12 cached_ttl=0 eof_fails=0 final_eff_ttl=12 src=init
00:17:37.505 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=12 measured=0 ceiling=12 cached_ttl=0 eof_fails=0 final_eff_ttl=12 src=init
00:17:37.705 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=12 measured=0 ceiling=12 cached_ttl=0 eof_fails=0 final_eff_ttl=12 src=init
00:17:38.304 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=12 measured=0 ceiling=12 cached_ttl=0 eof_fails=0 final_eff_ttl=12 src=init
00:17:38.683 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=12 measured=0 ceiling=12 cached_ttl=0 eof_fails=0 final_eff_ttl=12 src=init
00:17:39.344 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=12 measured=0 ceiling=12 cached_ttl=0 eof_fails=0 final_eff_ttl=12 src=init
00:17:42.374 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=no-answer epoch=0 iface=rmnet0 no-answer tcp=104.18.32.47:443 sni=chatgpt.com drop=ttl ttl=12 window=3s
00:17:43.807 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=16 suppressed=15 iface=rmnet0
00:17:43.906 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=12 measured=0 ceiling=12 cached_ttl=0 eof_fails=0 final_eff_ttl=12 src=init
00:17:43.911 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 cid=21 ip=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=12 drop=ttl cfg_drop=ttl count=16 suppressed=15 iface=rmnet0
00:17:43.922 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 swap_ms=10 settle_ms=10 settle_capped=false rtt_ms=158 pre_ms=0 post_ms=10 wmem_ms=0 count=16 suppressed=15 iface=rmnet0
00:17:43.924 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 fired cid=21 tcp=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=12 drop=ttl path=memfd+ttl real_bytes=1913 swap_ms=10 settle_ms=10 count=16 suppressed=15 iface=rmnet0
00:17:44.163 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 first_rx_ms=252 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real count=15 suppressed=14 iface=rmnet0
00:17:44.281 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=12 measured=0 ceiling=12 cached_ttl=0 eof_fails=0 final_eff_ttl=12 src=init
00:17:47.301 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=no-answer epoch=0 iface=rmnet0 no-answer tcp=104.18.32.47:443 sni=chatgpt.com drop=ttl ttl=12 window=3s
00:17:49.585 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=12 measured=0 ceiling=12 cached_ttl=0 eof_fails=0 final_eff_ttl=12 src=init
00:17:49.967 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=12 measured=0 ceiling=12 cached_ttl=0 eof_fails=0 final_eff_ttl=12 src=init
00:17:50.634 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=12 measured=0 ceiling=12 cached_ttl=0 eof_fails=0 final_eff_ttl=12 src=init
00:17:51.454 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=12 measured=0 ceiling=12 cached_ttl=0 eof_fails=0 final_eff_ttl=12 src=init
00:17:52.441 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=12 measured=0 ceiling=12 cached_ttl=0 eof_fails=0 final_eff_ttl=12 src=init
00:17:54.944 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=7 suppressed=6 iface=rmnet0
00:17:55.054 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=12 measured=0 ceiling=12 cached_ttl=0 eof_fails=0 final_eff_ttl=12 src=init
00:17:55.057 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 cid=28 ip=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=12 drop=ttl cfg_drop=ttl count=7 suppressed=6 iface=rmnet0
00:17:55.079 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 swap_ms=18 settle_ms=17 settle_capped=false rtt_ms=190 pre_ms=0 post_ms=18 wmem_ms=0 count=7 suppressed=6 iface=rmnet0
00:17:55.082 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 fired cid=28 tcp=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=12 drop=ttl path=memfd+ttl real_bytes=1945 swap_ms=18 settle_ms=17 count=7 suppressed=6 iface=rmnet0
00:17:55.332 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 first_rx_ms=271 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real count=6 suppressed=5 iface=rmnet0
00:17:55.458 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=12 measured=0 ceiling=12 cached_ttl=0 eof_fails=0 final_eff_ttl=12 src=init
00:17:56.090 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=12 measured=0 ceiling=12 cached_ttl=0 eof_fails=0 final_eff_ttl=12 src=init
00:17:56.843 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=12 measured=0 ceiling=12 cached_ttl=0 eof_fails=0 final_eff_ttl=12 src=init
00:17:57.824 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=12 measured=0 ceiling=12 cached_ttl=0 eof_fails=0 final_eff_ttl=12 src=init
00:18:01.054 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=12 measured=0 ceiling=12 cached_ttl=0 eof_fails=0 final_eff_ttl=12 src=init
00:18:01.443 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=12 measured=0 ceiling=12 cached_ttl=0 eof_fails=0 final_eff_ttl=12 src=init
00:18:04.463 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=no-answer epoch=0 iface=rmnet0 no-answer tcp=104.18.32.47:443 sni=chatgpt.com drop=ttl ttl=12 window=3s
00:18:09.358 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=rmnet0 net_type=cellular conn_id=20 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com decoy_sni=chatgpt.com path=memfd+ttl eff_ttl=12 hops=0 swap_ms=22 settle_ms=22 rx_bytes=0 rst=false match=none err_class=eof rtt_ms=208 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=1 ipopt_fails=0 eof_fails=0 redirects_10s=7 reason=eof
00:18:09.369 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=20 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=12 eff_ttl=12 measured_hops=0 tx_bytes=1977 rx_bytes=0 duration_ms=30012 stage=no_answer_close err=io.EOF
00:18:10.028 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com count=7 suppressed=6 iface=rmnet0
00:18:10.144 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ttl cfg_ttl=12 measured=0 ceiling=12 cached_ttl=0 eof_fails=0 final_eff_ttl=12 src=init
00:18:10.147 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 cid=35 ip=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=12 drop=ttl cfg_drop=ttl count=7 suppressed=6 iface=rmnet0
00:18:10.197 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 swap_ms=48 settle_ms=46 settle_capped=false rtt_ms=187 pre_ms=0 post_ms=47 wmem_ms=0 count=7 suppressed=6 iface=rmnet0
00:18:10.200 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 fired cid=35 tcp=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=12 drop=ttl path=memfd+ttl real_bytes=1945 swap_ms=48 settle_ms=46 count=7 suppressed=6 iface=rmnet0
00:18:10.454 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 first_rx_ms=304 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real count=6 suppressed=5 iface=rmnet0
00:18:10.573 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ttl cfg_ttl=12 measured=0 ceiling=12 cached_ttl=0 eof_fails=0 final_eff_ttl=12 src=init
00:18:11.249 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ttl cfg_ttl=12 measured=0 ceiling=12 cached_ttl=0 eof_fails=0 final_eff_ttl=12 src=init
00:18:12.054 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ttl cfg_ttl=12 measured=0 ceiling=12 cached_ttl=0 eof_fails=0 final_eff_ttl=12 src=init
```

## Errors (52)
```text
00:17:31.421 [XRAY][ERROR] [Xray] 2026/12/26 23:17:31.420379 [Warning] common/errors: The feature WebSocket transport (with ALPN http/1.1, etc.) is deprecated, not recommended for using and might be removed. Please migrate to XHTTP H2 & H3 as soon as possible.
00:17:31.424 [XRAY][ERROR] [Xray] 2026/12/26 23:17:31.420767 [Warning] common/errors: This feature "host" in "headers" is deprecated, will be removed soon and being migrated to independent "host". Please update your config(s) according to release note and documentation before removal.
00:17:31.567 [XRAY][ERROR] [Xray] 2026/12/26 23:17:31.566431 [Info] [3209551195] app/proxyman/inbound: connection ends > proxy/socks: failed to read request > proxy/socks: failed to read request > EOF
00:17:31.579 [XRAY][ERROR] [Xray] 2026/12/26 23:17:31.566905 from tcp:127.0.0.1:48874 rejected  proxy/socks: failed to read request > EOF
00:17:32.327 [XRAY][ERROR] [Xray] 2026/12/26 23:17:32.323422 [Error] [961900] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:17:32.534 [XRAY][ERROR] [Xray] 2026/12/26 23:17:32.532413 [Error] [2256965774] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:17:32.688 [XRAY][ERROR] [Xray] 2026/12/26 23:17:32.688175 [Error] [961900] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:17:33.005 [XRAY][ERROR] [Xray] 2026/12/26 23:17:33.004307 [Error] [2256965774] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:17:33.311 [XRAY][ERROR] [Xray] 2026/12/26 23:17:33.309810 [Error] [961900] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:17:33.623 [XRAY][ERROR] [Xray] 2026/12/26 23:17:33.622580 [Error] [2256965774] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:17:34.052 [XRAY][ERROR] [Xray] 2026/12/26 23:17:34.052157 [Error] [961900] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:17:34.440 [XRAY][ERROR] [Xray] 2026/12/26 23:17:34.438821 [Error] [2256965774] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:17:35.059 [XRAY][ERROR] [Xray] 2026/12/26 23:17:35.058470 [Error] [961900] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:17:35.434 [XRAY][ERROR] [Xray] 2026/12/26 23:17:35.433266 [Error] [2256965774] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:17:35.861 [XRAY][ERROR] [Xray] 2026/12/26 23:17:35.860088 [Info] [961900] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
00:17:35.865 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=1/3 duration_ms=3997 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
00:17:36.248 [XRAY][ERROR] [Xray] 2026/12/26 23:17:36.234169 [Info] [2256965774] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
00:17:36.260 [XRAY][ERROR] [Xray] 2026/12/26 23:17:36.259391 [Error] [2859311516] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:17:36.614 [XRAY][ERROR] [Xray] 2026/12/26 23:17:36.613454 [Error] [2859311516] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:17:36.726 [XRAY][ERROR] [Xray] 2026/12/26 23:17:36.725606 [Error] [2917557686] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:17:37.190 [XRAY][ERROR] [Xray] 2026/12/26 23:17:37.189648 [Error] [2917557686] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:17:37.210 [XRAY][ERROR] [Xray] 2026/12/26 23:17:37.209569 [Error] [2859311516] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:17:37.786 [XRAY][ERROR] [Xray] 2026/12/26 23:17:37.786245 [Error] [2917557686] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:17:37.989 [XRAY][ERROR] [Xray] 2026/12/26 23:17:37.989186 [Error] [2859311516] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:17:38.604 [XRAY][ERROR] [Xray] 2026/12/26 23:17:38.604066 [Error] [2917557686] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:17:38.948 [XRAY][ERROR] [Xray] 2026/12/26 23:17:38.947785 [Error] [2859311516] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:17:39.750 [XRAY][ERROR] [Xray] 2026/12/26 23:17:39.749113 [Info] [2859311516] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
00:17:44.167 [XRAY][ERROR] [Xray] 2026/12/26 23:17:44.165834 [Error] [3013915447] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:17:48.252 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=2/5 duration_ms=12029 localProxy=127.0.0.1:1825 err=java.net.SocketTimeoutException: SSL handshake timed out cause=none
00:17:49.840 [XRAY][ERROR] [Xray] 2026/12/26 23:17:49.839255 [Error] [596736122] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:17:50.310 [XRAY][ERROR] [Xray] 2026/12/26 23:17:50.309183 [Error] [596736122] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:17:50.938 [XRAY][ERROR] [Xray] 2026/12/26 23:17:50.937011 [Error] [596736122] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:17:51.734 [XRAY][ERROR] [Xray] 2026/12/26 23:17:51.733464 [Error] [596736122] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:17:52.696 [XRAY][ERROR] [Xray] 2026/12/26 23:17:52.695813 [Error] [596736122] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:17:53.499 [XRAY][ERROR] [Xray] 2026/12/26 23:17:53.497567 [Info] [596736122] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
00:17:53.502 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=3/5 duration_ms=4044 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
00:17:55.336 [XRAY][ERROR] [Xray] 2026/12/26 23:17:55.333888 [Error] [222600496] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:17:55.794 [XRAY][ERROR] [Xray] 2026/12/26 23:17:55.794009 [Error] [222600496] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:17:56.332 [XRAY][ERROR] [Xray] 2026/12/26 23:17:56.331849 [Error] [222600496] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:17:57.116 [XRAY][ERROR] [Xray] 2026/12/26 23:17:57.115326 [Error] [222600496] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:17:58.099 [XRAY][ERROR] [Xray] 2026/12/26 23:17:58.098417 [Error] [222600496] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:17:58.901 [XRAY][ERROR] [Xray] 2026/12/26 23:17:58.900381 [Info] [222600496] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
00:17:58.906 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=4/5 duration_ms=3999 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
00:18:01.349 [XRAY][ERROR] [Xray] 2026/12/26 23:18:01.348509 [Error] [2185416536] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:18:09.377 [XRAY][ERROR] [Xray] 2026/12/26 23:18:09.358424 [Error] [2917557686] transport/internet/websocket: failed to dial to 188.114.99.0:443 > context deadline exceeded
00:18:10.159 [XRAY][ERROR] [Xray] 2026/12/26 23:18:10.159031 [Info] [2917557686] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > context deadline exceeded] > common/retry: all retry attempts failed
00:18:10.461 [XRAY][ERROR] [Xray] 2026/12/26 23:18:10.458250 [Error] [3041711916] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:18:10.909 [XRAY][ERROR] [Xray] 2026/12/26 23:18:10.909202 [Error] [3041711916] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:18:11.540 [XRAY][ERROR] [Xray] 2026/12/26 23:18:11.539360 [Error] [3041711916] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:18:12.343 [XRAY][ERROR] [Xray] 2026/12/26 23:18:12.343255 [Error] [3041711916] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:18:12.941 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=5/5 duration_ms=12028 localProxy=127.0.0.1:1825 err=java.net.SocketTimeoutException: SSL handshake timed out cause=none
00:18:13.108 [APP][ERROR] [System] Error: SocketTimeoutException: SSL handshake timed out (NativeCrypto.java:-2)
```
