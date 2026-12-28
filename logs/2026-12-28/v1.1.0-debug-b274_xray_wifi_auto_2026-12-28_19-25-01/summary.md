# Diagnostic Session Summary

## Active Core & Session
- **Core**: `xray` (v`v26.12.22`)
- **Tunnel Chain**: `TUN (172.19.0.1) -> HEV -> Xray (127.0.0.1:1825) -> vless (tcp+tls)`
- **Outbound Protocol / Transport**: `vless (tcp+tls)`
- **Profile**: `F&F US 🇺🇸 | @Raydikalx | 92B1A9 | 5dbcc3`
- **Build**: `v1.1.0-debug-b274` (`1.1.0-debug-b274`)
- **Device**: Android API `28` / ABI `arm64-v8a`
- **Network**: `wifi` | iface=`wlan0` | MTU=`1500`
- **DPI Evasion Spec**: mode=`Decoy SNI (chatgpt.com, swap, TTL 10)` force_strategy=`auto` method=`swap` sni=`chatgpt.com` ttl=`10` drop=`auto` dns_redirect=`false`
- **Session Start (UTC)**: `2026-12-28T19:20:58Z`
- **Session End (UTC)**: `2026-12-28T19:25:01Z`
- **Duration**: `4m 3s`

## Aggregated Counters
| Metric | Count |
|---|---|
| `ssl-fail` | 2 |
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
| `188.114.99.0` | `ttl` | `10` | `0` | `0` |

## Top Repeated Destinations
- `188.114.99.0:443` — 40x
- `149.154.167.92:5222` — 18x
- `149.154.165.136:443` — 12x
- `127.0.0.1:1825` — 8x
- `149.154.175.56:443` — 3x

## Updater (Last 5)
_No UPDATER lines recorded._

## DPI_EVASION Timeline (54 events)
```text
20:20:58.098 [XRAY][DPI_EVASION] [Xray] Starting xray-core on 127.0.0.1:1825 [dpiEvasion=Decoy SNI (chatgpt.com, swap, TTL 10)] [iface=wlan0 netType=wifi epoch=1]
20:20:59.024 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=loaded-spec epoch=0 iface=wlan0 loaded mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=auto strict=false dns_redirect=false
20:20:59.124 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=planner epoch=0 iface=wlan0 key=ab7b683b chosen=decoy reason=cold_start cooldowns=0
20:20:59.125 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
20:20:59.126 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=1 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto
20:20:59.150 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=1 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=auto shard_chunk_min=3 shard_chunk_max=32 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
20:20:59.153 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=planner epoch=0 iface=wlan0 key=ab7b683b chosen=decoy reason=cold_start cooldowns=0
20:20:59.154 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
20:20:59.155 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=2 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto
20:20:59.157 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=2 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=auto shard_chunk_min=3 shard_chunk_max=32 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
20:20:59.195 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
20:20:59.198 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
20:20:59.199 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
20:20:59.234 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=36 settle_ms=34 settle_capped=false rtt_ms=137 pre_ms=0 post_ms=35 wmem_ms=0
20:20:59.236 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=1 tcp=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl path=memfd+ttl real_bytes=1596 swap_ms=36 settle_ms=34
20:20:59.247 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=40 settle_ms=39 settle_capped=false rtt_ms=157 pre_ms=0 post_ms=39 wmem_ms=0
20:20:59.252 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=2 tcp=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl path=memfd+ttl real_bytes=1596 swap_ms=40 settle_ms=39
20:20:59.446 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
20:20:59.449 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=planner epoch=0 iface=wlan0 key=ab7b683b chosen=decoy reason=cold_start cooldowns=0
20:20:59.451 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
20:20:59.463 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=3 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto
20:20:59.467 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=3 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=auto shard_chunk_min=3 shard_chunk_max=32 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
20:20:59.471 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
20:20:59.489 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=34 settle_ms=33 settle_capped=false rtt_ms=135 pre_ms=0 post_ms=34 wmem_ms=0
20:20:59.492 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=3 tcp=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl path=memfd+ttl real_bytes=1596 swap_ms=34 settle_ms=33
20:20:59.508 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=309 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
20:20:59.525 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=325 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
20:20:59.722 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=267 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
20:21:00.832 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
20:21:00.838 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=planner epoch=0 iface=wlan0 key=ab7b683b chosen=decoy reason=cold_start cooldowns=0
20:21:00.843 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=measured
20:21:00.848 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=4 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto
20:21:00.857 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=4 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=auto shard_chunk_min=3 shard_chunk_max=32 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
20:21:00.862 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=warm host=188.114.99.0 net=wlan0|wifi warmed=1 pool=1
20:21:02.920 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=drain reason=ssl_fail host=188.114.99.0 net=wlan0|wifi closed=1 discard_ttl=0 discard_net=0 discard_state=0 discard_ssl_fail=1 discard_mismatch=0
20:21:02.928 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=4 dst_ip=188.114.99.0 real_sni=- drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=0 rx_bytes=0 duration_ms=2074 stage=no_attempt_close err=clean_close
20:21:02.932 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 tcp=188.114.99.0:443 sni=chatgpt.com drop=ttl ttl=10 rx=5983 tx=6052 dur_ms=3773 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=0 reason=short_confirmed_close
20:21:02.935 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=2 dst_ip=188.114.99.0 real_sni=proxy.csctvawtfagent.com drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=6052 rx_bytes=5983 duration_ms=3773 stage=short_confirmed_close err=short_confirmed_close
20:21:03.010 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
20:21:03.013 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=planner epoch=0 iface=wlan0 key=ab7b683b chosen=decoy reason=cold_start cooldowns=0
20:21:03.018 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=measured
20:21:03.021 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=5 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto
20:21:03.024 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=5 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=auto shard_chunk_min=3 shard_chunk_max=32 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
20:21:03.031 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
20:21:03.055 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=38 settle_ms=37 settle_capped=false rtt_ms=151 pre_ms=0 post_ms=38 wmem_ms=0
20:21:03.058 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=5 tcp=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl path=memfd+ttl real_bytes=1596 swap_ms=38 settle_ms=37
20:21:03.283 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=267 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
20:21:04.394 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
20:21:04.397 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=planner epoch=0 iface=wlan0 key=ab7b683b chosen=decoy reason=cold_start cooldowns=0
20:21:04.400 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=measured
20:21:04.403 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=6 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=auto shard_chunk_min=3 shard_chunk_max=32 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
20:21:04.406 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=warm host=188.114.99.0 net=wlan0|wifi warmed=2 pool=1
20:21:07.085 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=hops-measured epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com cfg_ttl=10 measured=14 ceiling=10 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached prev_ttl=10
20:21:07.092 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=hops-measured epoch=0 iface=wlan0 hops host=188.114.99.0 measured=14 eff_ttl=10 mark=0
```

## Errors (10)
```text
20:20:58.575 [XRAY][ERROR] [Xray] 2026/12/28 19:20:58.574289 [Info] [1187426491] app/proxyman/inbound: connection ends > proxy/socks: failed to read request > proxy/socks: failed to read request > EOF
20:20:58.593 [XRAY][ERROR] [Xray] 2026/12/28 19:20:58.574838 from tcp:127.0.0.1:51828 rejected  proxy/socks: failed to read request > EOF
20:21:00.586 [XRAY][ERROR] [Xray] 2026/12/28 19:21:00.583746 [Info] [707244046] transport/internet/splithttp: failed to GET https://proxy.csctvawtfagent.com/vless-sv/ > Get "https://proxy.csctvawtfagent.com/vless-sv/85f7d227-f610-424f-8bcd-6e1426405888": context canceled
20:23:09.017 [XRAY][ERROR] [Xray] 2026/12/28 19:23:09.014566 [Info] [3887613701] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > stream error: stream ID 1; INTERNAL_ERROR; received from peer
20:23:15.235 [XRAY][ERROR] [Xray] 2026/12/28 19:23:15.234088 [Info] [2333372201] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > stream error: stream ID 3; INTERNAL_ERROR; received from peer
20:23:15.238 [XRAY][ERROR] [Xray] 2026/12/28 19:23:15.234315 [Info] [185922489] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > stream error: stream ID 5; INTERNAL_ERROR; received from peer
20:23:25.310 [XRAY][ERROR] [Xray] 2026/12/28 19:23:25.308971 [Info] [3400816316] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > write tcp 127.0.0.1:1825->127.0.0.1:51896: write: broken pipe
20:23:45.375 [XRAY][ERROR] [Xray] 2026/12/28 19:23:45.374128 [Info] [3492797327] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > write tcp 127.0.0.1:1825->127.0.0.1:51946: write: broken pipe
20:23:54.889 [XRAY][ERROR] [Xray] 2026/12/28 19:23:54.887224 [Info] [3669462137] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > write tcp 127.0.0.1:1825->127.0.0.1:51958: write: broken pipe
20:24:41.599 [XRAY][ERROR] [Xray] 2026/12/28 19:24:41.599131 [Info] [16920064] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > stream error: stream ID 1; INTERNAL_ERROR; received from peer
```
