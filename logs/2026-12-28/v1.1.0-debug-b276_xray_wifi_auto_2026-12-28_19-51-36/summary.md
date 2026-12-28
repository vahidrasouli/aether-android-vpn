# Diagnostic Session Summary

## Active Core & Session
- **Core**: `xray` (v`v26.12.22`)
- **Tunnel Chain**: `TUN (172.19.0.1) -> HEV -> Xray (127.0.0.1:1825) -> vless (tcp+tls)`
- **Outbound Protocol / Transport**: `vless (tcp+tls)`
- **Profile**: `F&F US 🇺🇸 | @Raydikalx | 92B1A9 | 5dbcc3`
- **Build**: `v1.1.0-debug-b276` (`1.1.0-debug-b276`)
- **Device**: Android API `28` / ABI `arm64-v8a`
- **Network**: `wifi` | iface=`wlan0` | MTU=`1500`
- **DPI Evasion Spec**: mode=`Decoy SNI (chatgpt.com, swap, TTL 10)` force_strategy=`auto` method=`swap` sni=`chatgpt.com` ttl=`10` drop=`auto` dns_redirect=`false`
- **Session Start (UTC)**: `2026-12-28T19:46:16Z`
- **Session End (UTC)**: `2026-12-28T19:51:35Z`
- **Duration**: `5m 18s`

## Aggregated Counters
| Metric | Count |
|---|---|
| `ssl-fail` | 6 |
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
| `188.114.99.0` | `ttl` | `10` | `0` | `0` |

## Top Repeated Destinations
- `188.114.99.0:443` — 145x
- `149.154.167.92:443` — 18x
- `127.0.0.1:1825` — 16x
- `149.154.165.136:443` — 6x
- `1.1.1.1:443` — 4x

## Updater (Last 5)
```text
20:46:16.923 [APP][UPDATER] [Updater] PackageInstaller update committed successfully
20:46:19.146 [APP][UPDATER] [Updater] App updated to v1.1.0-debug-b276; relaunching MainActivity
```

## DPI_EVASION Timeline (100 events)
```text
20:47:52.693 [XRAY][DPI_EVASION] [Xray] Starting xray-core on 127.0.0.1:1825 [dpiEvasion=Decoy SNI (chatgpt.com, swap, TTL 10)] [iface=wlan0 netType=wifi epoch=1]
20:47:53.425 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=loaded-spec epoch=0 iface=wlan0 loaded mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=auto strict=false dns_redirect=false
20:47:53.483 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=planner epoch=0 iface=wlan0 key=ab7b683b chosen=decoy reason=cold_start cooldowns=0
20:47:53.487 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
20:47:53.492 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=1 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto
20:47:53.497 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=1 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=auto shard_chunk_min=3 shard_chunk_max=32 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
20:47:53.579 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
20:47:53.587 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
20:47:53.623 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=40 settle_ms=38 settle_capped=false rtt_ms=155 pre_ms=1 post_ms=39 wmem_ms=0
20:47:53.640 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=1 tcp=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl path=memfd+ttl real_bytes=1596 swap_ms=40 settle_ms=38
20:47:53.737 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
20:47:53.741 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=planner epoch=0 iface=wlan0 key=ab7b683b chosen=decoy reason=cold_start cooldowns=0
20:47:53.744 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
20:47:53.747 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=2 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto
20:47:53.751 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=2 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=auto shard_chunk_min=3 shard_chunk_max=32 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
20:47:53.756 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
20:47:53.779 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=35 settle_ms=34 settle_capped=false rtt_ms=139 pre_ms=0 post_ms=35 wmem_ms=0
20:47:53.782 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=2 tcp=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl path=memfd+ttl real_bytes=1596 swap_ms=35 settle_ms=34
20:47:53.875 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=294 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=neither
20:47:53.878 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 net_type=wifi conn_id=1 dst_ip=188.114.99.0 real_sni=proxy.csctvawtfagent.com decoy_sni=chatgpt.com path=memfd+ttl eff_ttl=10 hops=14 swap_ms=40 settle_ms=38 rx_bytes=1792 rst=false match=neither err_class=eof rtt_ms=135 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=0 reason=eof
20:47:53.888 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=1 dst_ip=188.114.99.0 real_sni=proxy.csctvawtfagent.com drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1603 rx_bytes=1792 duration_ms=393 stage=unverified_handshake_close err=io.EOF
20:47:54.046 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=259 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
20:47:54.082 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
20:47:54.086 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=planner epoch=0 iface=wlan0 key=ab7b683b chosen=decoy reason=cold_start cooldowns=0
20:47:54.089 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
20:47:54.093 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=3 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto
20:47:54.096 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=3 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=auto shard_chunk_min=3 shard_chunk_max=32 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
20:47:54.101 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
20:47:54.122 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=36 settle_ms=34 settle_capped=false rtt_ms=139 pre_ms=0 post_ms=36 wmem_ms=0
20:47:54.126 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=3 tcp=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl path=memfd+ttl real_bytes=1596 swap_ms=36 settle_ms=34
20:47:54.354 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=267 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
20:47:54.361 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
20:47:54.368 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=planner epoch=0 iface=wlan0 key=ab7b683b chosen=decoy reason=cold_start cooldowns=0
20:47:54.375 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
20:47:54.392 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=4 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto
20:47:54.399 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=4 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=auto shard_chunk_min=3 shard_chunk_max=32 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
20:47:54.406 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
20:47:54.419 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=37 settle_ms=36 settle_capped=false rtt_ms=145 pre_ms=0 post_ms=37 wmem_ms=0
20:47:54.425 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=4 tcp=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl path=memfd+ttl real_bytes=1596 swap_ms=37 settle_ms=36
20:47:54.646 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=280 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
20:47:55.225 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
20:47:55.242 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=planner epoch=0 iface=wlan0 key=ab7b683b chosen=decoy reason=cold_start cooldowns=0
20:47:55.254 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=measured
20:47:55.261 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=5 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto
20:47:55.275 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=5 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=auto shard_chunk_min=3 shard_chunk_max=32 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
20:47:55.285 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=warm host=188.114.99.0 net=wlan0|wifi warmed=1 pool=1
20:48:01.550 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=hops-measured epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com cfg_ttl=10 measured=14 ceiling=10 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached prev_ttl=10
20:48:01.554 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=hops-measured epoch=0 iface=wlan0 hops host=188.114.99.0 measured=14 eff_ttl=10 mark=0
20:50:25.268 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=5 dst_ip=188.114.99.0 real_sni=- drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=0 rx_bytes=0 duration_ms=150040 stage=no_attempt_close err=clean_close
20:50:25.286 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=discard host=188.114.99.0 net=wlan0|wifi closed=1 discard_ttl=1 discard_net=0 discard_state=0 discard_ssl_fail=0 discard_mismatch=0
20:50:25.413 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=planner epoch=0 iface=wlan0 key=ab7b683b chosen=decoy reason=cold_start cooldowns=0
20:50:25.423 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=measured
20:50:25.440 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=6 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto
20:50:25.443 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=6 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=auto shard_chunk_min=3 shard_chunk_max=32 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
20:50:25.525 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
20:50:25.556 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=30 settle_ms=29 settle_capped=false rtt_ms=137 pre_ms=0 post_ms=30 wmem_ms=0
20:50:25.559 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=6 tcp=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl path=memfd+ttl real_bytes=1596 swap_ms=30 settle_ms=29
20:50:25.809 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=254 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
20:50:27.787 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=planner epoch=0 iface=wlan0 key=ab7b683b chosen=decoy reason=cold_start cooldowns=0
20:50:27.790 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=measured
20:50:27.799 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=7 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=auto shard_chunk_min=3 shard_chunk_max=32 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
20:50:27.805 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=warm host=188.114.99.0 net=wlan0|wifi warmed=2 pool=1
20:50:34.595 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=7 dst_ip=188.114.99.0 real_sni=- drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=0 rx_bytes=0 duration_ms=6787 stage=no_attempt_close err=clean_close
20:50:34.607 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=discard host=188.114.99.0 net=wlan0|wifi closed=1 discard_ttl=2 discard_net=0 discard_state=0 discard_ssl_fail=0 discard_mismatch=0
20:50:34.669 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=planner epoch=0 iface=wlan0 key=ab7b683b chosen=decoy reason=cold_start cooldowns=0
20:50:34.670 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=measured
20:50:34.671 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=8 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=auto shard_chunk_min=3 shard_chunk_max=32 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
20:50:34.674 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
20:50:44.732 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 tcp=188.114.99.0:443 sni=chatgpt.com drop=ttl ttl=10 rx=5903 tx=3154 dur_ms=10055 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=0 reason=short_confirmed_close
20:50:44.740 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=8 dst_ip=188.114.99.0 real_sni=proxy.csctvawtfagent.com drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=3154 rx_bytes=5903 duration_ms=10057 stage=short_confirmed_close err=short_confirmed_close
20:50:44.822 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=planner epoch=0 iface=wlan0 key=ab7b683b chosen=decoy reason=cold_start cooldowns=0
20:50:44.825 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=measured
20:50:44.828 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 cid=9 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto count=3 suppressed=2 iface=wlan0
20:50:44.834 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=9 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=auto shard_chunk_min=3 shard_chunk_max=32 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
20:50:44.841 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
20:50:44.861 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 swap_ms=34 settle_ms=33 settle_capped=false rtt_ms=135 pre_ms=0 post_ms=34 wmem_ms=0 count=2 suppressed=1 iface=wlan0
20:50:44.864 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 fired cid=9 tcp=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl path=memfd+ttl real_bytes=1596 swap_ms=34 settle_ms=33 count=2 suppressed=1 iface=wlan0
20:50:45.081 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 first_rx_ms=254 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real count=2 suppressed=1 iface=wlan0
20:50:46.191 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=planner epoch=0 iface=wlan0 key=ab7b683b chosen=decoy reason=cold_start cooldowns=0
20:50:46.194 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=measured
20:50:46.198 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=10 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=auto shard_chunk_min=3 shard_chunk_max=32 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
20:50:46.202 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=warm host=188.114.99.0 net=wlan0|wifi warmed=3 pool=1
20:50:59.187 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=10 dst_ip=188.114.99.0 real_sni=- drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=0 rx_bytes=0 duration_ms=12964 stage=no_attempt_close err=clean_close
20:50:59.192 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=discard host=188.114.99.0 net=wlan0|wifi closed=1 discard_ttl=3 discard_net=0 discard_state=0 discard_ssl_fail=0 discard_mismatch=0
20:50:59.276 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=planner epoch=0 iface=wlan0 key=ab7b683b chosen=decoy reason=cold_start cooldowns=0
20:50:59.280 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=measured
20:50:59.287 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 cid=11 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto count=2 suppressed=1 iface=wlan0
20:50:59.295 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=11 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=auto shard_chunk_min=3 shard_chunk_max=32 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
20:50:59.300 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
20:50:59.327 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=43 settle_ms=41 settle_capped=false rtt_ms=166 pre_ms=0 post_ms=42 wmem_ms=0
20:50:59.335 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=11 tcp=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl path=memfd+ttl real_bytes=1596 swap_ms=43 settle_ms=41
20:50:59.560 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=275 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
20:51:04.262 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=planner epoch=0 iface=wlan0 key=ab7b683b chosen=decoy reason=cold_start cooldowns=0
20:51:04.265 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=measured
20:51:04.269 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=12 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=auto shard_chunk_min=3 shard_chunk_max=32 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
20:51:04.274 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=warm host=188.114.99.0 net=wlan0|wifi warmed=4 pool=1
20:51:05.742 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=11 dst_ip=188.114.99.0 real_sni=proxy.csctvawtfagent.com drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=3665 rx_bytes=6325 duration_ms=6447 stage=confirmed_close err=clean_close
20:51:05.747 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=hit host=188.114.99.0 net=wlan0|wifi hits=1 misses=8 hit_rate=0.11 pool=0 discard_ttl=3 discard_net=0 discard_state=0 discard_ssl_fail=0 discard_mismatch=0
20:51:05.749 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
20:51:20.934 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=3 dst_ip=188.114.99.0 real_sni=proxy.csctvawtfagent.com drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=111268 rx_bytes=372711 duration_ms=206851 stage=confirmed_close err=clean_close
```

## Errors (27)
```text
20:47:52.819 [XRAY][ERROR] [Xray] 2026/12/28 19:47:52.818302 [Info] [2928747162] app/proxyman/inbound: connection ends > proxy/socks: failed to read request > proxy/socks: failed to read request > EOF
20:47:52.821 [XRAY][ERROR] [Xray] 2026/12/28 19:47:52.818442 from tcp:127.0.0.1:52454 rejected  proxy/socks: failed to read request > EOF
20:47:53.887 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=1/3 duration_ms=605 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
20:47:53.897 [XRAY][ERROR] [Xray] 2026/12/28 19:47:53.876432 [Info] [3110929353] transport/internet/splithttp: failed to GET https://proxy.csctvawtfagent.com/vless-sv/ > Get "https://proxy.csctvawtfagent.com/vless-sv/468a5a47-0f76-4d29-ae6f-157cea6bcd76": tls: server did not echo the legacy session ID
20:49:17.765 [XRAY][ERROR] [Xray] 2026/12/28 19:49:17.763916 [Info] [1161838008] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > write tcp 127.0.0.1:1825->127.0.0.1:52606: write: broken pipe
20:49:34.252 [XRAY][ERROR] [Xray] 2026/12/28 19:49:34.251051 [Info] [3818659343] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > write tcp 127.0.0.1:1825->127.0.0.1:52668: write: broken pipe
20:49:34.326 [XRAY][ERROR] [Xray] 2026/12/28 19:49:34.321477 [Info] [3879335078] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > write tcp 127.0.0.1:1825->127.0.0.1:52656: write: broken pipe
20:49:36.621 [XRAY][ERROR] [Xray] 2026/12/28 19:49:36.621027 [Info] [2082571143] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > write tcp 127.0.0.1:1825->127.0.0.1:52624: write: broken pipe
20:49:46.395 [XRAY][ERROR] [Xray] 2026/12/28 19:49:46.390870 [Info] [2281470646] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > write tcp 127.0.0.1:1825->127.0.0.1:52684: write: broken pipe
20:49:57.829 [XRAY][ERROR] [Xray] 2026/12/28 19:49:57.827841 [Info] [3853792279] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > write tcp 127.0.0.1:1825->127.0.0.1:52694: write: broken pipe
20:50:02.923 [XRAY][ERROR] [Xray] 2026/12/28 19:50:02.921571 [Info] [1387882448] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > stream error: stream ID 9; INTERNAL_ERROR; received from peer
20:50:04.412 [XRAY][ERROR] [Xray] 2026/12/28 19:50:04.410265 [Info] [2823158629] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > stream error: stream ID 1; INTERNAL_ERROR; received from peer
20:50:06.835 [XRAY][ERROR] [Xray] 2026/12/28 19:50:06.834336 [Info] [1286749220] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > write tcp 127.0.0.1:1825->127.0.0.1:52702: write: broken pipe
20:50:09.885 [XRAY][ERROR] [Xray] 2026/12/28 19:50:09.884151 [Info] [104455920] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > stream error: stream ID 1; INTERNAL_ERROR; received from peer
20:50:17.373 [XRAY][ERROR] [Xray] 2026/12/28 19:50:17.372981 [Info] [1023742746] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > write tcp 127.0.0.1:1825->127.0.0.1:52728: write: broken pipe
20:50:24.413 [XRAY][ERROR] [Xray] 2026/12/28 19:50:24.410941 [Info] [72458960] transport/internet/splithttp: failed to GET https://proxy.csctvawtfagent.com/vless-sv/ > Get "https://proxy.csctvawtfagent.com/vless-sv/0b2391bc-4cb8-482e-beb7-c5cdc0dce90b": context canceled
20:50:26.199 [XRAY][ERROR] [Xray] 2026/12/28 19:50:26.190131 [Info] [1982805132] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > write tcp 127.0.0.1:1825->127.0.0.1:52746: write: broken pipe
20:50:31.818 [XRAY][ERROR] [Xray] 2026/12/28 19:50:31.813955 [Info] [3943012368] transport/internet/splithttp: failed to GET https://proxy.csctvawtfagent.com/vless-sv/ > Get "https://proxy.csctvawtfagent.com/vless-sv/28ca9d71-9266-4a38-8be5-b567dad52909": context canceled
20:50:35.458 [XRAY][ERROR] [Xray] 2026/12/28 19:50:35.457810 [Info] [953225585] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > write tcp 127.0.0.1:1825->127.0.0.1:52774: write: broken pipe
20:50:39.585 [XRAY][ERROR] [Xray] 2026/12/28 19:50:39.576219 [Info] [1378582861] transport/internet/splithttp: failed to GET https://proxy.csctvawtfagent.com/vless-sv/ > Get "https://proxy.csctvawtfagent.com/vless-sv/f0e9e037-a8d8-43fb-887e-533a87d4a81f": context canceled
20:50:49.244 [XRAY][ERROR] [Xray] 2026/12/28 19:50:49.243565 [Info] [3629852976] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > stream error: stream ID 9; INTERNAL_ERROR; received from peer
20:50:55.024 [XRAY][ERROR] [Xray] 2026/12/28 19:50:55.023283 [Info] [1652442905] transport/internet/splithttp: failed to GET https://proxy.csctvawtfagent.com/vless-sv/ > Get "https://proxy.csctvawtfagent.com/vless-sv/62b68291-ed8e-4aee-9823-4309f6089961": context canceled
20:50:55.420 [XRAY][ERROR] [Xray] 2026/12/28 19:50:55.419464 [Info] [2722122994] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > stream error: stream ID 69; INTERNAL_ERROR; received from peer
20:51:04.169 [XRAY][ERROR] [Xray] 2026/12/28 19:51:04.157094 [Info] [1386997040] transport/internet/splithttp: failed to GET https://proxy.csctvawtfagent.com/vless-sv/ > Get "https://proxy.csctvawtfagent.com/vless-sv/2ce9ee08-89a4-4093-b793-8864f6d97886": context canceled
20:51:20.937 [XRAY][ERROR] [Xray] 2026/12/28 19:51:20.934043 [Info] [1955416619] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > stream error: stream ID 15; INTERNAL_ERROR; received from peer
20:51:20.942 [XRAY][ERROR] [Xray] 2026/12/28 19:51:20.941087 [Info] [3412141386] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > stream error: stream ID 415; INTERNAL_ERROR; received from peer
20:51:24.507 [XRAY][ERROR] [Xray] 2026/12/28 19:51:24.498229 [Info] [3683647195] transport/internet/splithttp: failed to GET https://proxy.csctvawtfagent.com/vless-sv/ > Get "https://proxy.csctvawtfagent.com/vless-sv/91772eb2-4b52-4ba9-9597-8ea46449dde6": context canceled
```
