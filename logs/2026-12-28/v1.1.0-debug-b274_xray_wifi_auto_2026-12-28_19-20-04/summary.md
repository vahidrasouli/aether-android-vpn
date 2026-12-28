# Diagnostic Session Summary

## Active Core & Session
- **Core**: `xray` (v`v26.12.22`)
- **Tunnel Chain**: `TUN (172.19.0.1) -> HEV -> Xray (127.0.0.1:1825) -> vless (ws+tls)`
- **Outbound Protocol / Transport**: `vless (ws+tls)`
- **Profile**: `F&F 🇺🇸 USA | VLESS | WS • TLS 24 | fa60cf`
- **Build**: `v1.1.0-debug-b274` (`1.1.0-debug-b274`)
- **Device**: Android API `28` / ABI `arm64-v8a`
- **Network**: `wifi` | iface=`wlan0` | MTU=`1500`
- **DPI Evasion Spec**: mode=`Decoy SNI (chatgpt.com, swap, TTL 10)` force_strategy=`auto` method=`swap` sni=`chatgpt.com` ttl=`10` drop=`auto` dns_redirect=`false`
- **Session Start (UTC)**: `2026-12-28T15:58:30Z`
- **Session End (UTC)**: `2026-12-28T19:20:04Z`
- **Duration**: `3h 21m 34s`

## Aggregated Counters
| Metric | Count |
|---|---|
| `ssl-fail` | 49 |
| `no-answer` | 8 |
| `eof-step` | 17 |
| `eof-reset` | 1 |
| `settle-cap` | 11 |
| `fallback-drop` | 23 |
| `eof_cooldown` | 0 |
| `reached` | 0 |
| `fallback-plain` | 19 |
| `churn` | 10 |
| `redirects_10s (peak)` | 3 |

## Per-Host End-of-Session State
| Host | Drop | eff_ttl | ttl_fails | ipopt_fails |
|---|---|---|---|---|
| `172.64.155.209` | `ipopt` | `10` | `0` | `0` |
| `104.18.32.47` | `ttl` | `12` | `1` | `0` |
| `188.114.99.0` | `plain` | `0` | `0` | `0` |

## Top Repeated Destinations
- `188.114.99.0:443` — 175x
- `127.0.0.1:1825` — 72x
- `149.154.167.92:443` — 36x
- `149.154.167.92:5222` — 18x
- `198.18.0.2:53` — 10x

## Updater (Last 5)
```text
16:58:30.050 [APP][UPDATER] [Updater] App updated to v1.1.0-debug-b274; relaunching MainActivity
```

## DPI_EVASION Timeline (397 events)
```text
17:02:50.848 [XRAY][DPI_EVASION] [Xray] Starting xray-core on 127.0.0.1:1825 [dpiEvasion=Decoy SNI (chatgpt.com, swap, TTL 10)] [iface=wlan0 netType=wifi epoch=1]
17:02:52.521 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
17:02:52.576 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
17:02:52.785 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 net_type=wifi conn_id=1 dst_ip=188.114.99.0 real_sni=proxy.csctvawtfagent.com decoy_sni=chatgpt.com path=memfd+ttl eff_ttl=10 hops=25 swap_ms=52 settle_ms=50 rx_bytes=1440 rst=false match=neither err_class=eof rtt_ms=339 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=0 reason=eof
17:02:52.885 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
17:02:53.263 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
17:02:54.348 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
19:26:06.815 [XRAY][DPI_EVASION] [Xray] Starting xray-core on 127.0.0.1:1825 [dpiEvasion=Decoy SNI (chatgpt.com, swap, TTL 10)] [iface=wlan0 netType=wifi epoch=1]
19:26:08.196 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
19:26:10.293 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
19:26:17.627 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
19:26:20.176 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
19:26:21.282 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
19:26:46.472 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off) count=2 suppressed=1 iface=wlan0
19:27:36.053 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off) count=4 suppressed=3 iface=wlan0
19:27:53.365 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 tcp=188.114.99.0:443 sni=chatgpt.com drop=ttl ttl=10 rx=5210 tx=7897 dur_ms=15250 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=0 reason=short_confirmed_close
19:30:11.764 [XRAY][DPI_EVASION] [Xray] Starting xray-core on 127.0.0.1:1825 [dpiEvasion=Decoy SNI (chatgpt.com, swap, TTL 10)] [iface=wlan0 netType=wifi epoch=1]
19:30:12.668 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
19:30:12.731 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
19:30:12.902 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 net_type=wifi conn_id=1 dst_ip=188.114.99.0 real_sni=xx.jimobenpao.com decoy_sni=chatgpt.com path=memfd+ttl eff_ttl=10 hops=14 swap_ms=36 settle_ms=35 rx_bytes=1792 rst=false match=neither err_class=eof rtt_ms=136 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=0 reason=eof
19:30:12.983 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
19:30:12.991 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
19:30:13.015 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 tcp=188.114.99.0:443 sni=chatgpt.com drop=ttl ttl=10 rx=4464 tx=2292 dur_ms=462 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=0 reason=short_confirmed_close
19:30:13.020 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=eof-step epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com from_ttl=10 to_ttl=11 hops=14 reason=short_confirmed_close
19:30:13.042 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 tcp=188.114.99.0:443 sni=chatgpt.com drop=ttl ttl=10 rx=4463 tx=2292 dur_ms=491 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=0 reason=short_confirmed_close
19:30:13.112 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
19:30:13.180 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 tcp=188.114.99.0:443 sni=chatgpt.com drop=ttl ttl=10 rx=4463 tx=2292 dur_ms=447 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=0 reason=short_confirmed_close
19:30:13.185 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=eof-step epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com from_ttl=10 to_ttl=11 hops=14 reason=short_confirmed_close
19:30:13.380 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 tcp=188.114.99.0:443 sni=chatgpt.com drop=ttl ttl=10 rx=4463 tx=2292 dur_ms=396 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=0 reason=short_confirmed_close
19:30:13.444 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-drop epoch=0 iface=wlan0 tcp=188.114.99.0:443 sni=chatgpt.com from=ttl to=frag reason=short_confirmed_close
19:30:13.753 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-drop epoch=0 iface=wlan0 tcp=188.114.99.0:443 sni=chatgpt.com from=frag to=frag_tcp reason=short_confirmed_close
19:30:14.015 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-drop epoch=0 iface=wlan0 tcp=188.114.99.0:443 sni=chatgpt.com from=frag to=frag_tcp reason=short_confirmed_close
19:30:14.203 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-drop epoch=0 iface=wlan0 tcp=188.114.99.0:443 sni=chatgpt.com from=frag_tcp to=shard reason=short_confirmed_close
19:30:14.210 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=churn epoch=0 iface=wlan0 churn ip=188.114.99.0:443 count=15 window=10s avg_dur_ms=391 rx_bytes=64281 tx_bytes=33690 reason=short_confirmed_close
19:30:14.215 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 iface=wlan0 net_type=wifi host=188.114.99.0 ttl_s=600 rotated=false rtt_ms=0 plain_rem_s=599 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=0 reason=churn_short_confirmed_close
19:30:14.505 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 iface=wlan0 comp=fallback-plain host=188.114.99.0 sni=chatgpt.com iface=wlan0 net_type=wifi reason=churn_short_confirmed_close ttl_s=90
19:30:24.627 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 iface=wlan0 comp=fallback-plain host=188.114.99.0 sni=chatgpt.com iface=wlan0 net_type=wifi reason=churn_short_confirmed_close ttl_s=90
19:30:34.683 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 iface=wlan0 comp=fallback-plain host=188.114.99.0 sni=chatgpt.com iface=wlan0 net_type=wifi reason=churn_short_confirmed_close ttl_s=90
19:32:15.606 [XRAY][DPI_EVASION] [Xray] Starting xray-core on 127.0.0.1:1825 [dpiEvasion=Decoy SNI (chatgpt.com, swap, TTL 10)] [iface=wlan0 netType=wifi epoch=1]
19:32:16.261 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
... (238 intermediate DPI_EVASION lines omitted; see full.log) ...
20:18:20.422 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 tcp=188.114.99.0:443 sni=chatgpt.com drop=ttl ttl=11 rx=4824 tx=2602 dur_ms=5903 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=0 reason=short_confirmed_close count=4 suppressed=3 iface=wlan0
20:18:20.431 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=15 dst_ip=188.114.99.0 real_sni=shazam.wbciran.com drop_mode=ttl cfg_ttl=10 eff_ttl=11 measured_hops=14 tx_bytes=2602 rx_bytes=4824 duration_ms=5903 stage=short_confirmed_close err=short_confirmed_close
20:18:26.323 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off) count=4 suppressed=3 iface=wlan0
20:18:26.325 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=planner epoch=0 iface=wlan0 key=ab7b683b chosen=decoy reason=cold_start cooldowns=0
20:18:26.329 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
20:18:26.331 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 cid=17 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto count=4 suppressed=3 iface=wlan0
20:18:26.335 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=17 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=auto shard_chunk_min=3 shard_chunk_max=32 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
20:18:26.339 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
20:18:26.364 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 swap_ms=37 settle_ms=37 settle_capped=false rtt_ms=150 pre_ms=0 post_ms=37 wmem_ms=0 count=2 suppressed=1 iface=wlan0
20:18:26.367 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 fired cid=17 tcp=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl path=memfd+ttl real_bytes=1596 swap_ms=37 settle_ms=37 count=2 suppressed=1 iface=wlan0
20:18:26.611 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 first_rx_ms=283 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real count=2 suppressed=1 iface=wlan0
20:18:27.215 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-drop epoch=0 iface=wlan0 tcp=188.114.99.0:443 sni=chatgpt.com from=ttl to=frag reason=short_confirmed_close
20:18:27.222 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=16 dst_ip=188.114.99.0 real_sni=shazam.wbciran.com drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=8397 rx_bytes=4823 duration_ms=9790 stage=short_confirmed_close err=short_confirmed_close
20:18:30.340 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=planner epoch=0 iface=wlan0 key=ab7b683b chosen=frag reason=cold_start cooldowns=0
20:18:30.345 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=frag cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
20:18:30.350 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=18 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=auto shard_chunk_min=3 shard_chunk_max=32 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
20:18:30.354 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
20:18:30.357 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-frag epoch=0 iface=wlan0 cid=18 variant=tls_rec host=188.114.99.0 sni=chatgpt.com sni_found=true sni_start=117 sni_end=135 cuts=[121 126 130] segs=4 delay_ms=6 tx=1596 bytes=1596
20:18:34.354 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=planner epoch=0 iface=wlan0 key=ab7b683b chosen=frag reason=cold_start cooldowns=0
20:18:34.359 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=frag cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
20:18:34.366 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=19 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=auto shard_chunk_min=3 shard_chunk_max=32 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
20:18:34.373 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
20:18:34.378 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=planner epoch=0 iface=wlan0 key=ab7b683b chosen=frag reason=cold_start cooldowns=0
20:18:34.381 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=frag cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
20:18:34.384 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=20 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=auto shard_chunk_min=3 shard_chunk_max=32 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
20:18:34.389 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
20:18:34.392 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-frag epoch=0 iface=wlan0 cid=19 variant=tls_rec host=188.114.99.0 sni=chatgpt.com sni_found=true sni_start=117 sni_end=135 cuts=[121 126 130] segs=4 delay_ms=6 tx=1596 bytes=1596
20:18:34.396 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-frag epoch=0 iface=wlan0 cid=20 variant=tls_rec host=188.114.99.0 sni=chatgpt.com sni_found=true sni_start=117 sni_end=135 cuts=[121 126 130] segs=4 delay_ms=6 tx=1596 bytes=1596
20:18:35.060 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=planner epoch=0 iface=wlan0 key=ab7b683b chosen=frag reason=cold_start cooldowns=0
20:18:35.064 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=frag cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
20:18:35.070 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=21 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=auto shard_chunk_min=3 shard_chunk_max=32 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
20:18:35.079 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
20:18:35.083 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-frag epoch=0 iface=wlan0 cid=21 variant=tls_rec host=188.114.99.0 sni=chatgpt.com sni_found=true sni_start=117 sni_end=135 cuts=[121 126 130] segs=4 delay_ms=6 tx=1596 bytes=1596
20:18:35.235 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 tcp=188.114.99.0:443 sni=chatgpt.com drop=ttl ttl=10 rx=4831 tx=7855 dur_ms=8912 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=0 reason=short_confirmed_close count=2 suppressed=1 iface=wlan0
20:18:35.240 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=17 dst_ip=188.114.99.0 real_sni=shazam.wbciran.com drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=7855 rx_bytes=4831 duration_ms=8912 stage=short_confirmed_close err=short_confirmed_close
20:18:35.784 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=planner epoch=0 iface=wlan0 key=ab7b683b chosen=frag_tcp reason=ladder_tiebreak cooldowns=1
20:18:35.787 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-drop epoch=0 iface=wlan0 tcp=188.114.99.0:443 sni=chatgpt.com from=frag to=frag_tcp reason=short_confirmed_close
20:18:35.790 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=19 dst_ip=188.114.99.0 real_sni=chatgpt.com drop_mode=frag cfg_ttl=10 eff_ttl=0 measured_hops=14 tx_bytes=7803 rx_bytes=4904 duration_ms=1429 stage=short_confirmed_close err=short_confirmed_close
20:18:35.891 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=planner epoch=0 iface=wlan0 key=ab7b683b chosen=frag_tcp reason=cold_start cooldowns=0
20:18:35.898 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=frag_tcp cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
20:18:35.900 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=22 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=auto shard_chunk_min=3 shard_chunk_max=32 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
20:18:35.905 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
20:18:35.983 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-frag epoch=0 iface=wlan0 cid=22 variant=tcp_seg host=188.114.99.0 sni=chatgpt.com sni_found=true sni_start=117 sni_end=135 cuts=[121 126 130] segs=4 delay_ms=75 tx=1596 bytes=1596
20:18:39.453 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off) count=6 suppressed=5 iface=wlan0
20:18:39.459 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=planner epoch=0 iface=wlan0 key=ab7b683b chosen=decoy reason=cold_start cooldowns=0
20:18:39.465 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
20:18:39.471 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 cid=23 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto count=6 suppressed=5 iface=wlan0
20:18:39.475 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=23 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=auto shard_chunk_min=3 shard_chunk_max=32 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
20:18:39.480 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
20:18:39.540 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=76 settle_ms=75 settle_capped=false rtt_ms=151 pre_ms=0 post_ms=76 wmem_ms=0
20:18:39.545 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=23 tcp=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=1596 swap_ms=76 settle_ms=75
20:18:39.770 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 first_rx_ms=306 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real count=6 suppressed=5 iface=wlan0
20:18:40.303 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=20 dst_ip=188.114.99.0 real_sni=chatgpt.com drop_mode=frag cfg_ttl=10 eff_ttl=0 measured_hops=14 tx_bytes=2578 rx_bytes=4823 duration_ms=5927 stage=short_confirmed_close err=short_confirmed_close
20:18:40.467 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=planner epoch=0 iface=wlan0 key=ab7b683b chosen=frag_tcp reason=ladder_tiebreak cooldowns=1
20:18:40.473 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-drop epoch=0 iface=wlan0 tcp=188.114.99.0:443 sni=chatgpt.com from=frag to=frag_tcp reason=short_confirmed_close
20:18:40.480 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=18 dst_ip=188.114.99.0 real_sni=chatgpt.com drop_mode=frag cfg_ttl=10 eff_ttl=0 measured_hops=14 tx_bytes=2991 rx_bytes=4829 duration_ms=10125 stage=confirmed_timeout err=short_confirmed_close
20:18:43.933 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=planner epoch=0 iface=wlan0 key=ab7b683b chosen=frag_tcp reason=cold_start cooldowns=0
20:18:43.939 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=frag_tcp cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
20:18:43.944 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=24 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=auto shard_chunk_min=3 shard_chunk_max=32 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
20:18:43.952 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
20:18:44.020 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-frag epoch=0 iface=wlan0 cid=24 variant=tcp_seg host=188.114.99.0 sni=chatgpt.com sni_found=true sni_start=117 sni_end=135 cuts=[121 126 130] segs=4 delay_ms=75 tx=1596 bytes=1596
20:18:44.814 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=22 dst_ip=188.114.99.0 real_sni=chatgpt.com drop_mode=frag_tcp cfg_ttl=10 eff_ttl=0 measured_hops=14 tx_bytes=8150 rx_bytes=4823 duration_ms=8921 stage=short_confirmed_close err=short_confirmed_close
20:18:45.367 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 tcp=188.114.99.0:443 sni=chatgpt.com drop=ipopt ttl=10 rx=4818 tx=2602 dur_ms=5910 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=0 reason=short_confirmed_close count=5 suppressed=4 iface=wlan0
20:18:45.375 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=planner epoch=0 iface=wlan0 key=ab7b683b chosen=shard reason=ladder_tiebreak cooldowns=2
20:18:45.381 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-drop epoch=0 iface=wlan0 tcp=188.114.99.0:443 sni=chatgpt.com from=ipopt to=shard reason=short_confirmed_close
20:18:45.388 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=23 dst_ip=188.114.99.0 real_sni=shazam.wbciran.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=2602 rx_bytes=4818 duration_ms=5912 stage=short_confirmed_close err=short_confirmed_close
20:18:54.931 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off) count=2 suppressed=1 iface=wlan0
20:18:54.937 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=planner epoch=0 iface=wlan0 key=ab7b683b chosen=shard reason=ladder_tiebreak cooldowns=2
20:18:54.944 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=shard cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
20:18:54.948 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 cid=25 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=shard cfg_drop=auto count=2 suppressed=1 iface=wlan0
20:18:54.952 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=25 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=auto shard_chunk_min=3 shard_chunk_max=32 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
20:18:54.957 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
20:18:54.989 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=shard epoch=0 iface=wlan0 segments=9 prefix_bytes=139 pacing_ms=48 forced=false
20:18:55.132 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 first_rx_ms=189 srv_sid_len=32 decoy_sid_len=0 real_sid_len=32 match=real count=2 suppressed=1 iface=wlan0
20:19:03.085 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=planner epoch=0 iface=wlan0 key=ab7b683b chosen=shard reason=ladder_tiebreak cooldowns=2
20:19:03.089 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=shard cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
20:19:03.092 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=26 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=auto shard_chunk_min=3 shard_chunk_max=32 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
20:19:03.096 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
20:19:03.157 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=shard epoch=0 iface=wlan0 segments=12 prefix_bytes=139 pacing_ms=69 forced=false
20:19:03.963 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=24 dst_ip=188.114.99.0 real_sni=chatgpt.com drop_mode=frag_tcp cfg_ttl=10 eff_ttl=0 measured_hops=14 tx_bytes=25324 rx_bytes=96974 duration_ms=20030 stage=confirmed_close err=clean_close
20:19:05.133 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 tcp=188.114.99.0:443 sni=chatgpt.com drop=shard ttl=0 rx=5025 tx=2831 dur_ms=10202 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=40 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=0 reason=short_confirmed_close
20:19:05.143 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=25 dst_ip=188.114.99.0 real_sni=chatgpt.com drop_mode=shard cfg_ttl=10 eff_ttl=0 measured_hops=14 tx_bytes=2831 rx_bytes=5025 duration_ms=10202 stage=confirmed_timeout err=short_confirmed_close
20:19:06.507 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=planner epoch=0 iface=wlan0 key=ab7b683b chosen=combo reason=ladder_tiebreak cooldowns=3
20:19:06.511 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=combo cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
20:19:06.516 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 cid=27 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=combo cfg_drop=auto count=2 suppressed=1 iface=wlan0
20:19:06.520 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=27 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=auto shard_chunk_min=3 shard_chunk_max=32 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
20:19:06.528 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
20:19:06.548 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=35 settle_ms=34 settle_capped=false rtt_ms=137 pre_ms=0 post_ms=34 wmem_ms=0
20:19:06.583 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=shard epoch=0 iface=wlan0 segments=8 prefix_bytes=139 pacing_ms=35 forced=false
20:19:06.598 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=26 dst_ip=188.114.99.0 real_sni=chatgpt.com drop_mode=shard cfg_ttl=10 eff_ttl=0 measured_hops=14 tx_bytes=6691 rx_bytes=22170 duration_ms=3515 stage=confirmed_close err=clean_close
20:19:06.749 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 first_rx_ms=236 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real count=2 suppressed=1 iface=wlan0
20:19:14.542 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=planner epoch=0 iface=wlan0 key=ab7b683b chosen=combo reason=ladder_tiebreak cooldowns=3
20:19:14.546 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=combo cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
20:19:14.550 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=28 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=auto shard_chunk_min=3 shard_chunk_max=32 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
20:19:14.555 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
20:19:14.655 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=shard epoch=0 iface=wlan0 segments=10 prefix_bytes=139 pacing_ms=67 forced=false
20:19:15.419 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 tcp=188.114.99.0:443 sni=chatgpt.com drop=combo ttl=10 rx=4826 tx=6659 dur_ms=8911 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=29 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=0 reason=short_confirmed_close
20:19:15.428 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=27 dst_ip=188.114.99.0 real_sni=chatgpt.com drop_mode=combo cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=6659 rx_bytes=4826 duration_ms=8912 stage=short_confirmed_close err=short_confirmed_close
20:19:22.561 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=planner epoch=0 iface=wlan0 key=ab7b683b chosen=decoy reason=all_cooled cooldowns=4
20:19:22.568 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
20:19:22.572 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 cid=29 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto count=2 suppressed=1 iface=wlan0
20:19:22.578 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=29 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=auto shard_chunk_min=3 shard_chunk_max=32 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
20:19:22.583 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
20:19:22.587 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=planner epoch=0 iface=wlan0 key=ab7b683b chosen=decoy reason=cold_start cooldowns=0
20:19:22.590 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
20:19:22.592 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=30 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=auto shard_chunk_min=3 shard_chunk_max=32 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
20:19:22.597 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
20:19:22.607 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 swap_ms=38 settle_ms=37 settle_capped=false rtt_ms=148 pre_ms=0 post_ms=38 wmem_ms=0 count=2 suppressed=1 iface=wlan0
20:19:22.609 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=29 tcp=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl path=memfd+ttl real_bytes=1596 swap_ms=38 settle_ms=37
20:19:22.840 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 first_rx_ms=270 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real count=2 suppressed=1 iface=wlan0
20:19:23.443 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 iface=wlan0 net_type=wifi host=188.114.99.0 sni=chatgpt.com ttl_s=90 reason=short_confirmed_close
20:19:23.449 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=28 dst_ip=188.114.99.0 real_sni=chatgpt.com drop_mode=combo cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=6986 rx_bytes=4822 duration_ms=8898 stage=short_confirmed_close err=short_confirmed_close
20:19:27.650 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 iface=wlan0 comp=fallback-plain host=188.114.99.0 sni=chatgpt.com iface=wlan0 net_type=wifi reason=short_confirmed_close ttl_s=90
20:19:27.654 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=0 dst_ip=188.114.99.0 real_sni=- drop_mode=plain cfg_ttl=10 eff_ttl=0 measured_hops=0 tx_bytes=0 rx_bytes=0 duration_ms=0 stage=wrap_bypass err=plain_fallback:short_confirmed_close
20:19:28.517 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 tcp=188.114.99.0:443 sni=chatgpt.com drop=ttl ttl=10 rx=4823 tx=2578 dur_ms=5936 rtt_ms=0 plain_rem_s=84 ipopt_cd_s=16 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=0 reason=short_confirmed_close count=2 suppressed=1 iface=wlan0
20:19:28.530 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=30 dst_ip=188.114.99.0 real_sni=shazam.wbciran.com drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=2578 rx_bytes=4823 duration_ms=5937 stage=short_confirmed_close err=short_confirmed_close
20:19:31.468 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=29 dst_ip=188.114.99.0 real_sni=shazam.wbciran.com drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=6643 rx_bytes=4824 duration_ms=8905 stage=short_confirmed_close err=short_confirmed_close
20:19:38.599 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 iface=wlan0 comp=fallback-plain host=188.114.99.0 sni=chatgpt.com iface=wlan0 net_type=wifi reason=short_confirmed_close ttl_s=90
20:19:38.602 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=0 dst_ip=188.114.99.0 real_sni=- drop_mode=plain cfg_ttl=10 eff_ttl=0 measured_hops=0 tx_bytes=0 rx_bytes=0 duration_ms=0 stage=wrap_bypass err=plain_fallback:short_confirmed_close
```

## Errors (66)
```text
17:02:51.547 [XRAY][ERROR] [Xray] 2026/12/28 16:02:51.545437 from tcp:127.0.0.1:56862 rejected  proxy/socks: failed to read request > EOF
17:02:52.789 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=1/3 duration_ms=774 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
19:26:07.492 [XRAY][ERROR] [Xray] 2026/12/28 18:26:07.491747 from tcp:127.0.0.1:59008 rejected  proxy/socks: failed to read request > EOF
19:30:11.875 [XRAY][ERROR] [Xray] 2026/12/28 18:30:11.873420 [Warning] common/errors: The feature WebSocket transport (with ALPN http/1.1, etc.) is deprecated, not recommended for using and might be removed. Please migrate to XHTTP H2 & H3 as soon as possible.
19:30:11.884 [XRAY][ERROR] [Xray] 2026/12/28 18:30:11.874682 [Warning] common/errors: This feature "host" in "headers" is deprecated, will be removed soon and being migrated to independent "host". Please update your config(s) according to release note and documentation before removal.
19:30:11.981 [XRAY][ERROR] [Xray] 2026/12/28 18:30:11.980689 from tcp:127.0.0.1:59684 rejected  proxy/socks: failed to read request > EOF
19:30:16.718 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=1/3 duration_ms=4378 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
19:30:20.912 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=2/5 duration_ms=3829 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
19:30:25.478 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=3/5 duration_ms=3861 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
19:30:30.731 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=4/5 duration_ms=3848 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
19:30:36.535 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=5/5 duration_ms=3795 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
19:30:36.721 [APP][ERROR] [System] Error: SSLHandshakeException: Connection closed by peer (NativeCrypto.java:-2)
19:32:15.703 [XRAY][ERROR] [Xray] 2026/12/28 18:32:15.696023 [Warning] common/errors: The feature WebSocket transport (with ALPN http/1.1, etc.) is deprecated, not recommended for using and might be removed. Please migrate to XHTTP H2 & H3 as soon as possible.
19:32:15.704 [XRAY][ERROR] [Xray] 2026/12/28 18:32:15.696129 [Warning] common/errors: This feature "host" in "headers" is deprecated, will be removed soon and being migrated to independent "host". Please update your config(s) according to release note and documentation before removal.
19:32:15.734 [XRAY][ERROR] [Xray] 2026/12/28 18:32:15.730500 from tcp:127.0.0.1:60482 rejected  proxy/socks: failed to read request > EOF
19:32:21.606 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=1/3 duration_ms=5597 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
19:32:25.768 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=2/5 duration_ms=3808 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
19:32:30.283 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=3/5 duration_ms=3807 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
19:32:35.581 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=4/5 duration_ms=3888 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
19:32:41.472 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=5/5 duration_ms=3883 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
19:32:41.630 [APP][ERROR] [System] Error: SSLHandshakeException: Connection closed by peer (NativeCrypto.java:-2)
19:33:20.704 [XRAY][ERROR] [Xray] 2026/12/28 18:33:20.703864 [Warning] common/errors: The feature WebSocket transport (with ALPN http/1.1, etc.) is deprecated, not recommended for using and might be removed. Please migrate to XHTTP H2 & H3 as soon as possible.
19:33:20.706 [XRAY][ERROR] [Xray] 2026/12/28 18:33:20.704303 [Warning] common/errors: This feature "host" in "headers" is deprecated, will be removed soon and being migrated to independent "host". Please update your config(s) according to release note and documentation before removal.
19:33:20.740 [XRAY][ERROR] [Xray] 2026/12/28 18:33:20.739364 from tcp:127.0.0.1:60854 rejected  proxy/socks: failed to read request > EOF
19:33:22.504 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=1/3 duration_ms=1515 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
19:33:24.317 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=2/5 duration_ms=1457 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
19:33:26.505 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=3/5 duration_ms=1481 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
19:33:29.336 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=4/5 duration_ms=1423 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
19:33:32.819 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=5/5 duration_ms=1475 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
19:33:32.998 [APP][ERROR] [System] Error: SSLHandshakeException: Connection closed by peer (NativeCrypto.java:-2)
19:34:10.645 [XRAY][ERROR] [Xray] 2026/12/28 18:34:10.644780 [Warning] common/errors: The feature WebSocket transport (with ALPN http/1.1, etc.) is deprecated, not recommended for using and might be removed. Please migrate to XHTTP H2 & H3 as soon as possible.
19:34:10.647 [XRAY][ERROR] [Xray] 2026/12/28 18:34:10.644901 [Warning] common/errors: This feature "host" in "headers" is deprecated, will be removed soon and being migrated to independent "host". Please update your config(s) according to release note and documentation before removal.
19:34:10.699 [XRAY][ERROR] [Xray] 2026/12/28 18:34:10.698236 from tcp:127.0.0.1:32768 rejected  proxy/socks: failed to read request > EOF
19:34:15.385 [XRAY][ERROR] [Xray] 2026/12/28 18:34:15.383470 [Error] [2432496758] transport/internet/websocket: failed to dial to 188.114.99.0:443 > tls: server did not echo the legacy session ID
19:34:23.001 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=1/3 duration_ms=12022 localProxy=127.0.0.1:1825 err=java.net.SocketTimeoutException: SSL handshake timed out cause=none
19:34:26.313 [XRAY][ERROR] [Xray] 2026/12/28 18:34:26.296197 [Error] [487366322] transport/internet/websocket: failed to dial to 188.114.99.0:443 > EOF
19:34:30.392 [XRAY][ERROR] [Xray] 2026/12/28 18:34:30.391552 [Error] [459822392] transport/internet/websocket: failed to dial to 188.114.99.0:443 > EOF
19:34:35.650 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=2/3 duration_ms=12038 localProxy=127.0.0.1:1825 err=java.net.SocketTimeoutException: SSL handshake timed out cause=none
19:34:48.886 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=3/3 duration_ms=12028 localProxy=127.0.0.1:1825 err=java.net.SocketTimeoutException: SSL handshake timed out cause=none
19:34:49.079 [APP][ERROR] [System] Error: SocketTimeoutException: SSL handshake timed out (NativeCrypto.java:-2)
19:35:29.895 [XRAY][ERROR] [Xray] 2026/12/28 18:35:29.893751 [Warning] common/errors: The feature WebSocket transport (with ALPN http/1.1, etc.) is deprecated, not recommended for using and might be removed. Please migrate to XHTTP H2 & H3 as soon as possible.
19:35:29.899 [XRAY][ERROR] [Xray] 2026/12/28 18:35:29.894176 [Warning] common/errors: This feature "host" in "headers" is deprecated, will be removed soon and being migrated to independent "host". Please update your config(s) according to release note and documentation before removal.
19:35:49.765 [XRAY][ERROR] [Xray] 2026/12/28 18:35:49.757218 [Error] [2986330926] transport/internet/websocket: failed to dial to 188.114.99.0:443 > EOF
19:36:01.922 [XRAY][ERROR] [Xray] 2026/12/28 18:36:01.921010 [Error] [819900938] transport/internet/websocket: failed to dial to 188.114.99.0:443 > EOF
19:36:04.296 [XRAY][ERROR] [Xray] 2026/12/28 18:36:04.294046 [Error] [1225185031] transport/internet/websocket: failed to dial to 188.114.99.0:443 > EOF
19:36:05.332 [XRAY][ERROR] [Xray] 2026/12/28 18:36:05.331071 [Error] [752956467] transport/internet/websocket: failed to dial to 188.114.99.0:443 > EOF
19:38:16.406 [XRAY][ERROR] [Xray] 2026/12/28 18:38:16.406137 from tcp:127.0.0.1:33514 rejected  proxy/socks: failed to read request > EOF
19:38:17.627 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=1/3 duration_ms=931 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
19:38:30.003 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=2/5 duration_ms=12022 localProxy=127.0.0.1:1825 err=java.net.SocketTimeoutException: SSL handshake timed out cause=none
19:38:31.845 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=3/5 duration_ms=638 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
19:38:45.290 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=4/5 duration_ms=12037 localProxy=127.0.0.1:1825 err=java.net.SocketTimeoutException: SSL handshake timed out cause=none
19:38:48.451 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=5/5 duration_ms=757 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
19:38:48.649 [APP][ERROR] [System] Error: SSLHandshakeException: Connection closed by peer (NativeCrypto.java:-2)
19:38:53.972 [XRAY][ERROR] [Xray] 2026/12/28 18:38:53.971880 from tcp:127.0.0.1:33616 rejected  proxy/socks: failed to read request > EOF
19:39:04.497 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=1/3 duration_ms=10255 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
19:39:16.879 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=2/5 duration_ms=12029 localProxy=127.0.0.1:1825 err=java.net.SocketTimeoutException: SSL handshake timed out cause=none
19:39:18.699 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=3/5 duration_ms=611 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
19:39:32.147 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=4/5 duration_ms=12040 localProxy=127.0.0.1:1825 err=java.net.SocketTimeoutException: SSL handshake timed out cause=none
19:39:44.703 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=5/5 duration_ms=10146 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
19:39:44.867 [APP][ERROR] [System] Error: SSLHandshakeException: Connection closed by peer (NativeCrypto.java:-2)
19:50:51.189 [XRAY][ERROR] [System] Error: IllegalStateException: Unsupported protocol or config format: Xray-core only supports vless, vmess, trojan, ss, and Xray JSON. (SingBoxEngineManager.kt:104)
20:17:32.186 [XRAY][ERROR] [Xray] 2026/12/28 19:17:32.185403 [Warning] common/errors: The feature WebSocket transport (with ALPN http/1.1, etc.) is deprecated, not recommended for using and might be removed. Please migrate to XHTTP H2 & H3 as soon as possible.
20:17:32.189 [XRAY][ERROR] [Xray] 2026/12/28 19:17:32.185909 [Warning] common/errors: This feature "host" in "headers" is deprecated, will be removed soon and being migrated to independent "host". Please update your config(s) according to release note and documentation before removal.
20:17:32.316 [XRAY][ERROR] [Xray] 2026/12/28 19:17:32.314083 from tcp:127.0.0.1:51520 rejected  proxy/socks: failed to read request > EOF
20:17:32.322 [XRAY][ERROR] [Xray] 2026/12/28 19:17:32.314601 [Info] [4034076184] app/proxyman/inbound: connection ends > proxy/socks: failed to read request > proxy/socks: failed to read request > EOF
20:19:06.603 [XRAY][ERROR] [Xray] 2026/12/28 19:19:06.598329 [Info] [3065854525] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > write tcp 127.0.0.1:1825->127.0.0.1:51712: write: broken pipe
```
