# Diagnostic Session Summary

## Active Core & Session
- **Core**: `xray` (v`v26.12.22`)
- **Tunnel Chain**: `TUN (172.19.0.1) -> HEV -> Xray (127.0.0.1:1825) -> vless (tcp+tls)`
- **Outbound Protocol / Transport**: `vless (tcp+tls)`
- **Profile**: `Decoy222 🇺🇸 USA | VLESS | XHTTP • TLS 74 | 02acea`
- **Build**: `v1.1.0-debug-b294` (`1.1.0-debug-b294`)
- **Device**: Android API `28` / ABI `arm64-v8a`
- **Network**: `wifi` | iface=`wlan0` | MTU=`1500`
- **DPI Evasion Spec**: mode=`Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)` force_strategy=`auto` method=`swap` sni=`chatgpt.com` ttl=`10` drop=`auto` dns_redirect=`true`
- **Session Start (UTC)**: `2026-12-30T21:06:47Z`
- **Session End (UTC)**: `2026-12-30T21:09:06Z`
- **Duration**: `2m 19s`

## Aggregated Counters
| Metric | Count |
|---|---|
| `ssl-fail` | 0 |
| `no-answer` | 0 |
| `eof-step` | 0 |
| `eof-reset` | 0 |
| `settle-cap` | 2 |
| `fallback-drop` | 0 |
| `eof_cooldown` | 0 |
| `reached` | 0 |
| `fallback-plain` | 0 |
| `churn` | 0 |
| `redirects_10s (peak)` | 0 |

## Per-Host End-of-Session State
| Host | Drop | eff_ttl | ttl_fails | ipopt_fails |
|---|---|---|---|---|
| `104.18.32.47` | `ttl` | `10` | `-` | `-` |

## Top Repeated Destinations
- `188.114.99.0:443` — 21x
- `149.154.167.92:443` — 12x
- `127.0.0.1:1825` — 6x
- `149.154.165.136:443` — 6x
- `149.154.175.56:443` — 6x

## Updater (Last 5)
_No UPDATER lines recorded._

## DPI_EVASION Timeline (26 events)
```text
22:06:47.709 [XRAY][DPI_EVASION] [Xray] Starting xray-core on 127.0.0.1:1825 [dpiEvasion=Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)] [iface=wlan0 netType=wifi epoch=1]
22:06:48.189 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=loaded-spec epoch=0 iface=wlan0 loaded mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=auto strict=false dns_redirect=true
22:06:48.327 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
22:06:48.376 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=planner epoch=0 iface=wlan0 key=dbd4e46a chosen=decoy reason=cold_start cooldowns=0
22:06:48.382 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
22:06:48.387 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=decoy-pool epoch=0 iface=wlan0 cid=1 host=104.18.32.47 chosen_sni=chatgpt.com user_sni=chatgpt.com auto=false reason=user_sni fp=http11_x25519
22:06:48.391 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=1 ip=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto
22:06:48.407 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=1 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=4096 sustained_tx=2048 prewarm_max=0 prewarm_idle_s=5 force_strategy=auto shard_chunk_min=3 shard_chunk_max=8 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
22:06:48.441 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1996 records=1 collect_ms=38 reason=ok
22:06:48.452 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=coverage epoch=0 iface=wlan0 ech=true outer_sni=true reason=ech_outer action=decoy
22:06:48.477 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=13 settle_ms=10 settle_capped=false rtt_ms=41 pre_ms=1 post_ms=11 wmem_ms=1
22:06:48.489 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=1 tcp=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl path=memfd+ttl real_bytes=1996 swap_ms=13 settle_ms=10
22:06:48.534 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=107 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
22:06:56.077 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=hops-measured epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com cfg_ttl=10 measured=14 ceiling=10 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached prev_ttl=10
22:06:56.084 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=hops-measured epoch=0 iface=wlan0 hops host=104.18.32.47 measured=14 eff_ttl=10 mark=0
22:08:39.734 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
22:08:39.756 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=planner epoch=0 iface=wlan0 key=dbd4e46a chosen=decoy reason=cold_start cooldowns=0
22:08:39.759 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=measured
22:08:39.763 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=decoy-pool epoch=0 iface=wlan0 cid=2 host=104.18.32.47 chosen_sni=chatgpt.com user_sni=chatgpt.com auto=false reason=user_sni fp=h2_http11_x25519
22:08:39.768 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=2 ip=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto
22:08:39.771 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=2 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=4096 sustained_tx=2048 prewarm_max=0 prewarm_idle_s=5 force_strategy=auto shard_chunk_min=3 shard_chunk_max=8 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
22:08:39.776 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1964 records=1 collect_ms=0 reason=ok
22:08:39.780 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=coverage epoch=0 iface=wlan0 ech=true outer_sni=true reason=ech_outer action=decoy
22:08:39.784 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=15 settle_ms=13 settle_capped=false rtt_ms=55 pre_ms=0 post_ms=15 wmem_ms=0
22:08:39.787 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=2 tcp=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl path=memfd+ttl real_bytes=1964 swap_ms=15 settle_ms=13
22:08:39.881 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=118 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
```

## Errors (4)
```text
22:06:47.834 [XRAY][ERROR] [Xray] 2026/12/30 21:06:47.833792 from tcp:127.0.0.1:38490 rejected  proxy/socks: failed to read request > EOF
22:06:47.839 [XRAY][ERROR] [Xray] 2026/12/30 21:06:47.835065 [Info] [1192901723] app/proxyman/inbound: connection ends > proxy/socks: failed to read request > proxy/socks: failed to read request > EOF
22:07:07.552 [XRAY][ERROR] [Xray] 2026/12/30 21:07:07.550691 [Info] [1959348014] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > write tcp 127.0.0.1:1825->127.0.0.1:38534: write: broken pipe
22:08:58.551 [XRAY][ERROR] [Xray] 2026/12/30 21:08:58.550554 [Info] [1048851823] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > stream error: stream ID 21; INTERNAL_ERROR; received from peer
```
