# Diagnostic Session Summary

## Active Core & Session
- **Core**: `xray` (v`v26.12.22`)
- **Tunnel Chain**: `TUN (172.19.0.1) -> HEV -> Xray (127.0.0.1:1825) -> vless (ws+tls)`
- **Outbound Protocol / Transport**: `vless (ws+tls)`
- **Profile**: `Decoy222 ID 🇮🇩 | OK`
- **Build**: `v1.1.0-debug-b229` (`1.1.0-debug-b229`)
- **Device**: Android API `28` / ABI `arm64-v8a`
- **Network**: `cellular` | iface=`rmnet0` | MTU=`1400`
- **DPI Evasion Spec**: mode=`Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)` method=`swap` sni=`chatgpt.com` ttl=`10` drop=`auto` dns_redirect=`true`
- **Session Start (UTC)**: `2026-12-27T10:19:46Z`
- **Session End (UTC)**: `2026-12-27T10:20:17Z`
- **Duration**: `0m 30s`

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
- `188.114.99.0:443` — 202x
- `172.64.155.209:443` — 14x
- `127.0.0.1:1825` — 10x
- `1.1.1.1:443` — 5x

## Updater (Last 5)
_No UPDATER lines recorded._

## DPI_EVASION Timeline (104 events)
```text
11:19:46.998 [XRAY][DPI_EVASION] [Xray] Starting xray-core on 127.0.0.1:1825 [dpiEvasion=Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)]
11:19:47.483 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=loaded-spec epoch=0 iface=wlan0 loaded mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=auto strict=false dns_redirect=true
11:19:47.628 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
11:19:47.632 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
11:19:47.660 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
11:19:47.710 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
11:19:47.727 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:19:47.731 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=1 ip=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto
11:19:47.740 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:19:47.742 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=2 ip=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto
11:19:47.762 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:19:47.763 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=3 ip=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto
11:19:47.804 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:19:47.807 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=4 ip=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto
11:19:47.830 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=74 settle_ms=72 settle_capped=false rtt_ms=145 pre_ms=0 post_ms=73 wmem_ms=0
11:19:47.836 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=2 tcp=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=1913 swap_ms=74 settle_ms=72
11:19:47.840 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=72 settle_ms=70 settle_capped=false rtt_ms=141 pre_ms=0 post_ms=71 wmem_ms=0
11:19:47.842 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=1 tcp=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=1977 swap_ms=72 settle_ms=70
11:19:47.844 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=74 settle_ms=73 settle_capped=false rtt_ms=146 pre_ms=0 post_ms=74 wmem_ms=0
11:19:47.845 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=3 tcp=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=1977 swap_ms=74 settle_ms=73
11:19:47.884 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=75 settle_ms=73 settle_capped=false rtt_ms=146 pre_ms=0 post_ms=74 wmem_ms=0
11:19:47.887 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=4 tcp=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=1977 swap_ms=75 settle_ms=73
11:19:48.071 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=312 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
11:19:48.080 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
11:19:48.085 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=320 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
11:19:48.089 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=321 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
11:19:48.131 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=321 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
11:19:48.175 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:19:48.176 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=5 ip=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto
11:19:48.180 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:19:48.183 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:19:48.244 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:19:48.254 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=76 settle_ms=75 settle_capped=false rtt_ms=150 pre_ms=0 post_ms=76 wmem_ms=0
11:19:48.256 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=5 tcp=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=2009 swap_ms=76 settle_ms=75
11:19:48.506 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=327 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
11:19:48.848 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:19:48.854 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:19:48.859 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:19:48.908 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:19:49.718 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:19:49.724 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:19:49.734 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:19:49.751 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:19:50.769 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:19:50.779 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:19:50.783 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:19:50.785 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:19:52.178 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:19:52.208 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:19:52.394 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:19:52.629 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:19:52.715 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:19:52.849 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:19:53.285 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:19:53.400 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:19:53.476 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:19:54.108 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:19:54.233 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:19:54.293 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:19:55.161 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:19:55.299 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:19:55.331 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
11:19:55.640 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=hops-measured epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com cfg_ttl=10 measured=14 ceiling=10 cached_ttl=12 eof_fails=0 final_eff_ttl=10 src=cached prev_ttl=10
11:19:55.643 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=hops-measured epoch=0 iface=wlan0 hops host=172.64.155.209 measured=14 eff_ttl=10 mark=0
11:19:56.539 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=12 eof_fails=0 final_eff_ttl=10 src=cached
11:19:56.667 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=12 eof_fails=0 final_eff_ttl=10 src=cached
11:19:56.985 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=12 eof_fails=0 final_eff_ttl=10 src=cached
11:19:57.107 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=12 eof_fails=0 final_eff_ttl=10 src=cached
11:19:57.296 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=12 eof_fails=0 final_eff_ttl=10 src=cached
11:19:57.612 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=12 eof_fails=0 final_eff_ttl=10 src=cached
11:19:57.729 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=12 eof_fails=0 final_eff_ttl=10 src=cached
11:19:57.744 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=12 eof_fails=0 final_eff_ttl=10 src=cached
11:19:58.267 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com count=39 suppressed=38 iface=wlan0
11:19:58.358 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=12 eof_fails=0 final_eff_ttl=10 src=cached
11:19:58.361 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 cid=44 ip=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto count=39 suppressed=38 iface=wlan0
11:19:58.430 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 swap_ms=69 settle_ms=68 settle_capped=false rtt_ms=136 pre_ms=0 post_ms=69 wmem_ms=0 count=39 suppressed=38 iface=wlan0
11:19:58.434 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 fired cid=44 tcp=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=1977 swap_ms=69 settle_ms=68 count=39 suppressed=38 iface=wlan0
11:19:58.459 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=12 eof_fails=0 final_eff_ttl=10 src=cached
11:19:58.588 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=12 eof_fails=0 final_eff_ttl=10 src=cached
11:19:58.655 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 first_rx_ms=293 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real count=39 suppressed=38 iface=wlan0
11:19:59.177 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=12 eof_fails=0 final_eff_ttl=10 src=cached
11:19:59.484 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=12 eof_fails=0 final_eff_ttl=10 src=cached
11:19:59.629 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=12 eof_fails=0 final_eff_ttl=10 src=cached
11:20:00.206 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=12 eof_fails=0 final_eff_ttl=10 src=cached
11:20:02.876 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=12 eof_fails=0 final_eff_ttl=10 src=cached
11:20:03.303 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=12 eof_fails=0 final_eff_ttl=10 src=cached
11:20:03.914 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=12 eof_fails=0 final_eff_ttl=10 src=cached
11:20:04.756 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=12 eof_fails=0 final_eff_ttl=10 src=cached
11:20:05.089 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=12 eof_fails=0 final_eff_ttl=10 src=cached
11:20:05.523 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=12 eof_fails=0 final_eff_ttl=10 src=cached
11:20:05.790 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=12 eof_fails=0 final_eff_ttl=10 src=cached
11:20:06.156 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=12 eof_fails=0 final_eff_ttl=10 src=cached
11:20:06.969 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=12 eof_fails=0 final_eff_ttl=10 src=cached
11:20:08.018 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=12 eof_fails=0 final_eff_ttl=10 src=cached
11:20:08.978 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com count=17 suppressed=16 iface=wlan0
11:20:09.101 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=12 eof_fails=0 final_eff_ttl=10 src=cached
11:20:09.106 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 cid=61 ip=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto count=17 suppressed=16 iface=wlan0
11:20:09.207 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 swap_ms=100 settle_ms=98 settle_capped=false rtt_ms=197 pre_ms=0 post_ms=100 wmem_ms=0 count=17 suppressed=16 iface=wlan0
11:20:09.209 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 fired cid=61 tcp=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=1977 swap_ms=100 settle_ms=98 count=17 suppressed=16 iface=wlan0
11:20:09.500 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 first_rx_ms=394 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real count=17 suppressed=16 iface=wlan0
11:20:09.603 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=12 eof_fails=0 final_eff_ttl=10 src=cached
11:20:10.232 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=12 eof_fails=0 final_eff_ttl=10 src=cached
11:20:11.077 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=12 eof_fails=0 final_eff_ttl=10 src=cached
11:20:12.143 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=12 eof_fails=0 final_eff_ttl=10 src=cached
```

## Errors (88)
```text
11:19:48.510 [XRAY][ERROR] [Xray] 2026/12/27 10:19:48.506928 [Error] [3181972373] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:19:48.512 [XRAY][ERROR] [Xray] 2026/12/27 10:19:48.508891 [Error] [2123814650] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:19:48.513 [XRAY][ERROR] [Xray] 2026/12/27 10:19:48.509926 [Error] [3082878089] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:19:48.590 [XRAY][ERROR] [Xray] 2026/12/27 10:19:48.589943 [Error] [2853692204] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:19:49.210 [XRAY][ERROR] [Xray] 2026/12/27 10:19:49.206494 [Error] [3082878089] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:19:49.212 [XRAY][ERROR] [Xray] 2026/12/27 10:19:49.208599 [Error] [3181972373] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:19:49.227 [XRAY][ERROR] [Xray] 2026/12/27 10:19:49.226747 [Error] [2123814650] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:19:49.250 [XRAY][ERROR] [Xray] 2026/12/27 10:19:49.250264 [Error] [2853692204] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:19:50.071 [XRAY][ERROR] [Xray] 2026/12/27 10:19:50.070154 [Error] [3181972373] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:19:50.076 [XRAY][ERROR] [Xray] 2026/12/27 10:19:50.074020 [Error] [3082878089] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:19:50.079 [XRAY][ERROR] [Xray] 2026/12/27 10:19:50.074132 [Error] [2123814650] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:19:50.083 [XRAY][ERROR] [Xray] 2026/12/27 10:19:50.077199 [Error] [2853692204] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:19:51.117 [XRAY][ERROR] [Xray] 2026/12/27 10:19:51.113896 [Error] [3181972373] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:19:51.122 [XRAY][ERROR] [Xray] 2026/12/27 10:19:51.116613 [Error] [2853692204] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:19:51.125 [XRAY][ERROR] [Xray] 2026/12/27 10:19:51.116709 [Error] [3082878089] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:19:51.131 [XRAY][ERROR] [Xray] 2026/12/27 10:19:51.119161 [Error] [2123814650] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:19:51.924 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=1/3 duration_ms=4517 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
11:19:51.926 [XRAY][ERROR] [Xray] 2026/12/27 10:19:51.916080 [Info] [3181972373] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
11:19:51.944 [XRAY][ERROR] [Xray] 2026/12/27 10:19:51.918447 [Info] [2853692204] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
11:19:51.951 [XRAY][ERROR] [Xray] 2026/12/27 10:19:51.918631 [Info] [3082878089] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
11:19:51.956 [XRAY][ERROR] [Xray] 2026/12/27 10:19:51.921901 [Info] [2123814650] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
11:19:52.515 [XRAY][ERROR] [Xray] 2026/12/27 10:19:52.514092 [Error] [465506593] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:19:52.548 [XRAY][ERROR] [Xray] 2026/12/27 10:19:52.547228 [Error] [997185540] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:19:52.744 [XRAY][ERROR] [Xray] 2026/12/27 10:19:52.743267 [Error] [3505424833] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:19:52.979 [XRAY][ERROR] [Xray] 2026/12/27 10:19:52.978820 [Error] [465506593] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:19:53.086 [XRAY][ERROR] [Xray] 2026/12/27 10:19:53.084902 [Error] [997185540] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:19:53.177 [XRAY][ERROR] [Xray] 2026/12/27 10:19:53.176125 [Error] [3505424833] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:19:53.608 [XRAY][ERROR] [Xray] 2026/12/27 10:19:53.607255 [Error] [465506593] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:19:53.732 [XRAY][ERROR] [Xray] 2026/12/27 10:19:53.731115 [Error] [997185540] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:19:53.798 [XRAY][ERROR] [Xray] 2026/12/27 10:19:53.797142 [Error] [3505424833] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:19:54.421 [XRAY][ERROR] [Xray] 2026/12/27 10:19:54.420644 [Error] [465506593] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:19:54.549 [XRAY][ERROR] [Xray] 2026/12/27 10:19:54.548885 [Error] [997185540] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:19:54.622 [XRAY][ERROR] [Xray] 2026/12/27 10:19:54.620724 [Error] [3505424833] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:19:55.561 [XRAY][ERROR] [Xray] 2026/12/27 10:19:55.560224 [Error] [465506593] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:19:55.674 [XRAY][ERROR] [Xray] 2026/12/27 10:19:55.673074 [Error] [3505424833] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:19:55.692 [XRAY][ERROR] [Xray] 2026/12/27 10:19:55.691385 [Error] [997185540] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:19:56.362 [XRAY][ERROR] [Xray] 2026/12/27 10:19:56.361745 [Info] [465506593] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
11:19:56.475 [XRAY][ERROR] [Xray] 2026/12/27 10:19:56.474530 [Info] [3505424833] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
11:19:56.477 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=2/5 duration_ms=4196 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
11:19:56.493 [XRAY][ERROR] [Xray] 2026/12/27 10:19:56.492785 [Info] [997185540] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
11:19:56.883 [XRAY][ERROR] [Xray] 2026/12/27 10:19:56.881866 [Error] [1628000900] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:19:56.997 [XRAY][ERROR] [Xray] 2026/12/27 10:19:56.996493 [Error] [1993507425] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:19:57.299 [XRAY][ERROR] [Xray] 2026/12/27 10:19:57.297905 [Error] [1628000900] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:19:57.445 [XRAY][ERROR] [Xray] 2026/12/27 10:19:57.444515 [Error] [1993507425] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:19:57.625 [XRAY][ERROR] [Xray] 2026/12/27 10:19:57.623715 [Error] [779688122] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:19:57.950 [XRAY][ERROR] [Xray] 2026/12/27 10:19:57.949336 [Error] [1628000900] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:19:58.063 [XRAY][ERROR] [Xray] 2026/12/27 10:19:58.062607 [Error] [779688122] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:19:58.078 [XRAY][ERROR] [Xray] 2026/12/27 10:19:58.077645 [Error] [1993507425] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:19:58.668 [XRAY][ERROR] [Xray] 2026/12/27 10:19:58.667324 [Error] [779688122] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:19:58.773 [XRAY][ERROR] [Xray] 2026/12/27 10:19:58.772473 [Error] [1628000900] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:19:58.917 [XRAY][ERROR] [Xray] 2026/12/27 10:19:58.915883 [Error] [1993507425] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:19:59.513 [XRAY][ERROR] [Xray] 2026/12/27 10:19:59.511342 [Error] [779688122] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:19:59.808 [XRAY][ERROR] [Xray] 2026/12/27 10:19:59.807049 [Error] [1628000900] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:19:59.955 [XRAY][ERROR] [Xray] 2026/12/27 10:19:59.954615 [Error] [1993507425] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:20:00.531 [XRAY][ERROR] [Xray] 2026/12/27 10:20:00.529853 [Error] [779688122] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:20:00.610 [XRAY][ERROR] [Xray] 2026/12/27 10:20:00.607998 [Info] [1628000900] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
11:20:00.757 [XRAY][ERROR] [Xray] 2026/12/27 10:20:00.756118 [Info] [1993507425] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
11:20:01.334 [XRAY][ERROR] [Xray] 2026/12/27 10:20:01.332302 [Info] [779688122] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
11:20:01.340 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=3/5 duration_ms=4160 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
11:20:03.197 [XRAY][ERROR] [Xray] 2026/12/27 10:20:03.195959 [Error] [341004753] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:20:03.618 [XRAY][ERROR] [Xray] 2026/12/27 10:20:03.617947 [Error] [341004753] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:20:04.252 [XRAY][ERROR] [Xray] 2026/12/27 10:20:04.251524 [Error] [341004753] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:20:05.093 [XRAY][ERROR] [Xray] 2026/12/27 10:20:05.090203 [Error] [341004753] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:20:05.410 [XRAY][ERROR] [Xray] 2026/12/27 10:20:05.408671 [Error] [4010925465] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:20:05.856 [XRAY][ERROR] [Xray] 2026/12/27 10:20:05.855552 [Error] [4010925465] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:20:06.120 [XRAY][ERROR] [Xray] 2026/12/27 10:20:06.119669 [Error] [341004753] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:20:06.469 [XRAY][ERROR] [Xray] 2026/12/27 10:20:06.468802 [Error] [4010925465] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:20:06.922 [XRAY][ERROR] [Xray] 2026/12/27 10:20:06.921442 [Info] [341004753] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
11:20:06.929 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=4/5 duration_ms=4182 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
11:20:07.297 [XRAY][ERROR] [Xray] 2026/12/27 10:20:07.294995 [Error] [4010925465] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:20:08.361 [XRAY][ERROR] [Xray] 2026/12/27 10:20:08.360150 [Error] [4010925465] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:20:09.163 [XRAY][ERROR] [Xray] 2026/12/27 10:20:09.162110 [Info] [4010925465] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
11:20:09.509 [XRAY][ERROR] [Xray] 2026/12/27 10:20:09.502209 [Error] [2361540899] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:20:09.927 [XRAY][ERROR] [Xray] 2026/12/27 10:20:09.926291 [Error] [2361540899] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:20:10.566 [XRAY][ERROR] [Xray] 2026/12/27 10:20:10.562958 [Error] [2361540899] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:20:11.420 [XRAY][ERROR] [Xray] 2026/12/27 10:20:11.419617 [Error] [2361540899] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:20:12.489 [XRAY][ERROR] [Xray] 2026/12/27 10:20:12.487420 [Error] [2361540899] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
11:20:13.291 [XRAY][ERROR] [Xray] 2026/12/27 10:20:13.289266 [Info] [2361540899] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
11:20:13.296 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=5/5 duration_ms=4363 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
11:20:13.462 [APP][ERROR] [System] Error: SSLHandshakeException: Connection closed by peer (NativeCrypto.java:-2)
```
