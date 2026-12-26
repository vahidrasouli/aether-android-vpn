# Diagnostic Session Summary

## Active Core & Session
- **Core**: `xray` (v`v26.12.22`)
- **Tunnel Chain**: `TUN (172.19.0.1) -> HEV -> Xray (127.0.0.1:1825) -> vless (ws+tls)`
- **Outbound Protocol / Transport**: `vless (ws+tls)`
- **Profile**: `Decoy222 ID 🇮🇩 | OK`
- **Build**: `v1.1.0-debug-b227` (`1.1.0-debug-b227`)
- **Device**: Android API `28` / ABI `arm64-v8a`
- **Network**: `cellular` | iface=`rmnet0` | MTU=`1400`
- **DPI Evasion Spec**: mode=`Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)` method=`swap` sni=`chatgpt.com` ttl=`10` drop=`ttl` dns_redirect=`true`
- **Session Start (UTC)**: `2026-12-26T23:13:19Z`
- **Session End (UTC)**: `2026-12-26T23:14:05Z`
- **Duration**: `0m 45s`

## Aggregated Counters
| Metric | Count |
|---|---|
| `ssl-fail` | 1 |
| `no-answer` | 6 |
| `eof-step` | 0 |
| `eof-reset` | 0 |
| `settle-cap` | 8 |
| `fallback-drop` | 0 |
| `eof_cooldown` | 0 |
| `reached` | 0 |
| `fallback-plain` | 0 |
| `churn` | 0 |
| `redirects_10s (peak)` | 15 |

## Per-Host End-of-Session State
| Host | Drop | eff_ttl | ttl_fails | ipopt_fails |
|---|---|---|---|---|
| `104.18.32.47` | `ttl` | `10` | `1` | `0` |
| `172.64.155.209` | `ttl` | `10` | `-` | `-` |

## Top Repeated Destinations
- `188.114.99.0:443` — 160x
- `104.18.32.47:443` — 19x
- `127.0.0.1:1825` — 10x
- `149.154.167.92:5222` — 8x
- `1.1.1.1:443` — 5x

## Updater (Last 5)
_No UPDATER lines recorded._

## DPI_EVASION Timeline (101 events)
```text
00:13:19.381 [XRAY][DPI_EVASION] [Xray] Starting xray-core on 127.0.0.1:1825 [dpiEvasion=Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)]
00:13:19.856 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=loaded-spec epoch=0 iface=rmnet0 loaded mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl strict=false dns_redirect=true
00:13:19.910 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=rmnet0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
00:13:20.003 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=0 ceiling=10 cached_ttl=0 eof_fails=0 final_eff_ttl=10 src=init
00:13:20.006 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=rmnet0 cid=1 ip=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=ttl
00:13:20.047 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=rmnet0 swap_ms=36 settle_ms=34 settle_capped=false rtt_ms=136 pre_ms=1 post_ms=34 wmem_ms=1
00:13:20.053 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=rmnet0 fired cid=1 tcp=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl path=memfd+ttl real_bytes=1977 swap_ms=36 settle_ms=34
00:13:20.104 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=rmnet0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
00:13:20.193 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=0 ceiling=10 cached_ttl=0 eof_fails=0 final_eff_ttl=10 src=init
00:13:20.195 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=rmnet0 cid=2 ip=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=ttl
00:13:20.239 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=rmnet0 swap_ms=44 settle_ms=43 settle_capped=false rtt_ms=174 pre_ms=0 post_ms=44 wmem_ms=0
00:13:20.242 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=rmnet0 fired cid=2 tcp=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl path=memfd+ttl real_bytes=1977 swap_ms=44 settle_ms=43
00:13:20.278 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=rmnet0 first_rx_ms=267 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
00:13:20.431 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=rmnet0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
00:13:20.532 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=0 ceiling=10 cached_ttl=0 eof_fails=0 final_eff_ttl=10 src=init
00:13:20.536 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=rmnet0 cid=3 ip=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=ttl
00:13:20.573 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=rmnet0 swap_ms=37 settle_ms=36 settle_capped=false rtt_ms=147 pre_ms=0 post_ms=37 wmem_ms=0
00:13:20.575 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=rmnet0 fired cid=3 tcp=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl path=memfd+ttl real_bytes=1945 swap_ms=37 settle_ms=36
00:13:20.633 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=rmnet0 first_rx_ms=436 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
00:13:20.728 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=rmnet0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
00:13:20.819 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=0 ceiling=10 cached_ttl=0 eof_fails=0 final_eff_ttl=10 src=init
00:13:20.821 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=rmnet0 cid=4 ip=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=ttl
00:13:20.850 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=rmnet0 first_rx_ms=314 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
00:13:20.865 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=rmnet0 swap_ms=42 settle_ms=41 settle_capped=false rtt_ms=165 pre_ms=0 post_ms=42 wmem_ms=0
00:13:20.867 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=rmnet0 fired cid=4 tcp=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl path=memfd+ttl real_bytes=1913 swap_ms=42 settle_ms=41
00:13:21.141 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=rmnet0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
00:13:21.197 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=rmnet0 first_rx_ms=374 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
00:13:21.254 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=0 ceiling=10 cached_ttl=0 eof_fails=0 final_eff_ttl=10 src=init
00:13:21.256 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=rmnet0 cid=5 ip=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=ttl
00:13:21.293 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=rmnet0 swap_ms=33 settle_ms=33 settle_capped=false rtt_ms=172 pre_ms=0 post_ms=33 wmem_ms=0
00:13:21.296 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=rmnet0 fired cid=5 tcp=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl path=memfd+ttl real_bytes=1977 swap_ms=33 settle_ms=33
00:13:21.508 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=0 ceiling=10 cached_ttl=0 eof_fails=0 final_eff_ttl=10 src=init
00:13:21.516 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=rmnet0 first_rx_ms=257 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
00:13:22.023 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=0 ceiling=10 cached_ttl=0 eof_fails=0 final_eff_ttl=10 src=init
00:13:22.320 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=0 ceiling=10 cached_ttl=0 eof_fails=0 final_eff_ttl=10 src=init
00:13:23.379 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=0 ceiling=10 cached_ttl=0 eof_fails=0 final_eff_ttl=10 src=init
00:13:23.889 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=0 ceiling=10 cached_ttl=0 eof_fails=0 final_eff_ttl=10 src=init
00:13:24.243 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=0 ceiling=10 cached_ttl=0 eof_fails=0 final_eff_ttl=10 src=init
00:13:24.856 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=0 ceiling=10 cached_ttl=0 eof_fails=0 final_eff_ttl=10 src=init
00:13:25.046 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=no-answer epoch=0 iface=rmnet0 no-answer tcp=104.18.32.47:443 sni=chatgpt.com drop=ttl ttl=10 window=3s
00:13:25.667 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=0 ceiling=10 cached_ttl=0 eof_fails=0 final_eff_ttl=10 src=init
00:13:26.667 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=0 ceiling=10 cached_ttl=0 eof_fails=0 final_eff_ttl=10 src=init
00:13:29.975 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=0 ceiling=10 cached_ttl=0 eof_fails=0 final_eff_ttl=10 src=init
00:13:30.377 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=0 ceiling=10 cached_ttl=0 eof_fails=0 final_eff_ttl=10 src=init
00:13:30.982 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=0 ceiling=10 cached_ttl=0 eof_fails=0 final_eff_ttl=10 src=init
00:13:31.675 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=13 suppressed=12 iface=rmnet0
00:13:31.779 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=0 ceiling=10 cached_ttl=0 eof_fails=0 final_eff_ttl=10 src=init
00:13:31.784 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 cid=18 ip=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=ttl count=13 suppressed=12 iface=rmnet0
00:13:31.810 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 swap_ms=11 settle_ms=10 settle_capped=false rtt_ms=162 pre_ms=0 post_ms=11 wmem_ms=0 count=13 suppressed=12 iface=rmnet0
00:13:31.813 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 fired cid=18 tcp=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl path=memfd+ttl real_bytes=2009 swap_ms=11 settle_ms=10 count=13 suppressed=12 iface=rmnet0
00:13:31.942 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=0 ceiling=10 cached_ttl=0 eof_fails=0 final_eff_ttl=10 src=init
00:13:32.053 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 first_rx_ms=255 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real count=12 suppressed=11 iface=rmnet0
00:13:32.325 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=0 ceiling=10 cached_ttl=0 eof_fails=0 final_eff_ttl=10 src=init
00:13:32.542 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=0 ceiling=10 cached_ttl=0 eof_fails=0 final_eff_ttl=10 src=init
00:13:32.587 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=0 ceiling=10 cached_ttl=0 eof_fails=0 final_eff_ttl=10 src=init
00:13:32.761 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=0 ceiling=10 cached_ttl=0 eof_fails=0 final_eff_ttl=10 src=init
00:13:32.878 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=0 ceiling=10 cached_ttl=0 eof_fails=0 final_eff_ttl=10 src=init
00:13:32.932 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=0 ceiling=10 cached_ttl=0 eof_fails=0 final_eff_ttl=10 src=init
00:13:33.521 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=0 ceiling=10 cached_ttl=0 eof_fails=0 final_eff_ttl=10 src=init
00:13:33.651 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=0 ceiling=10 cached_ttl=0 eof_fails=0 final_eff_ttl=10 src=init
00:13:34.348 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=0 ceiling=10 cached_ttl=0 eof_fails=0 final_eff_ttl=10 src=init
00:13:34.706 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=0 ceiling=10 cached_ttl=0 eof_fails=0 final_eff_ttl=10 src=init
00:13:35.306 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=0 ceiling=10 cached_ttl=0 eof_fails=0 final_eff_ttl=10 src=init
00:13:35.605 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=no-answer epoch=0 iface=rmnet0 no-answer tcp=104.18.32.47:443 sni=chatgpt.com drop=ttl ttl=10 window=3s
00:13:37.222 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=0 ceiling=10 cached_ttl=0 eof_fails=0 final_eff_ttl=10 src=init
00:13:37.653 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=0 ceiling=10 cached_ttl=0 eof_fails=0 final_eff_ttl=10 src=init
00:13:38.268 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=0 ceiling=10 cached_ttl=0 eof_fails=0 final_eff_ttl=10 src=init
00:13:39.112 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=0 ceiling=10 cached_ttl=0 eof_fails=0 final_eff_ttl=10 src=init
00:13:40.066 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=0 ceiling=10 cached_ttl=0 eof_fails=0 final_eff_ttl=10 src=init
00:13:40.132 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=0 ceiling=10 cached_ttl=0 eof_fails=0 final_eff_ttl=10 src=init
00:13:40.513 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=0 ceiling=10 cached_ttl=0 eof_fails=0 final_eff_ttl=10 src=init
00:13:41.120 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=0 ceiling=10 cached_ttl=0 eof_fails=0 final_eff_ttl=10 src=init
00:13:41.769 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=21 suppressed=20 iface=rmnet0
00:13:41.877 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=0 ceiling=10 cached_ttl=0 eof_fails=0 final_eff_ttl=10 src=init
00:13:41.880 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 cid=39 ip=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=ttl count=21 suppressed=20 iface=rmnet0
00:13:41.896 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 swap_ms=12 settle_ms=11 settle_capped=false rtt_ms=167 pre_ms=0 post_ms=12 wmem_ms=0 count=21 suppressed=20 iface=rmnet0
00:13:41.900 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 fired cid=39 tcp=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl path=memfd+ttl real_bytes=1945 swap_ms=12 settle_ms=11 count=21 suppressed=20 iface=rmnet0
00:13:42.143 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 first_rx_ms=260 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real count=20 suppressed=19 iface=rmnet0
00:13:42.715 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=0 ceiling=10 cached_ttl=0 eof_fails=0 final_eff_ttl=10 src=init
00:13:42.888 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=0 ceiling=10 cached_ttl=0 eof_fails=0 final_eff_ttl=10 src=init
00:13:43.160 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=0 ceiling=10 cached_ttl=0 eof_fails=0 final_eff_ttl=10 src=init
00:13:43.748 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=0 ceiling=10 cached_ttl=0 eof_fails=0 final_eff_ttl=10 src=init
00:13:44.580 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=0 ceiling=10 cached_ttl=0 eof_fails=0 final_eff_ttl=10 src=init
00:13:45.003 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=0 ceiling=10 cached_ttl=0 eof_fails=0 final_eff_ttl=10 src=init
00:13:45.437 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=0 ceiling=10 cached_ttl=0 eof_fails=0 final_eff_ttl=10 src=init
00:13:45.573 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=0 ceiling=10 cached_ttl=0 eof_fails=0 final_eff_ttl=10 src=init
00:13:48.154 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=0 ceiling=10 cached_ttl=0 eof_fails=0 final_eff_ttl=10 src=init
00:13:48.455 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=no-answer epoch=0 iface=rmnet0 no-answer tcp=104.18.32.47:443 sni=chatgpt.com drop=ttl ttl=10 window=3s
00:13:48.529 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=0 ceiling=10 cached_ttl=0 eof_fails=0 final_eff_ttl=10 src=init
00:13:48.821 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=0 ceiling=10 cached_ttl=0 eof_fails=0 final_eff_ttl=10 src=init
00:13:49.208 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=0 ceiling=10 cached_ttl=0 eof_fails=0 final_eff_ttl=10 src=init
00:13:51.547 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=no-answer epoch=0 iface=rmnet0 no-answer tcp=104.18.32.47:443 sni=chatgpt.com drop=ttl ttl=10 window=3s
00:13:52.030 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=rmnet0 net_type=cellular conn_id=7 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com decoy_sni=chatgpt.com path=memfd+ttl eff_ttl=10 hops=0 swap_ms=18 settle_ms=18 rx_bytes=0 rst=false match=none err_class=eof rtt_ms=153 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=1 ipopt_fails=0 eof_fails=0 redirects_10s=15 reason=eof
00:13:52.040 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=7 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=0 tx_bytes=2009 rx_bytes=0 duration_ms=30006 stage=no_answer_close err=io.EOF
00:13:52.226 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=no-answer epoch=0 iface=rmnet0 no-answer tcp=104.18.32.47:443 sni=chatgpt.com drop=ttl ttl=10 window=3s
00:13:52.642 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com count=13 suppressed=12 iface=rmnet0
00:13:52.741 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=0 ceiling=10 cached_ttl=0 eof_fails=0 final_eff_ttl=10 src=init
00:13:52.745 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 cid=52 ip=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=ttl count=13 suppressed=12 iface=rmnet0
00:13:52.791 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 swap_ms=40 settle_ms=40 settle_capped=false rtt_ms=162 pre_ms=0 post_ms=40 wmem_ms=0 count=13 suppressed=12 iface=rmnet0
00:13:52.795 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 fired cid=52 tcp=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl path=memfd+ttl real_bytes=1945 swap_ms=40 settle_ms=40 count=13 suppressed=12 iface=rmnet0
00:13:53.021 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 first_rx_ms=271 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real count=10 suppressed=9 iface=rmnet0
```

## Errors (67)
```text
00:13:19.461 [XRAY][ERROR] [Xray] 2026/12/26 23:13:19.461061 [Warning] common/errors: The feature WebSocket transport (with ALPN http/1.1, etc.) is deprecated, not recommended for using and might be removed. Please migrate to XHTTP H2 & H3 as soon as possible.
00:13:19.463 [XRAY][ERROR] [Xray] 2026/12/26 23:13:19.462236 [Warning] common/errors: This feature "host" in "headers" is deprecated, will be removed soon and being migrated to independent "host". Please update your config(s) according to release note and documentation before removal.
00:13:19.509 [XRAY][ERROR] [Xray] 2026/12/26 23:13:19.508585 from tcp:127.0.0.1:48704 rejected  proxy/socks: failed to read request > EOF
00:13:19.512 [XRAY][ERROR] [Xray] 2026/12/26 23:13:19.508684 [Info] [3378608248] app/proxyman/inbound: connection ends > proxy/socks: failed to read request > proxy/socks: failed to read request > EOF
00:13:20.434 [XRAY][ERROR] [Xray] 2026/12/26 23:13:20.431633 [Error] [3127041971] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:13:20.709 [XRAY][ERROR] [Xray] 2026/12/26 23:13:20.705777 [Error] [2045583705] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:13:20.937 [XRAY][ERROR] [Xray] 2026/12/26 23:13:20.936633 [Error] [3127041971] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:13:21.199 [XRAY][ERROR] [Xray] 2026/12/26 23:13:21.198866 [Error] [2045583705] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:13:21.518 [XRAY][ERROR] [Xray] 2026/12/26 23:13:21.517907 [Error] [3127041971] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:13:21.797 [XRAY][ERROR] [Xray] 2026/12/26 23:13:21.796207 [Error] [2045583705] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:13:22.647 [XRAY][ERROR] [Xray] 2026/12/26 23:13:22.646647 [Error] [2045583705] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:13:23.719 [XRAY][ERROR] [Xray] 2026/12/26 23:13:23.718371 [Error] [2045583705] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:13:24.138 [XRAY][ERROR] [Xray] 2026/12/26 23:13:24.137285 [Error] [2997854953] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:13:24.521 [XRAY][ERROR] [Xray] 2026/12/26 23:13:24.519543 [Info] [2045583705] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
00:13:24.532 [XRAY][ERROR] [Xray] 2026/12/26 23:13:24.531299 [Error] [2997854953] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:13:25.149 [XRAY][ERROR] [Xray] 2026/12/26 23:13:25.149118 [Error] [2997854953] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:13:25.947 [XRAY][ERROR] [Xray] 2026/12/26 23:13:25.946638 [Error] [2997854953] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:13:26.962 [XRAY][ERROR] [Xray] 2026/12/26 23:13:26.961725 [Error] [2997854953] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:13:27.765 [XRAY][ERROR] [Xray] 2026/12/26 23:13:27.764176 [Info] [2997854953] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
00:13:30.265 [XRAY][ERROR] [Xray] 2026/12/26 23:13:30.264247 [Error] [1711623816] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:13:30.671 [XRAY][ERROR] [Xray] 2026/12/26 23:13:30.670740 [Error] [1711623816] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:13:31.268 [XRAY][ERROR] [Xray] 2026/12/26 23:13:31.267789 [Error] [1711623816] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:13:31.821 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=1/3 duration_ms=12023 localProxy=127.0.0.1:1825 err=java.net.SocketTimeoutException: SSL handshake timed out cause=none
00:13:32.057 [XRAY][ERROR] [Xray] 2026/12/26 23:13:32.055355 [Error] [1711623816] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:13:32.232 [XRAY][ERROR] [Xray] 2026/12/26 23:13:32.231296 [Error] [573359778] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:13:32.560 [XRAY][ERROR] [Xray] 2026/12/26 23:13:32.560279 [Error] [573359778] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:13:32.823 [XRAY][ERROR] [Xray] 2026/12/26 23:13:32.822871 [Error] [499201483] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:13:33.050 [XRAY][ERROR] [Xray] 2026/12/26 23:13:33.049929 [Error] [1711623816] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:13:33.145 [XRAY][ERROR] [Xray] 2026/12/26 23:13:33.144385 [Error] [573359778] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:13:33.224 [XRAY][ERROR] [Xray] 2026/12/26 23:13:33.223356 [Error] [499201483] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:13:33.840 [XRAY][ERROR] [Xray] 2026/12/26 23:13:33.838512 [Error] [499201483] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:13:33.853 [XRAY][ERROR] [Xray] 2026/12/26 23:13:33.851167 [Info] [1711623816] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
00:13:33.989 [XRAY][ERROR] [Xray] 2026/12/26 23:13:33.988455 [Error] [573359778] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:13:34.613 [XRAY][ERROR] [Xray] 2026/12/26 23:13:34.612910 [Error] [499201483] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:13:35.008 [XRAY][ERROR] [Xray] 2026/12/26 23:13:35.007481 [Error] [573359778] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:13:35.563 [XRAY][ERROR] [Xray] 2026/12/26 23:13:35.561885 [Error] [499201483] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:13:35.810 [XRAY][ERROR] [Xray] 2026/12/26 23:13:35.809034 [Info] [573359778] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
00:13:36.364 [XRAY][ERROR] [Xray] 2026/12/26 23:13:36.363338 [Info] [499201483] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
00:13:36.368 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=2/3 duration_ms=3943 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
00:13:37.516 [XRAY][ERROR] [Xray] 2026/12/26 23:13:37.515146 [Error] [3143496622] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:13:37.951 [XRAY][ERROR] [Xray] 2026/12/26 23:13:37.950825 [Error] [3143496622] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:13:38.587 [XRAY][ERROR] [Xray] 2026/12/26 23:13:38.586139 [Error] [3143496622] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:13:39.436 [XRAY][ERROR] [Xray] 2026/12/26 23:13:39.435927 [Error] [3143496622] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:13:40.385 [XRAY][ERROR] [Xray] 2026/12/26 23:13:40.384176 [Error] [3143496622] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:13:40.393 [XRAY][ERROR] [Xray] 2026/12/26 23:13:40.391863 [Error] [2664034375] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:13:40.824 [XRAY][ERROR] [Xray] 2026/12/26 23:13:40.823976 [Error] [2664034375] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:13:41.186 [XRAY][ERROR] [Xray] 2026/12/26 23:13:41.185887 [Info] [3143496622] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
00:13:41.188 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=3/5 duration_ms=4115 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
00:13:41.364 [XRAY][ERROR] [Xray] 2026/12/26 23:13:41.363235 [Error] [2664034375] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:13:42.150 [XRAY][ERROR] [Xray] 2026/12/26 23:13:42.146390 [Error] [2664034375] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:13:43.046 [XRAY][ERROR] [Xray] 2026/12/26 23:13:43.045473 [Error] [363882042] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:13:43.188 [XRAY][ERROR] [Xray] 2026/12/26 23:13:43.187996 [Error] [2664034375] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:13:43.436 [XRAY][ERROR] [Xray] 2026/12/26 23:13:43.435507 [Error] [363882042] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:13:43.990 [XRAY][ERROR] [Xray] 2026/12/26 23:13:43.989459 [Info] [2664034375] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
00:13:44.066 [XRAY][ERROR] [Xray] 2026/12/26 23:13:44.065231 [Error] [363882042] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:13:44.839 [XRAY][ERROR] [Xray] 2026/12/26 23:13:44.837246 [Error] [363882042] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:13:45.344 [XRAY][ERROR] [Xray] 2026/12/26 23:13:45.342788 [Error] [1583513546] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:13:45.877 [XRAY][ERROR] [Xray] 2026/12/26 23:13:45.876316 [Error] [363882042] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:13:46.684 [XRAY][ERROR] [Xray] 2026/12/26 23:13:46.678489 [Info] [363882042] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
00:13:46.689 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=4/5 duration_ms=4096 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
00:13:48.425 [XRAY][ERROR] [Xray] 2026/12/26 23:13:48.424858 [Error] [3557246221] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:13:49.097 [XRAY][ERROR] [Xray] 2026/12/26 23:13:49.096792 [Error] [2171395652] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:13:52.048 [XRAY][ERROR] [Xray] 2026/12/26 23:13:52.030812 [Error] [3127041971] transport/internet/websocket: failed to dial to 188.114.99.0:443 > context deadline exceeded
00:13:53.025 [XRAY][ERROR] [Xray] 2026/12/26 23:13:53.023774 [Error] [3127041971] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:13:53.827 [XRAY][ERROR] [Xray] 2026/12/26 23:13:53.825046 [Info] [3127041971] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > context deadline exceeded transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
00:14:00.726 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=5/5 duration_ms=12030 localProxy=127.0.0.1:1825 err=java.net.SocketTimeoutException: SSL handshake timed out cause=none
00:14:00.891 [APP][ERROR] [System] Error: SocketTimeoutException: SSL handshake timed out (NativeCrypto.java:-2)
```
