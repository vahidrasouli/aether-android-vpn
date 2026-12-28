# Diagnostic Session Summary

## Active Core & Session
- **Core**: `xray` (v`v26.12.22`)
- **Tunnel Chain**: `TUN (172.19.0.1) -> HEV -> Xray (127.0.0.1:1825) -> vless (tcp+tls)`
- **Outbound Protocol / Transport**: `vless (tcp+tls)`
- **Profile**: `F&F US 🇺🇸 | @Raydikalx | 92B1A9 | 5dbcc3`
- **Build**: `v1.1.0-debug-b270` (`1.1.0-debug-b270`)
- **Device**: Android API `28` / ABI `arm64-v8a`
- **Network**: `wifi` | iface=`wlan0` | MTU=`1500`
- **DPI Evasion Spec**: mode=`Decoy SNI (chatgpt.com, swap, TTL 10)` force_strategy=`combo` method=`swap` sni=`chatgpt.com` ttl=`10` drop=`auto` dns_redirect=`false`
- **Session Start (UTC)**: `2026-12-28T14:47:24Z`
- **Session End (UTC)**: `2026-12-28T14:52:30Z`
- **Duration**: `5m 6s`

## Aggregated Counters
| Metric | Count |
|---|---|
| `ssl-fail` | 4 |
| `no-answer` | 2 |
| `eof-step` | 0 |
| `eof-reset` | 0 |
| `settle-cap` | 8 |
| `fallback-drop` | 0 |
| `eof_cooldown` | 0 |
| `reached` | 0 |
| `fallback-plain` | 4 |
| `churn` | 0 |
| `redirects_10s (peak)` | 0 |

## Per-Host End-of-Session State
| Host | Drop | eff_ttl | ttl_fails | ipopt_fails |
|---|---|---|---|---|
| `188.114.99.0` | `combo` | `10` | `0` | `0` |

## Top Repeated Destinations
- `188.114.99.0:443` — 159x
- `149.154.165.136:443` — 18x
- `127.0.0.1:1825` — 14x
- `149.154.167.92:5222` — 6x
- `149.154.167.92:443` — 6x

## Updater (Last 5)
```text
15:47:24.328 [APP][UPDATER] [Updater] App updated to v1.1.0-debug-b270; relaunching MainActivity
```

## DPI_EVASION Timeline (84 events)
```text
15:48:22.477 [XRAY][DPI_EVASION] [Xray] Starting xray-core on 127.0.0.1:1825 [dpiEvasion=Decoy SNI (chatgpt.com, swap, TTL 10)] [iface=wlan0 netType=wifi epoch=1]
15:48:23.310 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=loaded-spec epoch=0 iface=wlan0 loaded mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=auto strict=false dns_redirect=false
15:48:23.681 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=25 ceiling=23 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
15:48:23.691 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=1 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto
15:48:23.696 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=1 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=combo shard_chunk_min=3 shard_chunk_max=8 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
15:48:23.701 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
15:48:23.707 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=52 settle_ms=50 settle_capped=true rtt_ms=404 pre_ms=1 post_ms=50 wmem_ms=1
15:48:23.715 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=shard epoch=0 iface=wlan0 segments=2 prefix_bytes=10 pacing_ms=4 forced=true
15:48:23.735 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
15:48:23.833 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
15:48:23.837 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=25 ceiling=23 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
15:48:23.841 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=2 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto
15:48:23.877 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=2 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=combo shard_chunk_min=3 shard_chunk_max=8 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
15:48:23.898 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
15:48:23.920 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=51 settle_ms=50 settle_capped=true rtt_ms=401 pre_ms=0 post_ms=51 wmem_ms=0
15:48:23.930 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=shard epoch=0 iface=wlan0 segments=3 prefix_bytes=10 pacing_ms=12 forced=true
15:48:24.039 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
15:48:24.044 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=25 ceiling=23 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
15:48:24.048 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=3 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto
15:48:24.052 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=3 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=combo shard_chunk_min=3 shard_chunk_max=8 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
15:48:24.056 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
15:48:24.067 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=445 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
15:48:24.078 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=35 settle_ms=34 settle_capped=false rtt_ms=136 pre_ms=0 post_ms=35 wmem_ms=0
15:48:24.084 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=shard epoch=0 iface=wlan0 segments=2 prefix_bytes=10 pacing_ms=5 forced=true
15:48:24.092 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 tcp=188.114.99.0:443 sni=chatgpt.com drop=combo ttl=10 rx=5078 tx=1636 dur_ms=519 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=0 reason=short_confirmed_close
15:48:24.100 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=1 dst_ip=188.114.99.0 real_sni=chatgpt.com drop_mode=combo cfg_ttl=10 eff_ttl=10 measured_hops=25 tx_bytes=1636 rx_bytes=5078 duration_ms=519 stage=short_confirmed_close err=short_confirmed_close
15:48:24.148 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=309 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
15:48:24.244 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
15:48:24.253 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=25 ceiling=23 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
15:48:24.265 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=4 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto
15:48:24.280 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=4 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=combo shard_chunk_min=3 shard_chunk_max=8 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
15:48:24.296 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
15:48:24.310 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=51 settle_ms=50 settle_capped=true rtt_ms=221 pre_ms=0 post_ms=51 wmem_ms=0
15:48:24.319 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=shard epoch=0 iface=wlan0 segments=3 prefix_bytes=10 pacing_ms=15 forced=true
15:48:24.514 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=settle-cap epoch=0 iface=wlan0 transient no-answer ignored tcp=188.114.99.0:443 sni=chatgpt.com drop=combo ttl=10 settle_capped=true grace=true suppressed=1/2
15:48:24.521 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 net_type=wifi conn_id=4 dst_ip=188.114.99.0 real_sni=chatgpt.com decoy_sni=chatgpt.com path=memfd+ttl+shard eff_ttl=10 hops=25 swap_ms=51 settle_ms=50 rx_bytes=0 rst=false match=none err_class=eof rtt_ms=183 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=0 reason=eof
15:48:24.527 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=4 dst_ip=188.114.99.0 real_sni=chatgpt.com drop_mode=combo cfg_ttl=10 eff_ttl=10 measured_hops=25 tx_bytes=1606 rx_bytes=0 duration_ms=219 stage=no_answer_close err=io.EOF
15:48:24.545 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=493 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
15:48:24.552 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 tcp=188.114.99.0:443 sni=chatgpt.com drop=combo ttl=10 rx=5077 tx=1636 dur_ms=512 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=0 reason=short_confirmed_close
15:48:24.556 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 iface=wlan0 net_type=wifi host=188.114.99.0 sni=chatgpt.com ttl_s=90 reason=short_confirmed_close
15:48:24.560 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=3 dst_ip=188.114.99.0 real_sni=chatgpt.com drop_mode=combo cfg_ttl=10 eff_ttl=10 measured_hops=25 tx_bytes=1636 rx_bytes=5077 duration_ms=512 stage=short_confirmed_close err=short_confirmed_close
15:48:24.655 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 iface=wlan0 comp=fallback-plain host=188.114.99.0 sni=chatgpt.com iface=wlan0 net_type=wifi reason=short_confirmed_close ttl_s=90
15:48:24.658 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=0 dst_ip=188.114.99.0 real_sni=- drop_mode=plain cfg_ttl=10 eff_ttl=0 measured_hops=0 tx_bytes=0 rx_bytes=0 duration_ms=0 stage=wrap_bypass err=plain_fallback:short_confirmed_close
15:48:46.889 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 iface=wlan0 comp=fallback-plain host=188.114.99.0 sni=chatgpt.com iface=wlan0 net_type=wifi reason=short_confirmed_close ttl_s=90
15:48:46.898 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=0 dst_ip=188.114.99.0 real_sni=- drop_mode=plain cfg_ttl=10 eff_ttl=0 measured_hops=0 tx_bytes=0 rx_bytes=0 duration_ms=0 stage=wrap_bypass err=plain_fallback:short_confirmed_close
15:49:31.511 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 iface=wlan0 comp=fallback-plain host=188.114.99.0 sni=chatgpt.com iface=wlan0 net_type=wifi reason=short_confirmed_close ttl_s=90
15:49:31.522 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=0 dst_ip=188.114.99.0 real_sni=- drop_mode=plain cfg_ttl=10 eff_ttl=0 measured_hops=0 tx_bytes=0 rx_bytes=0 duration_ms=0 stage=wrap_bypass err=plain_fallback:short_confirmed_close
15:50:18.903 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=combo cfg_ttl=10 measured=25 ceiling=23 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
15:50:18.905 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=5 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=combo cfg_drop=auto
15:50:18.908 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=5 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=combo shard_chunk_min=3 shard_chunk_max=8 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
15:50:18.912 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
15:50:18.914 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=combo cfg_ttl=10 measured=25 ceiling=23 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
15:50:18.916 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=6 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=combo shard_chunk_min=3 shard_chunk_max=8 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
15:50:18.919 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
15:50:18.942 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=35 settle_ms=34 settle_capped=false rtt_ms=136 pre_ms=0 post_ms=35 wmem_ms=0
15:50:18.956 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=shard epoch=0 iface=wlan0 segments=3 prefix_bytes=10 pacing_ms=13 forced=true
15:50:18.961 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=shard epoch=0 iface=wlan0 segments=3 prefix_bytes=10 pacing_ms=13 forced=true
15:50:19.174 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=267 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
15:50:19.209 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=295 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
15:51:55.645 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=combo cfg_ttl=10 measured=25 ceiling=23 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
15:51:55.654 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 cid=7 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=combo cfg_drop=auto count=2 suppressed=1 iface=wlan0
15:51:55.664 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=7 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=combo shard_chunk_min=3 shard_chunk_max=8 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
15:51:55.691 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
15:51:55.727 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 swap_ms=35 settle_ms=34 settle_capped=false rtt_ms=136 pre_ms=0 post_ms=35 wmem_ms=0 count=2 suppressed=1 iface=wlan0
15:51:55.737 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=shard epoch=0 iface=wlan0 segments=2 prefix_bytes=10 pacing_ms=8 forced=true
15:51:56.045 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=354 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
15:52:04.607 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=7 dst_ip=188.114.99.0 real_sni=chatgpt.com drop_mode=combo cfg_ttl=10 eff_ttl=10 measured_hops=25 tx_bytes=4165 rx_bytes=7254 duration_ms=8879 stage=confirmed_close err=clean_close
15:52:04.659 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=combo cfg_ttl=10 measured=25 ceiling=23 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
15:52:04.661 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=8 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=combo shard_chunk_min=3 shard_chunk_max=8 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
15:52:04.664 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
15:52:04.711 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=shard epoch=0 iface=wlan0 segments=3 prefix_bytes=10 pacing_ms=8 forced=true
15:52:05.337 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=combo cfg_ttl=10 measured=25 ceiling=23 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
15:52:05.340 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=9 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=combo shard_chunk_min=3 shard_chunk_max=8 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
15:52:05.352 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
15:52:05.397 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=shard epoch=0 iface=wlan0 segments=2 prefix_bytes=10 pacing_ms=8 forced=true
15:52:10.821 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 tcp=188.114.99.0:443 sni=chatgpt.com drop=combo ttl=10 rx=6064 tx=3488 dur_ms=6148 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=0 reason=short_confirmed_close
15:52:10.825 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=8 dst_ip=188.114.99.0 real_sni=chatgpt.com drop_mode=combo cfg_ttl=10 eff_ttl=10 measured_hops=25 tx_bytes=3488 rx_bytes=6064 duration_ms=6148 stage=short_confirmed_close err=short_confirmed_close
15:52:10.918 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=combo cfg_ttl=10 measured=25 ceiling=23 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
15:52:10.923 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 cid=10 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=combo cfg_drop=auto count=3 suppressed=2 iface=wlan0
15:52:10.927 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=10 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=combo shard_chunk_min=3 shard_chunk_max=8 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
15:52:10.932 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
15:52:10.955 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 swap_ms=37 settle_ms=35 settle_capped=false rtt_ms=143 pre_ms=0 post_ms=37 wmem_ms=0 count=3 suppressed=2 iface=wlan0
15:52:10.959 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=shard epoch=0 iface=wlan0 segments=2 prefix_bytes=10 pacing_ms=4 forced=true
15:52:11.336 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 first_rx_ms=419 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real count=3 suppressed=2 iface=wlan0
```

## Errors (48)
```text
15:48:22.697 [XRAY][ERROR] [Xray] 2026/12/28 14:48:22.696159 from tcp:127.0.0.1:52122 rejected  proxy/socks: failed to read request > EOF
15:48:22.701 [XRAY][ERROR] [Xray] 2026/12/28 14:48:22.696247 [Info] [1298176978] app/proxyman/inbound: connection ends > proxy/socks: failed to read request > proxy/socks: failed to read request > EOF
15:48:24.096 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=1/3 duration_ms=899 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
15:48:24.106 [XRAY][ERROR] [Xray] 2026/12/28 14:48:24.092375 [Info] [3767330258] transport/internet/splithttp: failed to GET https://proxy.csctvawtfagent.com/vless-sv/ > Get "https://proxy.csctvawtfagent.com/vless-sv/02586267-7bef-424b-bbf7-72b47743cf47": local error: tls: bad record MAC
15:48:24.534 [XRAY][ERROR] [Xray] 2026/12/28 14:48:24.464432 [Info] [3767330258] transport/internet/splithttp: failed to send upload > context canceled
15:48:24.563 [XRAY][ERROR] [Xray] 2026/12/28 14:48:24.560172 [Info] [1276618107] transport/internet/splithttp: failed to GET https://proxy.csctvawtfagent.com/vless-sv/ > Get "https://proxy.csctvawtfagent.com/vless-sv/cd3d0ede-f692-45d4-a302-74fdb0352e25": local error: tls: bad record MAC
15:48:24.685 [XRAY][ERROR] [Xray] 2026/12/28 14:48:24.659836 [Info] [1276618107] transport/internet/splithttp: failed to send upload > dial tcp 188.114.99.0:443: operation was canceled
15:48:42.681 [XRAY][ERROR] [Xray] 2026/12/28 14:48:42.678431 [Info] [1706578495] transport/internet/splithttp: failed to GET https://proxy.csctvawtfagent.com/vless-sv/ > Get "https://proxy.csctvawtfagent.com/vless-sv/22e14039-fa98-42a1-ac82-9ae5da7cba33": context canceled
15:48:47.722 [XRAY][ERROR] [Xray] 2026/12/28 14:48:47.720651 [Info] [3008250365] transport/internet/splithttp: failed to GET https://proxy.csctvawtfagent.com/vless-sv/ > Get "https://proxy.csctvawtfagent.com/vless-sv/4d75eda7-b81e-4a64-a1b8-adbddf245aab": context canceled
15:49:04.271 [XRAY][ERROR] [Xray] 2026/12/28 14:49:04.269508 [Info] [1971008777] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/82834cb7-8eda-427f-a5b7-893583a473c9/3": context canceled
15:49:04.276 [XRAY][ERROR] [Xray] 2026/12/28 14:49:04.269698 [Info] [3513674077] transport/internet/splithttp: failed to GET https://proxy.csctvawtfagent.com/vless-sv/ > Get "https://proxy.csctvawtfagent.com/vless-sv/be9b09d7-1104-4692-b0d8-6555665ed62b": context canceled
15:49:04.281 [XRAY][ERROR] [Xray] 2026/12/28 14:49:04.269758 [Info] [3008250365] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/4d75eda7-b81e-4a64-a1b8-adbddf245aab/1": context canceled
15:49:04.288 [XRAY][ERROR] [Xray] 2026/12/28 14:49:04.269789 [Info] [3513674077] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/be9b09d7-1104-4692-b0d8-6555665ed62b/0": context canceled
15:49:04.292 [XRAY][ERROR] [Xray] 2026/12/28 14:49:04.270025 [Info] [3008250365] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/4d75eda7-b81e-4a64-a1b8-adbddf245aab/0": context canceled
15:49:04.298 [XRAY][ERROR] [Xray] 2026/12/28 14:49:04.270099 [Info] [1706578495] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/22e14039-fa98-42a1-ac82-9ae5da7cba33/0": context canceled
15:49:27.549 [XRAY][ERROR] [Xray] 2026/12/28 14:49:27.546689 [Info] [2763682721] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > http2: client connection lost
15:49:27.566 [XRAY][ERROR] [Xray] 2026/12/28 14:49:27.551429 [Info] [2763682721] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/faf015d7-74f3-43c4-920f-f11a3bdc442a/2": http2: client connection lost
15:49:27.574 [XRAY][ERROR] [Xray] 2026/12/28 14:49:27.551639 [Info] [2763682721] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/faf015d7-74f3-43c4-920f-f11a3bdc442a/3": http2: client connection lost
15:49:28.384 [XRAY][ERROR] [Xray] 2026/12/28 14:49:28.382350 [Info] [2818873858] transport/internet/splithttp: failed to GET https://proxy.csctvawtfagent.com/vless-sv/ > Get "https://proxy.csctvawtfagent.com/vless-sv/ebb57295-231f-4c34-ae92-3cf7f8393094": context canceled
15:49:31.460 [XRAY][ERROR] [Xray] 2026/12/28 14:49:31.408894 [Info] [2818873858] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/ebb57295-231f-4c34-ae92-3cf7f8393094/0": context canceled
15:50:10.372 [XRAY][ERROR] [Xray] 2026/12/28 14:50:10.370977 [Info] [1185131746] transport/internet/splithttp: failed to GET https://proxy.csctvawtfagent.com/vless-sv/ > Get "https://proxy.csctvawtfagent.com/vless-sv/c659a8c1-a95b-4cb0-ad37-dc9577b9de4e": context canceled
15:50:13.734 [XRAY][ERROR] [Xray] 2026/12/28 14:50:13.732869 [Info] [2497444128] transport/internet/splithttp: failed to GET https://proxy.csctvawtfagent.com/vless-sv/ > Get "https://proxy.csctvawtfagent.com/vless-sv/877cc7da-e09d-45d0-8ed2-555eff52a8f6": context canceled
15:50:18.826 [XRAY][ERROR] [Xray] 2026/12/28 14:50:18.806639 [Info] [1185131746] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/c659a8c1-a95b-4cb0-ad37-dc9577b9de4e/1": context canceled
15:50:18.828 [XRAY][ERROR] [Xray] 2026/12/28 14:50:18.806669 [Info] [1185131746] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/c659a8c1-a95b-4cb0-ad37-dc9577b9de4e/0": context canceled
15:50:18.831 [XRAY][ERROR] [Xray] 2026/12/28 14:50:18.806836 [Info] [1185131746] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/c659a8c1-a95b-4cb0-ad37-dc9577b9de4e/2": context canceled
15:50:21.195 [XRAY][ERROR] [Xray] 2026/12/28 14:50:21.194897 [Info] [3076221025] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > write tcp 127.0.0.1:1825->127.0.0.1:52358: write: broken pipe
15:50:21.254 [XRAY][ERROR] [Xray] 2026/12/28 14:50:21.253496 [Info] [2621068660] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > write tcp 127.0.0.1:1825->127.0.0.1:52374: write: broken pipe
15:50:35.299 [XRAY][ERROR] [Xray] 2026/12/28 14:50:35.297581 [Info] [4239000161] transport/internet/splithttp: failed to GET https://proxy.csctvawtfagent.com/vless-sv/ > Get "https://proxy.csctvawtfagent.com/vless-sv/9b20c1e0-3aae-4685-8ae5-b26672fe9062": http2: client connection lost
15:50:35.302 [XRAY][ERROR] [Xray] 2026/12/28 14:50:35.297689 [Info] [4239000161] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/9b20c1e0-3aae-4685-8ae5-b26672fe9062/1": http2: client connection lost
15:50:35.304 [XRAY][ERROR] [Xray] 2026/12/28 14:50:35.297728 [Info] [2497444128] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/877cc7da-e09d-45d0-8ed2-555eff52a8f6/0": http2: client connection lost
15:50:35.307 [XRAY][ERROR] [Xray] 2026/12/28 14:50:35.297753 [Info] [326718017] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/b8ae2c67-047a-4233-9f71-72a5d4815083/3": http2: client connection lost
15:50:35.309 [XRAY][ERROR] [Xray] 2026/12/28 14:50:35.297780 [Info] [4239000161] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/9b20c1e0-3aae-4685-8ae5-b26672fe9062/3": http2: client connection lost
15:50:35.313 [XRAY][ERROR] [Xray] 2026/12/28 14:50:35.297808 [Info] [4239000161] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/9b20c1e0-3aae-4685-8ae5-b26672fe9062/4": http2: client connection lost
15:50:35.316 [XRAY][ERROR] [Xray] 2026/12/28 14:50:35.297836 [Info] [4239000161] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/9b20c1e0-3aae-4685-8ae5-b26672fe9062/2": http2: client connection lost
15:50:35.319 [XRAY][ERROR] [Xray] 2026/12/28 14:50:35.297861 [Info] [4239000161] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/9b20c1e0-3aae-4685-8ae5-b26672fe9062/0": http2: client connection lost
15:50:35.321 [XRAY][ERROR] [Xray] 2026/12/28 14:50:35.297962 [Info] [326718017] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/b8ae2c67-047a-4233-9f71-72a5d4815083/4": http2: client connection lost
15:50:54.579 [XRAY][ERROR] [Xray] 2026/12/28 14:50:54.576981 [Info] [2393475079] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > stream error: stream ID 17; INTERNAL_ERROR; received from peer
15:51:05.687 [XRAY][ERROR] [Xray] 2026/12/28 14:51:05.683396 [Info] [2264821440] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > write tcp 127.0.0.1:1825->127.0.0.1:52498: write: broken pipe
15:51:06.051 [XRAY][ERROR] [Xray] 2026/12/28 14:51:06.049854 [Info] [1545403209] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > write tcp 127.0.0.1:1825->127.0.0.1:52484: write: broken pipe
15:51:06.294 [XRAY][ERROR] [Xray] 2026/12/28 14:51:06.293076 [Info] [2760422038] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > write tcp 127.0.0.1:1825->127.0.0.1:52494: write: broken pipe
15:51:28.175 [XRAY][ERROR] [Xray] 2026/12/28 14:51:28.174087 [Info] [447227071] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > write tcp 127.0.0.1:1825->127.0.0.1:52668: write: broken pipe
15:51:28.222 [XRAY][ERROR] [Xray] 2026/12/28 14:51:28.221138 [Info] [1314539984] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > write tcp 127.0.0.1:1825->127.0.0.1:52676: write: broken pipe
15:51:29.040 [XRAY][ERROR] [Xray] 2026/12/28 14:51:29.039264 [Info] [3875672007] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > write tcp 127.0.0.1:1825->127.0.0.1:52662: write: broken pipe
15:51:51.464 [XRAY][ERROR] [Xray] 2026/12/28 14:51:51.441895 [Info] [414986441] transport/internet/splithttp: failed to GET https://proxy.csctvawtfagent.com/vless-sv/ > Get "https://proxy.csctvawtfagent.com/vless-sv/e85f4179-5d99-43d8-b0f5-bdaad949bfe2": context canceled
15:51:53.594 [XRAY][ERROR] [Xray] 2026/12/28 14:51:53.589006 [Info] [614201950] transport/internet/splithttp: failed to GET https://proxy.csctvawtfagent.com/vless-sv/ > Get "https://proxy.csctvawtfagent.com/vless-sv/6f4143cd-6b65-47fe-b8ef-98c4aebe24c1": context canceled
15:52:01.498 [XRAY][ERROR] [Xray] 2026/12/28 14:52:01.488595 [Info] [4224003071] transport/internet/splithttp: failed to GET https://proxy.csctvawtfagent.com/vless-sv/ > Get "https://proxy.csctvawtfagent.com/vless-sv/37e88ecd-b394-461a-8ac2-86c908f74650": context canceled
15:52:09.529 [XRAY][ERROR] [Xray] 2026/12/28 14:52:09.526430 [Info] [3532258286] transport/internet/splithttp: failed to GET https://proxy.csctvawtfagent.com/vless-sv/ > Get "https://proxy.csctvawtfagent.com/vless-sv/1bcea840-f157-4b7e-9237-3fef1c12a4c7": context canceled
15:52:22.118 [XRAY][ERROR] [Xray] 2026/12/28 14:52:22.118011 [Info] [691684288] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > stream error: stream ID 323; INTERNAL_ERROR; received from peer
```
