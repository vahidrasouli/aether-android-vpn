# Diagnostic Session Summary

## Active Core & Session
- **Core**: `xray` (v`v26.12.22`)
- **Tunnel Chain**: `TUN (172.19.0.1) -> HEV -> Xray (127.0.0.1:1825) -> vless (tcp+tls)`
- **Outbound Protocol / Transport**: `vless (tcp+tls)`
- **Profile**: `F&F US 🇺🇸 | @Raydikalx | 92B1A9 | 5dbcc3`
- **Build**: `v1.1.0-debug-b272` (`1.1.0-debug-b272`)
- **Device**: Android API `28` / ABI `arm64-v8a`
- **Network**: `wifi` | iface=`wlan0` | MTU=`1500`
- **DPI Evasion Spec**: mode=`Decoy SNI (chatgpt.com, swap, TTL 10)` force_strategy=`combo` method=`swap` sni=`chatgpt.com` ttl=`10` drop=`auto` dns_redirect=`false`
- **Session Start (UTC)**: `2026-12-28T15:11:20Z`
- **Session End (UTC)**: `2026-12-28T15:16:28Z`
- **Duration**: `5m 8s`

## Aggregated Counters
| Metric | Count |
|---|---|
| `ssl-fail` | 0 |
| `no-answer` | 0 |
| `eof-step` | 0 |
| `eof-reset` | 0 |
| `settle-cap` | 4 |
| `fallback-drop` | 0 |
| `eof_cooldown` | 0 |
| `reached` | 0 |
| `fallback-plain` | 0 |
| `churn` | 0 |
| `redirects_10s (peak)` | 0 |

## Per-Host End-of-Session State
| Host | Drop | eff_ttl | ttl_fails | ipopt_fails |
|---|---|---|---|---|
| `188.114.99.0` | `combo` | `-` | `-` | `-` |

## Top Repeated Destinations
- `188.114.99.0:443` — 17x
- `127.0.0.1:1825` — 8x
- `1.1.1.1:443` — 6x

## Updater (Last 5)
```text
16:11:20.105 [APP][UPDATER] [Updater] App updated to v1.1.0-debug-b272; relaunching MainActivity
```

## DPI_EVASION Timeline (34 events)
```text
16:14:56.990 [XRAY][DPI_EVASION] [Xray] Starting xray-core on 127.0.0.1:1825 [dpiEvasion=Decoy SNI (chatgpt.com, swap, TTL 10)] [iface=wlan0 netType=wifi epoch=1]
16:14:58.082 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=loaded-spec epoch=0 iface=wlan0 loaded mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=auto strict=false dns_redirect=false
16:14:58.139 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=25 ceiling=23 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
16:14:58.143 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=1 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto
16:14:58.147 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=1 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=combo shard_chunk_min=3 shard_chunk_max=8 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
16:14:58.192 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
16:14:58.229 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=37 settle_ms=33 settle_capped=false rtt_ms=134 pre_ms=2 post_ms=34 wmem_ms=2
16:14:58.425 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=shard epoch=0 iface=wlan0 segments=27 prefix_bytes=145 pacing_ms=100 forced=true
16:14:58.455 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
16:14:58.460 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
16:14:58.468 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=25 ceiling=23 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
16:14:58.472 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=2 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto
16:14:58.477 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=2 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=combo shard_chunk_min=3 shard_chunk_max=8 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
16:14:58.482 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
16:14:58.486 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=51 settle_ms=47 settle_capped=false rtt_ms=190 pre_ms=0 post_ms=51 wmem_ms=0
16:14:58.543 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=351 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
16:14:58.585 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=shard epoch=0 iface=wlan0 segments=27 prefix_bytes=145 pacing_ms=103 forced=true
16:14:58.741 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=310 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
16:14:58.889 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
16:14:58.893 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=25 ceiling=23 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
16:14:58.896 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=3 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto
16:14:58.901 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=3 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=combo shard_chunk_min=3 shard_chunk_max=8 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
16:14:58.905 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
16:14:58.941 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=48 settle_ms=46 settle_capped=false rtt_ms=186 pre_ms=0 post_ms=47 wmem_ms=0
16:14:59.043 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=shard epoch=0 iface=wlan0 segments=25 prefix_bytes=145 pacing_ms=101 forced=true
16:14:59.205 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=311 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
16:15:28.792 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
16:15:28.795 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=combo cfg_ttl=10 measured=25 ceiling=23 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
16:15:28.798 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=4 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=combo cfg_drop=auto
16:15:28.801 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=4 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=combo shard_chunk_min=3 shard_chunk_max=8 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
16:15:28.806 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
16:15:28.849 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=50 settle_ms=49 settle_capped=false rtt_ms=199 pre_ms=0 post_ms=50 wmem_ms=0
16:15:28.953 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=shard epoch=0 iface=wlan0 segments=27 prefix_bytes=145 pacing_ms=100 forced=true
16:15:29.080 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=278 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
```

## Errors (10)
```text
16:14:57.510 [XRAY][ERROR] [Xray] 2026/12/28 15:14:57.509222 from tcp:127.0.0.1:55148 rejected  proxy/socks: failed to read request > EOF
16:14:57.519 [XRAY][ERROR] [Xray] 2026/12/28 15:14:57.509336 [Info] [1657784023] app/proxyman/inbound: connection ends > proxy/socks: failed to read request > proxy/socks: failed to read request > EOF
16:15:14.756 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=1/3 duration_ms=16782 localProxy=127.0.0.1:1825 err=java.net.SocketTimeoutException: SSL handshake timed out cause=none
16:15:27.411 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=2/3 duration_ms=12039 localProxy=127.0.0.1:1825 err=java.net.SocketTimeoutException: SSL handshake timed out cause=none
16:15:28.414 [XRAY][ERROR] [Xray] 2026/12/28 15:15:28.412664 [Info] [769013993] transport/internet/splithttp: failed to GET https://proxy.csctvawtfagent.com/vless-sv/ > Get "https://proxy.csctvawtfagent.com/vless-sv/09e0b77e-9755-449d-957b-d4a7c6fc5019": context canceled
16:15:28.695 [XRAY][ERROR] [Xray] 2026/12/28 15:15:28.651495 [Info] [1135374433] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/6c1ccf0d-d4c1-4e15-8b32-d73a3d66d5ee/2": context canceled
16:15:28.706 [XRAY][ERROR] [Xray] 2026/12/28 15:15:28.652102 [Info] [769013993] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/09e0b77e-9755-449d-957b-d4a7c6fc5019/0": context canceled
16:15:28.720 [XRAY][ERROR] [Xray] 2026/12/28 15:15:28.653299 [Info] [1135374433] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/6c1ccf0d-d4c1-4e15-8b32-d73a3d66d5ee/1": context canceled
16:15:42.644 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=3/3 duration_ms=14018 localProxy=127.0.0.1:1825 err=java.net.SocketTimeoutException: SSL handshake timed out cause=none
16:15:42.816 [APP][ERROR] [System] Error: SocketTimeoutException: SSL handshake timed out (NativeCrypto.java:-2)
```
