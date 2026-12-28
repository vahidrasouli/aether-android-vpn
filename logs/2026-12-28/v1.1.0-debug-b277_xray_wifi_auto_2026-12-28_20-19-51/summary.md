# Diagnostic Session Summary

## Active Core & Session
- **Core**: `xray` (v`v26.12.22`)
- **Tunnel Chain**: `TUN (172.19.0.1) -> HEV -> Xray (127.0.0.1:1825) -> vless (tcp+tls)`
- **Outbound Protocol / Transport**: `vless (tcp+tls)`
- **Profile**: `F&F US 🇺🇸 | @Raydikalx | 92B1A9 | 5dbcc3`
- **Build**: `v1.1.0-debug-b277` (`1.1.0-debug-b277`)
- **Device**: Android API `28` / ABI `arm64-v8a`
- **Network**: `wifi` | iface=`wlan0` | MTU=`1500`
- **DPI Evasion Spec**: mode=`Decoy SNI (chatgpt.com, swap, TTL 10)` force_strategy=`auto` method=`swap` sni=`chatgpt.com` ttl=`10` drop=`auto` dns_redirect=`false`
- **Session Start (UTC)**: `2026-12-28T20:13:56Z`
- **Session End (UTC)**: `2026-12-28T20:19:51Z`
- **Duration**: `5m 54s`

## Aggregated Counters
| Metric | Count |
|---|---|
| `ssl-fail` | 2 |
| `no-answer` | 0 |
| `eof-step` | 0 |
| `eof-reset` | 0 |
| `settle-cap` | 6 |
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
- `188.114.99.0:443` — 105x
- `149.154.165.136:443` — 18x
- `149.154.167.92:5222` — 12x
- `149.154.175.53:443` — 12x
- `127.0.0.1:1825` — 8x

## Updater (Last 5)
_No UPDATER lines recorded._

## DPI_EVASION Timeline (69 events)
```text
21:13:56.368 [XRAY][DPI_EVASION] [Xray] Starting xray-core on 127.0.0.1:1825 [dpiEvasion=Decoy SNI (chatgpt.com, swap, TTL 10)] [iface=wlan0 netType=wifi epoch=1]
21:13:57.074 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=loaded-spec epoch=0 iface=wlan0 loaded mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=auto strict=false dns_redirect=false
21:13:57.145 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=planner epoch=0 iface=wlan0 key=ab7b683b chosen=decoy reason=cold_start cooldowns=0
21:13:57.148 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:13:57.151 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=1 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto
21:13:57.157 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=1 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=4096 sustained_tx=2048 prewarm_max=1 prewarm_idle_s=5 force_strategy=auto shard_chunk_min=3 shard_chunk_max=8 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
21:13:57.254 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
21:13:57.325 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
21:13:57.328 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=40 settle_ms=38 settle_capped=false rtt_ms=153 pre_ms=0 post_ms=40 wmem_ms=0
21:13:57.332 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=1 tcp=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl path=memfd+ttl real_bytes=1596 swap_ms=40 settle_ms=38
21:13:57.374 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
21:13:57.377 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=planner epoch=0 iface=wlan0 key=ab7b683b chosen=decoy reason=cold_start cooldowns=0
21:13:57.379 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:13:57.386 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=2 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto
21:13:57.388 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=2 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=4096 sustained_tx=2048 prewarm_max=1 prewarm_idle_s=5 force_strategy=auto shard_chunk_min=3 shard_chunk_max=8 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
21:13:57.393 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
21:13:57.431 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=50 settle_ms=49 settle_capped=false rtt_ms=197 pre_ms=0 post_ms=50 wmem_ms=0
21:13:57.434 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=2 tcp=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl path=memfd+ttl real_bytes=1596 swap_ms=50 settle_ms=49
21:13:57.509 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=280 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=neither
21:13:57.512 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 net_type=wifi conn_id=1 dst_ip=188.114.99.0 real_sni=proxy.csctvawtfagent.com decoy_sni=chatgpt.com path=memfd+ttl eff_ttl=10 hops=14 swap_ms=40 settle_ms=38 rx_bytes=1440 rst=false match=neither err_class=eof rtt_ms=125 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=0 reason=eof
21:13:57.515 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=1 dst_ip=188.114.99.0 real_sni=proxy.csctvawtfagent.com drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1603 rx_bytes=1440 duration_ms=365 stage=unverified_handshake_close err=io.EOF
21:13:57.663 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=282 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
21:13:57.709 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
21:13:57.716 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=planner epoch=0 iface=wlan0 key=ab7b683b chosen=decoy reason=cold_start cooldowns=0
21:13:57.722 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:13:57.728 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=3 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto
21:13:57.736 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=3 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=4096 sustained_tx=2048 prewarm_max=1 prewarm_idle_s=5 force_strategy=auto shard_chunk_min=3 shard_chunk_max=8 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
21:13:57.743 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
21:13:57.753 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=36 settle_ms=36 settle_capped=false rtt_ms=144 pre_ms=0 post_ms=36 wmem_ms=0
21:13:57.760 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=3 tcp=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl path=memfd+ttl real_bytes=1596 swap_ms=36 settle_ms=36
21:13:57.980 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
21:13:57.984 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=planner epoch=0 iface=wlan0 key=ab7b683b chosen=decoy reason=cold_start cooldowns=0
21:13:57.987 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:13:57.990 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=4 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto
21:13:57.993 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=4 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=4096 sustained_tx=2048 prewarm_max=1 prewarm_idle_s=5 force_strategy=auto shard_chunk_min=3 shard_chunk_max=8 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
21:13:57.999 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
21:13:58.003 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=287 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
21:13:58.010 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
21:13:58.013 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=planner epoch=0 iface=wlan0 key=ab7b683b chosen=decoy reason=cold_start cooldowns=0
21:13:58.016 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
21:13:58.019 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=5 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto
21:13:58.022 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=5 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=4096 sustained_tx=2048 prewarm_max=1 prewarm_idle_s=5 force_strategy=auto shard_chunk_min=3 shard_chunk_max=8 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
21:13:58.025 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
21:13:58.028 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=38 settle_ms=37 settle_capped=false rtt_ms=150 pre_ms=0 post_ms=38 wmem_ms=0
21:13:58.031 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=4 tcp=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl path=memfd+ttl real_bytes=1596 swap_ms=38 settle_ms=37
21:13:58.058 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=43 settle_ms=41 settle_capped=false rtt_ms=167 pre_ms=1 post_ms=42 wmem_ms=0
21:13:58.061 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=5 tcp=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl path=memfd+ttl real_bytes=1596 swap_ms=43 settle_ms=41
21:13:58.278 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=296 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
21:13:58.307 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=291 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
21:14:00.665 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=planner epoch=0 iface=wlan0 key=ab7b683b chosen=decoy reason=cold_start cooldowns=0
21:14:00.678 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=measured
21:14:00.686 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=6 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=4096 sustained_tx=2048 prewarm_max=1 prewarm_idle_s=5 force_strategy=auto shard_chunk_min=3 shard_chunk_max=8 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
21:14:00.698 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=warm host=188.114.99.0 net=wlan0|wifi warmed=1 pool=1
21:14:05.121 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=hops-measured epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com cfg_ttl=10 measured=14 ceiling=10 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached prev_ttl=10
21:14:05.129 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=hops-measured epoch=0 iface=wlan0 hops host=188.114.99.0 measured=14 eff_ttl=10 mark=0
21:19:21.438 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=6 dst_ip=188.114.99.0 real_sni=- drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=0 rx_bytes=0 duration_ms=320737 stage=no_attempt_close err=clean_close
21:19:21.446 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=discard host=188.114.99.0 net=wlan0|wifi closed=1 discard_ttl=1 discard_net=0 discard_state=0 discard_ssl_fail=0 discard_mismatch=0
21:19:21.495 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=planner epoch=0 iface=wlan0 key=ab7b683b chosen=decoy reason=cold_start cooldowns=0
21:19:21.503 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=measured
21:19:21.511 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 cid=7 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto count=2 suppressed=1 iface=wlan0
21:19:21.516 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=7 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=4096 sustained_tx=2048 prewarm_max=1 prewarm_idle_s=5 force_strategy=auto shard_chunk_min=3 shard_chunk_max=8 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
21:19:21.521 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
21:19:21.526 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=24 settle_ms=23 settle_capped=false rtt_ms=134 pre_ms=0 post_ms=24 wmem_ms=0
21:19:21.530 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=7 tcp=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl path=memfd+ttl real_bytes=1596 swap_ms=24 settle_ms=23
21:19:21.747 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=247 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
21:19:22.883 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=planner epoch=0 iface=wlan0 key=ab7b683b chosen=decoy reason=cold_start cooldowns=0
21:19:22.891 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=measured
21:19:22.900 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=8 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=4096 sustained_tx=2048 prewarm_max=1 prewarm_idle_s=5 force_strategy=auto shard_chunk_min=3 shard_chunk_max=8 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
21:19:22.911 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=warm host=188.114.99.0 net=wlan0|wifi warmed=2 pool=1
```

## Errors (20)
```text
21:13:56.588 [XRAY][ERROR] [Xray] 2026/12/28 20:13:56.587201 [Info] [3079768254] app/proxyman/inbound: connection ends > proxy/socks: failed to read request > proxy/socks: failed to read request > EOF
21:13:56.591 [XRAY][ERROR] [Xray] 2026/12/28 20:13:56.587131 from tcp:127.0.0.1:53478 rejected  proxy/socks: failed to read request > EOF
21:13:57.515 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=1/3 duration_ms=562 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
21:13:57.519 [XRAY][ERROR] [Xray] 2026/12/28 20:13:57.510275 [Info] [1927222933] transport/internet/splithttp: failed to GET https://proxy.csctvawtfagent.com/vless-sv/ > Get "https://proxy.csctvawtfagent.com/vless-sv/53ced91c-2823-4224-8ab7-1cfdcf9ee405": tls: server did not echo the legacy session ID
21:16:09.164 [XRAY][ERROR] [Xray] 2026/12/28 20:16:09.162672 [Info] [65733655] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > stream error: stream ID 5; INTERNAL_ERROR; received from peer
21:16:14.074 [XRAY][ERROR] [Xray] 2026/12/28 20:16:14.072481 [Info] [1117451587] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > stream error: stream ID 5; INTERNAL_ERROR; received from peer
21:16:22.306 [XRAY][ERROR] [Xray] 2026/12/28 20:16:22.293741 [Info] [867435057] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > stream error: stream ID 1; INTERNAL_ERROR; received from peer
21:16:22.334 [XRAY][ERROR] [Xray] 2026/12/28 20:16:22.293957 [Info] [3774335692] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > stream error: stream ID 19; INTERNAL_ERROR; received from peer
21:16:22.343 [XRAY][ERROR] [Xray] 2026/12/28 20:16:22.294034 [Info] [646309884] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > stream error: stream ID 97; INTERNAL_ERROR; received from peer
21:16:22.350 [XRAY][ERROR] [Xray] 2026/12/28 20:16:22.294077 [Info] [4156543446] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > stream error: stream ID 13; INTERNAL_ERROR; received from peer
21:16:22.402 [XRAY][ERROR] [Xray] 2026/12/28 20:16:22.399837 [Info] [529241047] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > stream error: stream ID 187; INTERNAL_ERROR; received from peer
21:16:22.407 [XRAY][ERROR] [Xray] 2026/12/28 20:16:22.400229 [Info] [1924771857] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > stream error: stream ID 85; INTERNAL_ERROR; received from peer
21:16:38.068 [XRAY][ERROR] [Xray] 2026/12/28 20:16:38.066213 [Info] [3830506511] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > stream error: stream ID 1; INTERNAL_ERROR; received from peer
21:16:55.776 [XRAY][ERROR] [Xray] 2026/12/28 20:16:55.774987 [Info] [2764535494] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > stream error: stream ID 1; INTERNAL_ERROR; received from peer
21:17:00.010 [XRAY][ERROR] [Xray] 2026/12/28 20:17:00.005720 [Info] [1387282084] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > stream error: stream ID 3; INTERNAL_ERROR; received from peer
21:17:02.119 [XRAY][ERROR] [Xray] 2026/12/28 20:17:02.115041 [Info] [1693402720] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > stream error: stream ID 25; INTERNAL_ERROR; received from peer
21:18:33.982 [XRAY][ERROR] [Xray] 2026/12/28 20:18:33.980487 [Info] [2078403130] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > stream error: stream ID 101; INTERNAL_ERROR; received from peer
21:19:12.395 [XRAY][ERROR] [Xray] 2026/12/28 20:19:12.393677 [Info] [3805687120] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > write tcp 127.0.0.1:1825->127.0.0.1:53672: write: broken pipe
21:19:16.693 [XRAY][ERROR] [Xray] 2026/12/28 20:19:16.692831 [Info] [404543415] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > write tcp 127.0.0.1:1825->127.0.0.1:53680: write: broken pipe
21:19:19.571 [XRAY][ERROR] [Xray] 2026/12/28 20:19:19.570655 [Info] [2357041628] transport/internet/splithttp: failed to GET https://proxy.csctvawtfagent.com/vless-sv/ > Get "https://proxy.csctvawtfagent.com/vless-sv/ec64a56d-058a-4f20-9d72-c08be5b50b8c": context canceled
```
