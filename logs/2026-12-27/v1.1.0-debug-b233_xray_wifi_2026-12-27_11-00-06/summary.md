# Diagnostic Session Summary

## Active Core & Session
- **Core**: `xray` (v`v26.12.22`)
- **Tunnel Chain**: `TUN (172.19.0.1) -> HEV -> Xray (127.0.0.1:1825) -> vless (ws+tls)`
- **Outbound Protocol / Transport**: `vless (ws+tls)`
- **Profile**: `Decoy222 ID 🇮🇩 | OK`
- **Build**: `v1.1.0-debug-b233` (`1.1.0-debug-b233`)
- **Device**: Android API `28` / ABI `arm64-v8a`
- **Network**: `wifi` | iface=`wlan0` | MTU=`1500`
- **DPI Evasion Spec**: mode=`Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)` method=`swap` sni=`chatgpt.com` ttl=`10` drop=`auto` dns_redirect=`true`
- **Session Start (UTC)**: `2026-12-27T10:58:37Z`
- **Session End (UTC)**: `2026-12-27T11:00:05Z`
- **Duration**: `1m 28s`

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
- `188.114.99.0:443` — 294x
- `172.64.155.209:443` — 14x
- `127.0.0.1:1825` — 10x
- `1.1.1.1:443` — 5x

## Updater (Last 5)
```text
11:58:37.629 [APP][UPDATER] [Updater] App updated to v1.1.0-debug-b233; relaunching MainActivity
```

## DPI_EVASION Timeline (135 events)
```text
11:59:28.344 [XRAY][DPI_EVASION] [Xray] Starting xray-core on 127.0.0.1:1825 [dpiEvasion=Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)] [iface=rmnet0 netType=cellular epoch=1]
11:59:29.320 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=loaded-spec epoch=0 iface=rmnet0 loaded mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=auto strict=false dns_redirect=true
11:59:29.435 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=rmnet0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
11:59:29.441 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=rmnet0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
11:59:29.445 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=rmnet0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
11:59:29.450 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=rmnet0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
11:59:29.548 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:29.553 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=rmnet0 cid=1 ip=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto
11:59:29.556 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:29.565 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=rmnet0 cid=2 ip=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto
11:59:29.571 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:29.582 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=rmnet0 cid=3 ip=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto
11:59:29.592 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:29.595 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=rmnet0 cid=4 ip=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto
11:59:29.641 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=rmnet0 swap_ms=71 settle_ms=70 settle_capped=false rtt_ms=141 pre_ms=0 post_ms=71 wmem_ms=0
11:59:29.644 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=rmnet0 fired cid=4 tcp=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=1913 swap_ms=71 settle_ms=70
11:59:29.647 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=rmnet0 swap_ms=72 settle_ms=71 settle_capped=false rtt_ms=143 pre_ms=0 post_ms=72 wmem_ms=0
11:59:29.650 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=rmnet0 fired cid=1 tcp=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=2009 swap_ms=72 settle_ms=71
11:59:29.656 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=rmnet0 swap_ms=85 settle_ms=84 settle_capped=false rtt_ms=168 pre_ms=0 post_ms=84 wmem_ms=0
11:59:29.659 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=rmnet0 fired cid=2 tcp=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=1977 swap_ms=85 settle_ms=84
11:59:29.664 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=rmnet0 swap_ms=84 settle_ms=83 settle_capped=false rtt_ms=167 pre_ms=0 post_ms=84 wmem_ms=0
11:59:29.666 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=rmnet0 fired cid=3 tcp=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=1977 swap_ms=84 settle_ms=83
11:59:29.870 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=rmnet0 first_rx_ms=300 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
11:59:29.875 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=rmnet0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
11:59:29.891 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=rmnet0 first_rx_ms=314 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
11:59:29.895 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=rmnet0 first_rx_ms=313 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
11:59:29.913 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=rmnet0 first_rx_ms=317 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
11:59:29.971 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:29.976 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=rmnet0 cid=5 ip=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto
11:59:30.051 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=rmnet0 swap_ms=74 settle_ms=73 settle_capped=false rtt_ms=147 pre_ms=0 post_ms=74 wmem_ms=0
11:59:30.056 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=rmnet0 fired cid=5 tcp=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=2009 swap_ms=74 settle_ms=73
11:59:30.066 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:30.072 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:30.077 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:30.283 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=rmnet0 first_rx_ms=305 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
11:59:30.588 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:30.749 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:30.755 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:30.760 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:31.396 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:31.581 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:31.585 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:31.588 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:32.428 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:32.610 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:32.617 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:32.623 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:33.787 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:33.925 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:34.199 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:34.267 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:34.271 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:34.357 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:34.651 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:34.680 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:34.891 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:35.011 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:35.340 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:35.346 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:35.837 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:36.156 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:36.228 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:36.860 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:36.974 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:37.184 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:37.281 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:37.990 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:38.141 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:38.559 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:39.227 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:39.260 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:39.278 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:39.674 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:39.679 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:39.963 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com count=43 suppressed=42 iface=rmnet0
11:59:39.980 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=hops-measured epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com cfg_ttl=10 measured=14 ceiling=10 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached prev_ttl=10
11:59:39.987 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=hops-measured epoch=0 iface=rmnet0 hops host=172.64.155.209 measured=14 eff_ttl=10 mark=0
11:59:40.052 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:40.070 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 cid=48 ip=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto count=43 suppressed=42 iface=rmnet0
11:59:40.132 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 swap_ms=72 settle_ms=72 settle_capped=false rtt_ms=144 pre_ms=0 post_ms=72 wmem_ms=0 count=43 suppressed=42 iface=rmnet0
11:59:40.137 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 fired cid=48 tcp=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=1913 swap_ms=72 settle_ms=72 count=43 suppressed=42 iface=rmnet0
11:59:40.284 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:40.292 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:40.366 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 first_rx_ms=306 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real count=43 suppressed=42 iface=rmnet0
11:59:41.069 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:41.113 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:41.119 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:42.212 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:42.222 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:42.382 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:42.868 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:43.476 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:43.607 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:44.031 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:44.287 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:44.444 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:44.686 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:44.868 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:44.920 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:45.311 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:45.405 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:45.485 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:45.509 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:46.080 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:46.314 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:46.527 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:46.590 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:46.870 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:47.019 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:47.322 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:47.640 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:47.807 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:47.891 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:48.234 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:48.482 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:48.847 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:49.492 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:49.666 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:50.599 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com count=37 suppressed=36 iface=rmnet0
11:59:50.690 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:50.694 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 cid=85 ip=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto count=37 suppressed=36 iface=rmnet0
11:59:50.772 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 swap_ms=72 settle_ms=71 settle_capped=false rtt_ms=142 pre_ms=0 post_ms=72 wmem_ms=0 count=37 suppressed=36 iface=rmnet0
11:59:50.778 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 fired cid=85 tcp=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=1977 swap_ms=72 settle_ms=71 count=37 suppressed=36 iface=rmnet0
11:59:50.853 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:51.019 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 first_rx_ms=321 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real count=37 suppressed=36 iface=rmnet0
11:59:51.159 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:51.266 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:51.596 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:51.881 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:52.246 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:52.704 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:53.075 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:53.715 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:54.120 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:59:54.969 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
```

## Errors (124)
```text
11:59:37.178 [XRAY][ERROR] [Xray] 2026/12/27 10:59:37.176603 [Error] [983694788] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:37.294 [XRAY][ERROR] [Xray] 2026/12/27 10:59:37.294089 [Error] [4126551674] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:37.497 [XRAY][ERROR] [Xray] 2026/12/27 10:59:37.496523 [Error] [12809100] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:37.641 [XRAY][ERROR] [Xray] 2026/12/27 10:59:37.641052 [Error] [1772915621] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:37.979 [XRAY][ERROR] [Xray] 2026/12/27 10:59:37.978212 [Info] [983694788] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
11:59:38.298 [XRAY][ERROR] [Xray] 2026/12/27 10:59:38.297164 [Info] [12809100] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
11:59:38.308 [XRAY][ERROR] [Xray] 2026/12/27 10:59:38.302593 [Error] [4126551674] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:38.443 [XRAY][ERROR] [Xray] 2026/12/27 10:59:38.442810 [Info] [1772915621] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
11:59:38.449 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=2/5 duration_ms=4364 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
11:59:38.461 [XRAY][ERROR] [Xray] 2026/12/27 10:59:38.457655 [Error] [913404467] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:38.925 [XRAY][ERROR] [Xray] 2026/12/27 10:59:38.924201 [Error] [913404467] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:39.104 [XRAY][ERROR] [Xray] 2026/12/27 10:59:39.103286 [Info] [4126551674] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
11:59:39.555 [XRAY][ERROR] [Xray] 2026/12/27 10:59:39.553950 [Error] [913404467] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:39.574 [XRAY][ERROR] [Xray] 2026/12/27 10:59:39.572421 [Error] [3405769654] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:39.599 [XRAY][ERROR] [Xray] 2026/12/27 10:59:39.578614 [Error] [3938742190] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:39.993 [XRAY][ERROR] [Xray] 2026/12/27 10:59:39.980418 [Error] [3938742190] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:39.997 [XRAY][ERROR] [Xray] 2026/12/27 10:59:39.986976 [Error] [3405769654] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:40.373 [XRAY][ERROR] [Xray] 2026/12/27 10:59:40.369206 [Error] [913404467] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:40.618 [XRAY][ERROR] [Xray] 2026/12/27 10:59:40.617631 [Error] [3938742190] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:40.624 [XRAY][ERROR] [Xray] 2026/12/27 10:59:40.620431 [Error] [3405769654] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:41.392 [XRAY][ERROR] [Xray] 2026/12/27 10:59:41.391083 [Error] [913404467] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:41.478 [XRAY][ERROR] [Xray] 2026/12/27 10:59:41.477590 [Error] [3938742190] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:41.484 [XRAY][ERROR] [Xray] 2026/12/27 10:59:41.480615 [Error] [3405769654] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:42.193 [XRAY][ERROR] [Xray] 2026/12/27 10:59:42.192251 [Info] [913404467] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
11:59:42.576 [XRAY][ERROR] [Xray] 2026/12/27 10:59:42.575530 [Error] [3938742190] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:42.595 [XRAY][ERROR] [Xray] 2026/12/27 10:59:42.594081 [Error] [3405769654] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:42.770 [XRAY][ERROR] [Xray] 2026/12/27 10:59:42.769187 [Error] [2189250463] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:43.177 [XRAY][ERROR] [Xray] 2026/12/27 10:59:43.176174 [Error] [2189250463] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:43.378 [XRAY][ERROR] [Xray] 2026/12/27 10:59:43.376536 [Info] [3938742190] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
11:59:43.399 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=3/5 duration_ms=4245 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
11:59:43.403 [XRAY][ERROR] [Xray] 2026/12/27 10:59:43.395901 [Info] [3405769654] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
11:59:43.791 [XRAY][ERROR] [Xray] 2026/12/27 10:59:43.790284 [Error] [2189250463] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:43.908 [XRAY][ERROR] [Xray] 2026/12/27 10:59:43.906631 [Error] [2999719003] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:44.379 [XRAY][ERROR] [Xray] 2026/12/27 10:59:44.378257 [Error] [2999719003] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:44.610 [XRAY][ERROR] [Xray] 2026/12/27 10:59:44.609098 [Error] [2189250463] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:44.768 [XRAY][ERROR] [Xray] 2026/12/27 10:59:44.767086 [Error] [4134042871] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:45.014 [XRAY][ERROR] [Xray] 2026/12/27 10:59:45.013600 [Error] [2999719003] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:45.187 [XRAY][ERROR] [Xray] 2026/12/27 10:59:45.186425 [Error] [4134042871] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:45.254 [XRAY][ERROR] [Xray] 2026/12/27 10:59:45.253542 [Error] [237864858] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:45.638 [XRAY][ERROR] [Xray] 2026/12/27 10:59:45.637912 [Error] [2189250463] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:45.779 [XRAY][ERROR] [Xray] 2026/12/27 10:59:45.778845 [Error] [237864858] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:45.818 [XRAY][ERROR] [Xray] 2026/12/27 10:59:45.817729 [Error] [4134042871] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:45.823 [XRAY][ERROR] [Xray] 2026/12/27 10:59:45.817852 [Error] [2999719003] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:46.375 [XRAY][ERROR] [Xray] 2026/12/27 10:59:46.375200 [Error] [237864858] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:46.440 [XRAY][ERROR] [Xray] 2026/12/27 10:59:46.439085 [Info] [2189250463] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
11:59:46.629 [XRAY][ERROR] [Xray] 2026/12/27 10:59:46.628858 [Error] [4134042871] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:46.851 [XRAY][ERROR] [Xray] 2026/12/27 10:59:46.849886 [Error] [2999719003] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:46.920 [XRAY][ERROR] [Xray] 2026/12/27 10:59:46.919622 [Error] [394056783] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:47.193 [XRAY][ERROR] [Xray] 2026/12/27 10:59:47.192802 [Error] [237864858] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:47.329 [XRAY][ERROR] [Xray] 2026/12/27 10:59:47.328935 [Error] [394056783] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:47.633 [XRAY][ERROR] [Xray] 2026/12/27 10:59:47.632246 [Error] [4134042871] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:47.652 [XRAY][ERROR] [Xray] 2026/12/27 10:59:47.651323 [Info] [2999719003] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
11:59:47.985 [XRAY][ERROR] [Xray] 2026/12/27 10:59:47.985061 [Error] [394056783] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:48.138 [XRAY][ERROR] [Xray] 2026/12/27 10:59:48.136376 [Error] [3818243755] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:48.226 [XRAY][ERROR] [Xray] 2026/12/27 10:59:48.225486 [Error] [237864858] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:48.436 [XRAY][ERROR] [Xray] 2026/12/27 10:59:48.435167 [Info] [4134042871] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
11:59:48.547 [XRAY][ERROR] [Xray] 2026/12/27 10:59:48.546468 [Error] [3818243755] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:48.789 [XRAY][ERROR] [Xray] 2026/12/27 10:59:48.788158 [Error] [394056783] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:49.028 [XRAY][ERROR] [Xray] 2026/12/27 10:59:49.026939 [Info] [237864858] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
11:59:49.030 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=4/5 duration_ms=4226 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
11:59:49.162 [XRAY][ERROR] [Xray] 2026/12/27 10:59:49.160683 [Error] [3818243755] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:49.824 [XRAY][ERROR] [Xray] 2026/12/27 10:59:49.823714 [Error] [394056783] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:49.990 [XRAY][ERROR] [Xray] 2026/12/27 10:59:49.989083 [Error] [3818243755] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:50.626 [XRAY][ERROR] [Xray] 2026/12/27 10:59:50.625249 [Info] [394056783] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
11:59:51.024 [XRAY][ERROR] [Xray] 2026/12/27 10:59:51.022051 [Error] [3818243755] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:51.168 [XRAY][ERROR] [Xray] 2026/12/27 10:59:51.167579 [Error] [3643526197] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:51.493 [XRAY][ERROR] [Xray] 2026/12/27 10:59:51.492538 [Error] [1156588934] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:51.578 [XRAY][ERROR] [Xray] 2026/12/27 10:59:51.577896 [Error] [3643526197] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:51.826 [XRAY][ERROR] [Xray] 2026/12/27 10:59:51.823930 [Info] [3818243755] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
11:59:51.951 [XRAY][ERROR] [Xray] 2026/12/27 10:59:51.951173 [Error] [1156588934] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:52.209 [XRAY][ERROR] [Xray] 2026/12/27 10:59:52.208920 [Error] [3643526197] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:52.548 [XRAY][ERROR] [Xray] 2026/12/27 10:59:52.547790 [Error] [1156588934] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:53.015 [XRAY][ERROR] [Xray] 2026/12/27 10:59:53.013821 [Error] [3643526197] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:53.419 [XRAY][ERROR] [Xray] 2026/12/27 10:59:53.418200 [Error] [1156588934] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:54.032 [XRAY][ERROR] [Xray] 2026/12/27 10:59:54.031845 [Error] [3643526197] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:54.430 [XRAY][ERROR] [Xray] 2026/12/27 10:59:54.429220 [Error] [1156588934] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:59:54.834 [XRAY][ERROR] [Xray] 2026/12/27 10:59:54.833101 [Info] [3643526197] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
11:59:55.232 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=5/5 duration_ms=4197 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
11:59:55.239 [XRAY][ERROR] [Xray] 2026/12/27 10:59:55.230366 [Info] [1156588934] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
11:59:55.387 [APP][ERROR] [System] Error: SSLHandshakeException: Connection closed by peer (NativeCrypto.java:-2)
```
