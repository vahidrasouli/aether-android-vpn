# Diagnostic Session Summary

## Active Core & Session
- **Core**: `xray` (v`v26.12.22`)
- **Tunnel Chain**: `TUN (172.19.0.1) -> HEV -> Xray (127.0.0.1:1825) -> vless (ws+tls)`
- **Outbound Protocol / Transport**: `vless (ws+tls)`
- **Profile**: `Decoy222 ID 🇮🇩 | OK`
- **Build**: `v1.1.0-debug-b227` (`1.1.0-debug-b227`)
- **Device**: Android API `28` / ABI `arm64-v8a`
- **Network**: `cellular` | iface=`rmnet0` | MTU=`1400`
- **DPI Evasion Spec**: mode=`Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)` method=`swap` sni=`chatgpt.com` ttl=`10` drop=`auto` dns_redirect=`true`
- **Session Start (UTC)**: `2026-12-26T23:07:29Z`
- **Session End (UTC)**: `2026-12-26T23:08:24Z`
- **Duration**: `0m 55s`

## Aggregated Counters
| Metric | Count |
|---|---|
| `ssl-fail` | 0 |
| `no-answer` | 0 |
| `eof-step` | 0 |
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
| `172.64.155.209` | `ipopt` | `10` | `-` | `-` |

## Top Repeated Destinations
- `188.114.99.0:443` — 157x
- `172.64.155.209:443` — 14x
- `127.0.0.1:1825` — 10x
- `149.154.167.92:443` — 6x
- `1.1.1.1:443` — 5x

## Updater (Last 5)
_No UPDATER lines recorded._

## DPI_EVASION Timeline (89 events)
```text
00:07:29.085 [XRAY][DPI_EVASION] [Xray] Starting xray-core on 127.0.0.1:1825 [dpiEvasion=Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)]
00:07:29.479 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=loaded-spec epoch=0 iface=rmnet0 loaded mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=auto strict=false dns_redirect=true
00:07:29.519 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=rmnet0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
00:07:29.604 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=rmnet0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
00:07:29.647 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
00:07:29.651 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=rmnet0 cid=1 ip=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto
00:07:29.697 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
00:07:29.701 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=rmnet0 cid=2 ip=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto
00:07:29.745 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=rmnet0 swap_ms=95 settle_ms=94 settle_capped=false rtt_ms=189 pre_ms=0 post_ms=95 wmem_ms=0
00:07:29.749 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=rmnet0 fired cid=1 tcp=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=1913 swap_ms=95 settle_ms=94
00:07:29.776 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=rmnet0 swap_ms=72 settle_ms=70 settle_capped=false rtt_ms=141 pre_ms=1 post_ms=71 wmem_ms=1
00:07:29.779 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=rmnet0 fired cid=2 tcp=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=2009 swap_ms=72 settle_ms=70
00:07:30.019 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=rmnet0 first_rx_ms=315 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
00:07:30.030 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=rmnet0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
00:07:30.049 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=rmnet0 first_rx_ms=399 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
00:07:30.057 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=rmnet0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
00:07:30.129 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
00:07:30.132 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=rmnet0 cid=3 ip=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto
00:07:30.156 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
00:07:30.159 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=rmnet0 cid=4 ip=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto
00:07:30.215 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=rmnet0 swap_ms=81 settle_ms=80 settle_capped=false rtt_ms=160 pre_ms=0 post_ms=81 wmem_ms=0
00:07:30.221 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=rmnet0 fired cid=3 tcp=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=1977 swap_ms=81 settle_ms=80
00:07:30.239 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=rmnet0 swap_ms=79 settle_ms=77 settle_capped=false rtt_ms=155 pre_ms=0 post_ms=78 wmem_ms=0
00:07:30.241 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=rmnet0 fired cid=4 tcp=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=1977 swap_ms=79 settle_ms=77
00:07:30.508 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=rmnet0 first_rx_ms=374 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
00:07:30.532 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=rmnet0 first_rx_ms=371 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
00:07:30.711 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=rmnet0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
00:07:30.815 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
00:07:30.819 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=rmnet0 cid=5 ip=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto
00:07:30.842 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
00:07:30.898 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=rmnet0 swap_ms=77 settle_ms=76 settle_capped=false rtt_ms=153 pre_ms=0 post_ms=77 wmem_ms=0
00:07:30.901 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=rmnet0 fired cid=5 tcp=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=1945 swap_ms=77 settle_ms=76
00:07:31.155 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=rmnet0 first_rx_ms=334 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
00:07:31.675 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
00:07:31.736 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
00:07:32.655 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=hops-measured epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com cfg_ttl=10 measured=13 ceiling=10 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached prev_ttl=10
00:07:32.662 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=hops-measured epoch=0 iface=rmnet0 hops host=172.64.155.209 measured=13 eff_ttl=10 mark=0
00:07:32.746 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
00:07:32.798 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
00:07:33.570 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
00:07:33.998 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
00:07:34.492 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
00:07:34.720 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
00:07:34.932 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
00:07:35.638 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
00:07:35.644 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
00:07:36.544 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
00:07:36.722 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
00:07:37.632 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
00:07:37.856 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
00:07:38.350 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
00:07:38.987 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
00:07:39.596 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
00:07:39.891 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
00:07:40.017 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
00:07:40.642 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
00:07:40.911 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com count=23 suppressed=22 iface=rmnet0
00:07:40.995 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
00:07:40.998 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 cid=28 ip=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto count=23 suppressed=22 iface=rmnet0
00:07:41.072 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 swap_ms=68 settle_ms=68 settle_capped=false rtt_ms=136 pre_ms=0 post_ms=68 wmem_ms=0 count=23 suppressed=22 iface=rmnet0
00:07:41.075 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 fired cid=28 tcp=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=1913 swap_ms=68 settle_ms=68 count=23 suppressed=22 iface=rmnet0
00:07:41.295 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 first_rx_ms=291 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real count=23 suppressed=22 iface=rmnet0
00:07:41.497 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
00:07:42.011 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
00:07:42.442 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
00:07:42.555 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
00:07:43.197 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
00:07:44.115 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
00:07:45.204 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
00:07:45.235 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
00:07:45.757 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
00:07:46.441 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
00:07:47.373 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
00:07:48.435 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
00:07:50.509 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
00:07:51.013 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
00:07:51.021 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 cid=42 ip=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto count=14 suppressed=13 iface=rmnet0
00:07:51.113 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 swap_ms=92 settle_ms=92 settle_capped=false rtt_ms=185 pre_ms=0 post_ms=92 wmem_ms=0 count=14 suppressed=13 iface=rmnet0
00:07:51.117 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 fired cid=42 tcp=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=2009 swap_ms=92 settle_ms=92 count=14 suppressed=13 iface=rmnet0
00:07:51.399 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 first_rx_ms=379 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real count=14 suppressed=13 iface=rmnet0
00:07:51.608 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com count=15 suppressed=14 iface=rmnet0
00:07:51.709 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
00:07:51.785 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
00:07:52.265 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
00:07:52.574 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
00:07:52.876 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
00:07:53.659 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
00:07:53.707 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
00:07:54.763 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
```

## Errors (70)
```text
00:07:29.159 [XRAY][ERROR] [Xray] 2026/12/26 23:07:29.158610 [Warning] common/errors: The feature WebSocket transport (with ALPN http/1.1, etc.) is deprecated, not recommended for using and might be removed. Please migrate to XHTTP H2 & H3 as soon as possible.
00:07:29.162 [XRAY][ERROR] [Xray] 2026/12/26 23:07:29.158748 [Warning] common/errors: This feature "host" in "headers" is deprecated, will be removed soon and being migrated to independent "host". Please update your config(s) according to release note and documentation before removal.
00:07:29.205 [XRAY][ERROR] [Xray] 2026/12/26 23:07:29.205116 from tcp:127.0.0.1:48356 rejected  proxy/socks: failed to read request > EOF
00:07:29.208 [XRAY][ERROR] [Xray] 2026/12/26 23:07:29.205168 [Info] [3808823329] app/proxyman/inbound: connection ends > proxy/socks: failed to read request > proxy/socks: failed to read request > EOF
00:07:30.023 [XRAY][ERROR] [Xray] 2026/12/26 23:07:30.019932 [Error] [1105495775] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:07:30.053 [XRAY][ERROR] [Xray] 2026/12/26 23:07:30.050941 [Error] [696019356] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:07:30.511 [XRAY][ERROR] [Xray] 2026/12/26 23:07:30.509115 [Error] [1105495775] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:07:30.536 [XRAY][ERROR] [Xray] 2026/12/26 23:07:30.533032 [Error] [696019356] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:07:31.160 [XRAY][ERROR] [Xray] 2026/12/26 23:07:31.156790 [Error] [1105495775] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:07:31.200 [XRAY][ERROR] [Xray] 2026/12/26 23:07:31.199465 [Error] [696019356] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:07:32.038 [XRAY][ERROR] [Xray] 2026/12/26 23:07:32.037604 [Error] [1105495775] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:07:32.080 [XRAY][ERROR] [Xray] 2026/12/26 23:07:32.079840 [Error] [696019356] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:07:33.098 [XRAY][ERROR] [Xray] 2026/12/26 23:07:33.096855 [Error] [1105495775] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:07:33.207 [XRAY][ERROR] [Xray] 2026/12/26 23:07:33.206238 [Error] [696019356] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:07:33.872 [XRAY][ERROR] [Xray] 2026/12/26 23:07:33.871186 [Error] [3794698604] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:07:33.899 [XRAY][ERROR] [Xray] 2026/12/26 23:07:33.898334 [Info] [1105495775] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
00:07:34.008 [XRAY][ERROR] [Xray] 2026/12/26 23:07:34.007673 [Info] [696019356] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
00:07:34.010 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=1/3 duration_ms=4557 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
00:07:34.406 [XRAY][ERROR] [Xray] 2026/12/26 23:07:34.398815 [Error] [3794698604] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:07:34.826 [XRAY][ERROR] [Xray] 2026/12/26 23:07:34.825264 [Error] [3537992066] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:07:35.107 [XRAY][ERROR] [Xray] 2026/12/26 23:07:35.106347 [Error] [3794698604] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:07:35.280 [XRAY][ERROR] [Xray] 2026/12/26 23:07:35.279364 [Error] [3537992066] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:07:36.014 [XRAY][ERROR] [Xray] 2026/12/26 23:07:36.012951 [Error] [3794698604] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:07:36.028 [XRAY][ERROR] [Xray] 2026/12/26 23:07:36.027587 [Error] [3537992066] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:07:36.930 [XRAY][ERROR] [Xray] 2026/12/26 23:07:36.930047 [Error] [3537992066] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:07:37.068 [XRAY][ERROR] [Xray] 2026/12/26 23:07:37.067702 [Error] [3794698604] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:07:37.869 [XRAY][ERROR] [Xray] 2026/12/26 23:07:37.869013 [Info] [3794698604] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
00:07:37.961 [XRAY][ERROR] [Xray] 2026/12/26 23:07:37.961158 [Error] [3537992066] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:07:38.251 [XRAY][ERROR] [Xray] 2026/12/26 23:07:38.250346 [Error] [623849051] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:07:38.658 [XRAY][ERROR] [Xray] 2026/12/26 23:07:38.657853 [Error] [623849051] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:07:38.764 [XRAY][ERROR] [Xray] 2026/12/26 23:07:38.762706 [Info] [3537992066] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
00:07:38.767 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=2/5 duration_ms=4403 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
00:07:39.365 [XRAY][ERROR] [Xray] 2026/12/26 23:07:39.363902 [Error] [623849051] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:07:39.918 [XRAY][ERROR] [Xray] 2026/12/26 23:07:39.917370 [Error] [1786811210] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:07:40.300 [XRAY][ERROR] [Xray] 2026/12/26 23:07:40.299008 [Error] [623849051] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:07:40.335 [XRAY][ERROR] [Xray] 2026/12/26 23:07:40.335066 [Error] [1786811210] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:07:40.989 [XRAY][ERROR] [Xray] 2026/12/26 23:07:40.988304 [Error] [1786811210] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:07:41.301 [XRAY][ERROR] [Xray] 2026/12/26 23:07:41.297010 [Error] [623849051] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:07:41.842 [XRAY][ERROR] [Xray] 2026/12/26 23:07:41.841893 [Error] [1786811210] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:07:42.099 [XRAY][ERROR] [Xray] 2026/12/26 23:07:42.098772 [Info] [623849051] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
00:07:42.321 [XRAY][ERROR] [Xray] 2026/12/26 23:07:42.319774 [Error] [2785998030] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:07:42.842 [XRAY][ERROR] [Xray] 2026/12/26 23:07:42.841496 [Error] [2785998030] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:07:42.888 [XRAY][ERROR] [Xray] 2026/12/26 23:07:42.887708 [Error] [1786811210] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:07:43.604 [XRAY][ERROR] [Xray] 2026/12/26 23:07:43.602755 [Error] [2785998030] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:07:43.692 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=3/5 duration_ms=4219 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
00:07:43.696 [XRAY][ERROR] [Xray] 2026/12/26 23:07:43.688604 [Info] [1786811210] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
00:07:44.490 [XRAY][ERROR] [Xray] 2026/12/26 23:07:44.488641 [Error] [2785998030] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:07:45.521 [XRAY][ERROR] [Xray] 2026/12/26 23:07:45.520820 [Error] [2785998030] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:07:45.606 [XRAY][ERROR] [Xray] 2026/12/26 23:07:45.604480 [Error] [3892204574] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:07:46.110 [XRAY][ERROR] [Xray] 2026/12/26 23:07:46.109331 [Error] [3892204574] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:07:46.329 [XRAY][ERROR] [Xray] 2026/12/26 23:07:46.322669 [Info] [2785998030] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
00:07:46.857 [XRAY][ERROR] [Xray] 2026/12/26 23:07:46.855896 [Error] [3892204574] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:07:47.702 [XRAY][ERROR] [Xray] 2026/12/26 23:07:47.701159 [Error] [3892204574] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:07:48.846 [XRAY][ERROR] [Xray] 2026/12/26 23:07:48.844181 [Error] [3892204574] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:07:49.648 [XRAY][ERROR] [Xray] 2026/12/26 23:07:49.646287 [Info] [3892204574] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
00:07:49.651 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=4/5 duration_ms=4555 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
00:07:50.890 [XRAY][ERROR] [Xray] 2026/12/26 23:07:50.888391 [Error] [1021734315] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:07:51.407 [XRAY][ERROR] [Xray] 2026/12/26 23:07:51.402470 [Error] [1021734315] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:07:52.047 [XRAY][ERROR] [Xray] 2026/12/26 23:07:52.046274 [Error] [1021734315] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:07:52.170 [XRAY][ERROR] [Xray] 2026/12/26 23:07:52.168527 [Error] [1175195253] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:07:52.570 [XRAY][ERROR] [Xray] 2026/12/26 23:07:52.569062 [Error] [1175195253] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:07:52.965 [XRAY][ERROR] [Xray] 2026/12/26 23:07:52.964009 [Error] [1021734315] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:07:53.200 [XRAY][ERROR] [Xray] 2026/12/26 23:07:53.199329 [Error] [1175195253] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:07:53.954 [XRAY][ERROR] [Xray] 2026/12/26 23:07:53.953980 [Error] [1021734315] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:07:54.042 [XRAY][ERROR] [Xray] 2026/12/26 23:07:54.041582 [Error] [1175195253] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:07:54.756 [XRAY][ERROR] [Xray] 2026/12/26 23:07:54.755677 [Info] [1021734315] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
00:07:55.103 [XRAY][ERROR] [Xray] 2026/12/26 23:07:55.102959 [Error] [1175195253] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:07:55.906 [XRAY][ERROR] [Xray] 2026/12/26 23:07:55.905211 [Info] [1175195253] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
00:07:55.910 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=5/5 duration_ms=4249 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
00:07:56.069 [APP][ERROR] [System] Error: SSLHandshakeException: Connection closed by peer (NativeCrypto.java:-2)
```
