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
- **Session Start (UTC)**: `2026-12-30T21:23:49Z`
- **Session End (UTC)**: `2026-12-30T21:29:35Z`
- **Duration**: `5m 46s`

## Aggregated Counters
| Metric | Count |
|---|---|
| `ssl-fail` | 0 |
| `no-answer` | 0 |
| `eof-step` | 0 |
| `eof-reset` | 0 |
| `settle-cap` | 1 |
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
- `188.114.99.0:443` — 23x
- `149.154.167.92:5222` — 15x
- `149.154.165.136:443` — 15x
- `127.0.0.1:1825` — 6x
- `104.18.32.47:443` — 3x

## Updater (Last 5)
_No UPDATER lines recorded._

## DPI_EVASION Timeline (21 events)
```text
22:23:49.406 [XRAY][DPI_EVASION] [Xray] Starting xray-core on 127.0.0.1:1825 [dpiEvasion=Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)] [iface=wlan0 netType=wifi epoch=1]
22:23:50.032 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=loaded-spec epoch=0 iface=wlan0 loaded mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=auto strict=false dns_redirect=true
22:23:50.168 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
22:23:50.265 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=planner epoch=0 iface=wlan0 key=dbd4e46a chosen=decoy reason=cold_start cooldowns=0
22:23:50.267 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
22:23:50.270 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=decoy-pool epoch=0 iface=wlan0 cid=1 host=104.18.32.47 chosen_sni=chatgpt.com user_sni=chatgpt.com auto=false reason=user_sni fp=http11_x25519
22:23:50.276 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=1 ip=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto
22:23:50.283 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=1 settle_floor_ms=10 settle_rtt_pct=10 burst_rx=16384 burst_tx=4096 sustained_rx=4096 sustained_tx=2048 prewarm_max=1 prewarm_idle_s=5 force_strategy=auto shard_chunk_min=3 shard_chunk_max=8 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
22:23:50.293 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1932 records=1 collect_ms=0 reason=ok
22:23:50.295 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=coverage epoch=0 iface=wlan0 ech=true outer_sni=true reason=ech_outer action=decoy
22:23:50.309 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=11 settle_ms=10 settle_capped=false rtt_ms=70 pre_ms=1 post_ms=10 wmem_ms=1
22:23:50.312 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=1 tcp=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl path=memfd+ttl real_bytes=1932 swap_ms=11 settle_ms=10
22:23:50.413 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=119 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
22:23:51.451 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=planner epoch=0 iface=wlan0 key=dbd4e46a chosen=decoy reason=cold_start cooldowns=0
22:23:51.457 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=measured
22:23:51.461 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=decoy-pool epoch=0 iface=wlan0 cid=2 host=104.18.32.47 chosen_sni=chatgpt.com user_sni=chatgpt.com auto=false reason=user_sni fp=h2_http11_x25519
22:23:51.468 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=2 ip=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto
22:23:51.474 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=2 settle_floor_ms=10 settle_rtt_pct=10 burst_rx=16384 burst_tx=4096 sustained_rx=4096 sustained_tx=2048 prewarm_max=1 prewarm_idle_s=5 force_strategy=auto shard_chunk_min=3 shard_chunk_max=8 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
22:23:51.479 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=warm host=104.18.32.47 net=wlan0|wifi warmed=1 pool=1
22:23:58.021 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=hops-measured epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com cfg_ttl=10 measured=14 ceiling=10 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached prev_ttl=10
22:23:58.025 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=hops-measured epoch=0 iface=wlan0 hops host=104.18.32.47 measured=14 eff_ttl=10 mark=0
```

## Errors (9)
```text
22:23:49.618 [XRAY][ERROR] [Xray] 2026/12/30 21:23:49.617228 from tcp:127.0.0.1:39290 rejected  proxy/socks: failed to read request > EOF
22:23:49.620 [XRAY][ERROR] [Xray] 2026/12/30 21:23:49.617329 [Info] [2654608357] app/proxyman/inbound: connection ends > proxy/socks: failed to read request > proxy/socks: failed to read request > EOF
22:24:14.056 [XRAY][ERROR] [Xray] 2026/12/30 21:24:14.054895 [Info] [2177126930] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > write tcp 127.0.0.1:1825->127.0.0.1:39318: write: broken pipe
22:25:56.919 [XRAY][ERROR] [Xray] 2026/12/30 21:25:56.917156 [Info] [2112668692] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > stream error: stream ID 5; INTERNAL_ERROR; received from peer
22:25:59.198 [XRAY][ERROR] [Xray] 2026/12/30 21:25:59.195806 [Info] [1509815531] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > stream error: stream ID 9; INTERNAL_ERROR; received from peer
22:26:00.257 [XRAY][ERROR] [Xray] 2026/12/30 21:26:00.256564 [Info] [3695836805] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > stream error: stream ID 75; INTERNAL_ERROR; received from peer
22:26:31.520 [XRAY][ERROR] [Xray] 2026/12/30 21:26:31.519550 [Info] [1823577592] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > stream error: stream ID 149; INTERNAL_ERROR; received from peer
22:28:12.751 [XRAY][ERROR] [Xray] 2026/12/30 21:28:12.749072 [Info] [1569188173] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > stream error: stream ID 259; INTERNAL_ERROR; received from peer
22:28:12.758 [XRAY][ERROR] [Xray] 2026/12/30 21:28:12.752344 [Info] [557911876] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > stream error: stream ID 255; INTERNAL_ERROR; received from peer
```
