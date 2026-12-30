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
- **Session Start (UTC)**: `2026-12-30T21:14:09Z`
- **Session End (UTC)**: `2026-12-30T21:18:53Z`
- **Duration**: `4m 44s`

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
| `172.64.155.209` | `ttl` | `10` | `-` | `-` |

## Top Repeated Destinations
- `188.114.99.0:443` — 46x
- `149.154.167.92:443` — 15x
- `127.0.0.1:1825` — 8x
- `149.154.167.222:443` — 6x
- `149.154.165.136:443` — 6x

## Updater (Last 5)
_No UPDATER lines recorded._

## DPI_EVASION Timeline (26 events)
```text
22:14:09.325 [XRAY][DPI_EVASION] [Xray] Starting xray-core on 127.0.0.1:1825 [dpiEvasion=Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)] [iface=wlan0 netType=wifi epoch=1]
22:14:10.013 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=loaded-spec epoch=0 iface=wlan0 loaded mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=auto strict=false dns_redirect=true
22:14:10.150 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
22:14:10.208 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=planner epoch=0 iface=wlan0 key=a7782510 chosen=decoy reason=cold_start cooldowns=0
22:14:10.211 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
22:14:10.213 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=decoy-pool epoch=0 iface=wlan0 cid=1 host=172.64.155.209 chosen_sni=chatgpt.com user_sni=chatgpt.com auto=false reason=user_sni fp=http11_x25519
22:14:10.232 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=1 ip=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto
22:14:10.240 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=1 settle_floor_ms=10 settle_rtt_pct=10 burst_rx=16384 burst_tx=4096 sustained_rx=4096 sustained_tx=2048 prewarm_max=0 prewarm_idle_s=5 force_strategy=auto shard_chunk_min=3 shard_chunk_max=8 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
22:14:10.259 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1964 records=1 collect_ms=0 reason=ok
22:14:10.269 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=coverage epoch=0 iface=wlan0 ech=true outer_sni=true reason=ech_outer action=decoy
22:14:10.276 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=11 settle_ms=10 settle_capped=false rtt_ms=70 pre_ms=1 post_ms=10 wmem_ms=1
22:14:10.279 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=1 tcp=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl path=memfd+ttl real_bytes=1964 swap_ms=11 settle_ms=10
22:14:10.451 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=226 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
22:14:17.868 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=hops-measured epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com cfg_ttl=10 measured=14 ceiling=10 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached prev_ttl=10
22:14:17.870 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=hops-measured epoch=0 iface=wlan0 hops host=172.64.155.209 measured=14 eff_ttl=10 mark=0
22:15:14.279 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
22:15:14.313 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=planner epoch=0 iface=wlan0 key=a7782510 chosen=decoy reason=cold_start cooldowns=0
22:15:14.315 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=measured
22:15:14.318 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=decoy-pool epoch=0 iface=wlan0 cid=2 host=172.64.155.209 chosen_sni=chatgpt.com user_sni=chatgpt.com auto=false reason=user_sni fp=h2_http11_x25519
22:15:14.321 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=2 ip=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto
22:15:14.324 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=2 settle_floor_ms=10 settle_rtt_pct=10 burst_rx=16384 burst_tx=4096 sustained_rx=4096 sustained_tx=2048 prewarm_max=0 prewarm_idle_s=5 force_strategy=auto shard_chunk_min=3 shard_chunk_max=8 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
22:15:14.328 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1932 records=1 collect_ms=0 reason=ok
22:15:14.331 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=coverage epoch=0 iface=wlan0 ech=true outer_sni=true reason=ech_outer action=decoy
22:15:14.334 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=10 settle_ms=10 settle_capped=false rtt_ms=52 pre_ms=0 post_ms=10 wmem_ms=0
22:15:14.336 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=2 tcp=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl path=memfd+ttl real_bytes=1932 swap_ms=10 settle_ms=10
22:15:14.439 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=118 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
```

## Errors (8)
```text
22:14:09.650 [XRAY][ERROR] [Xray] 2026/12/30 21:14:09.649455 [Info] [3613195848] app/proxyman/inbound: connection ends > proxy/socks: failed to read request > proxy/socks: failed to read request > EOF
22:14:09.651 [XRAY][ERROR] [Xray] 2026/12/30 21:14:09.649302 from tcp:127.0.0.1:38880 rejected  proxy/socks: failed to read request > EOF
22:16:07.519 [XRAY][ERROR] [Xray] 2026/12/30 21:16:07.516790 [Info] [3126927557] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > write tcp 127.0.0.1:1825->127.0.0.1:38912: write: broken pipe
22:16:39.623 [XRAY][ERROR] [Xray] 2026/12/30 21:16:39.619878 [Info] [3062340283] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > stream error: stream ID 57; INTERNAL_ERROR; received from peer
22:16:39.631 [XRAY][ERROR] [Xray] 2026/12/30 21:16:39.620942 [Info] [738028418] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > stream error: stream ID 9; INTERNAL_ERROR; received from peer
22:17:41.379 [XRAY][ERROR] [Xray] 2026/12/30 21:17:41.378276 [Info] [528791428] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > stream error: stream ID 1; INTERNAL_ERROR; received from peer
22:18:20.405 [XRAY][ERROR] [Xray] 2026/12/30 21:18:20.404277 [Info] [1248522940] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > write tcp 127.0.0.1:1825->127.0.0.1:39128: write: broken pipe
22:18:20.559 [XRAY][ERROR] [Xray] 2026/12/30 21:18:20.558445 [Info] [1630945987] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > write tcp 127.0.0.1:1825->127.0.0.1:39132: write: broken pipe
```
