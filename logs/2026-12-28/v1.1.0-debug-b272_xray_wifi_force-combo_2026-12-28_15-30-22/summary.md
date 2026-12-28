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
- **Session Start (UTC)**: `2026-12-28T15:29:02Z`
- **Session End (UTC)**: `2026-12-28T15:30:22Z`
- **Duration**: `1m 19s`

## Aggregated Counters
| Metric | Count |
|---|---|
| `ssl-fail` | 0 |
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
| `188.114.99.0` | `combo` | `10` | `-` | `-` |

## Top Repeated Destinations
- `188.114.99.0:443` — 45x
- `149.154.167.92:443` — 9x
- `127.0.0.1:1825` — 6x
- `1.1.1.1:443` — 4x
- `149.154.167.41:443` — 3x

## Updater (Last 5)
_No UPDATER lines recorded._

## DPI_EVASION Timeline (56 events)
```text
16:29:02.365 [XRAY][DPI_EVASION] [Xray] Starting xray-core on 127.0.0.1:1825 [dpiEvasion=Decoy SNI (chatgpt.com, swap, TTL 10)] [iface=wlan0 netType=wifi epoch=1]
16:29:02.907 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=loaded-spec epoch=0 iface=wlan0 loaded mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=auto strict=false dns_redirect=false
16:29:03.032 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=25 ceiling=23 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
16:29:03.038 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=1 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto
16:29:03.046 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=1 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=combo shard_chunk_min=16 shard_chunk_max=16 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=0 shard_max_segments=128
16:29:03.085 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
16:29:03.127 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=50 settle_ms=48 settle_capped=false rtt_ms=193 pre_ms=1 post_ms=49 wmem_ms=0
16:29:03.135 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=shard epoch=0 iface=wlan0 segments=10 prefix_bytes=145 pacing_ms=2 forced=true
16:29:03.208 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
16:29:03.239 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
16:29:03.242 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=25 ceiling=23 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
16:29:03.244 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=2 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto
16:29:03.246 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=2 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=combo shard_chunk_min=16 shard_chunk_max=16 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=0 shard_max_segments=128
16:29:03.249 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
16:29:03.282 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=37 settle_ms=36 settle_capped=false rtt_ms=147 pre_ms=0 post_ms=37 wmem_ms=0
16:29:03.285 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=shard epoch=0 iface=wlan0 segments=10 prefix_bytes=145 pacing_ms=1 forced=true
16:29:03.337 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=260 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
16:29:03.574 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=326 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
16:29:03.645 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
16:29:03.649 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=25 ceiling=23 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
16:29:03.652 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=3 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto
16:29:03.655 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=3 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=combo shard_chunk_min=16 shard_chunk_max=16 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=0 shard_max_segments=128
16:29:03.661 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
16:29:03.685 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=35 settle_ms=34 settle_capped=false rtt_ms=139 pre_ms=0 post_ms=35 wmem_ms=0
16:29:03.689 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=shard epoch=0 iface=wlan0 segments=10 prefix_bytes=145 pacing_ms=0 forced=true
16:29:04.040 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=390 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
16:29:17.256 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
16:29:17.267 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=combo cfg_ttl=10 measured=25 ceiling=23 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
16:29:17.276 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=4 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=combo cfg_drop=auto
16:29:17.281 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=4 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=combo shard_chunk_min=16 shard_chunk_max=16 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=0 shard_max_segments=128
16:29:17.287 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
16:29:17.310 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=44 settle_ms=44 settle_capped=false rtt_ms=176 pre_ms=0 post_ms=44 wmem_ms=0
16:29:17.315 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=shard epoch=0 iface=wlan0 segments=10 prefix_bytes=145 pacing_ms=0 forced=true
16:29:17.533 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=267 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
16:29:57.028 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
16:29:57.030 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=combo cfg_ttl=10 measured=25 ceiling=23 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
16:29:57.032 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=5 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=combo cfg_drop=auto
16:29:57.035 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=5 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=combo shard_chunk_min=16 shard_chunk_max=16 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=0 shard_max_segments=128
16:29:57.038 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
16:29:57.084 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=51 settle_ms=50 settle_capped=true rtt_ms=386 pre_ms=0 post_ms=50 wmem_ms=0
16:29:57.089 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=shard epoch=0 iface=wlan0 segments=10 prefix_bytes=145 pacing_ms=2 forced=true
16:29:57.291 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=258 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
16:30:05.181 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=2 dst_ip=188.114.99.0 real_sni=chatgpt.com drop_mode=combo cfg_ttl=10 eff_ttl=10 measured_hops=25 tx_bytes=14632 rx_bytes=13007 duration_ms=61935 stage=confirmed_close err=clean_close
16:30:05.357 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=combo cfg_ttl=10 measured=25 ceiling=23 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
16:30:05.360 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=6 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=combo shard_chunk_min=16 shard_chunk_max=16 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=0 shard_max_segments=128
16:30:05.369 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
16:30:05.418 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=shard epoch=0 iface=wlan0 segments=10 prefix_bytes=145 pacing_ms=1 forced=true
16:30:07.293 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=3 dst_ip=188.114.99.0 real_sni=chatgpt.com drop_mode=combo cfg_ttl=10 eff_ttl=10 measured_hops=25 tx_bytes=35684 rx_bytes=13300 duration_ms=63619 stage=confirmed_close err=clean_close
16:30:17.379 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off) count=2 suppressed=1 iface=wlan0
16:30:17.382 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=combo cfg_ttl=10 measured=25 ceiling=23 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
16:30:17.383 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 cid=7 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=combo cfg_drop=auto count=2 suppressed=1 iface=wlan0
16:30:17.386 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=7 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=combo shard_chunk_min=16 shard_chunk_max=16 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=0 shard_max_segments=128
16:30:17.388 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
16:30:17.424 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 swap_ms=41 settle_ms=39 settle_capped=false rtt_ms=159 pre_ms=0 post_ms=41 wmem_ms=0 count=2 suppressed=1 iface=wlan0
16:30:17.427 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=shard epoch=0 iface=wlan0 segments=10 prefix_bytes=145 pacing_ms=1 forced=true
16:30:17.631 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 first_rx_ms=247 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real count=2 suppressed=1 iface=wlan0
```

## Errors (39)
```text
16:29:02.498 [XRAY][ERROR] [Xray] 2026/12/28 15:29:02.497891 from tcp:127.0.0.1:56344 rejected  proxy/socks: failed to read request > EOF
16:29:02.500 [XRAY][ERROR] [Xray] 2026/12/28 15:29:02.497898 [Info] [1648011908] app/proxyman/inbound: connection ends > proxy/socks: failed to read request > proxy/socks: failed to read request > EOF
16:29:10.825 [XRAY][ERROR] [Xray] 2026/12/28 15:29:10.822862 [Info] [3947714665] transport/internet/splithttp: failed to GET https://proxy.csctvawtfagent.com/vless-sv/ > Get "https://proxy.csctvawtfagent.com/vless-sv/7419354b-5a50-4bae-a09c-73715b5bacb3": context canceled
16:29:16.505 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=1/3 duration_ms=13660 localProxy=127.0.0.1:1825 err=java.net.SocketTimeoutException: SSL handshake timed out cause=none
16:29:17.508 [XRAY][ERROR] [Xray] 2026/12/28 15:29:17.506456 [Info] [1874193005] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/01f462ac-7d55-4f6e-b687-f01b382ed9ff/1": context canceled
16:29:17.515 [XRAY][ERROR] [Xray] 2026/12/28 15:29:17.506730 [Info] [3947714665] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/7419354b-5a50-4bae-a09c-73715b5bacb3/0": context canceled
16:29:55.725 [XRAY][ERROR] [Xray] 2026/12/28 15:29:55.724131 [Info] [1183847205] transport/internet/splithttp: failed to GET https://proxy.csctvawtfagent.com/vless-sv/ > Get "https://proxy.csctvawtfagent.com/vless-sv/5cc0604c-ed72-42c0-aca0-f69ccf938097": context canceled
16:29:57.752 [XRAY][ERROR] [Xray] 2026/12/28 15:29:57.749395 [Info] [3035256537] transport/internet/splithttp: failed to GET https://proxy.csctvawtfagent.com/vless-sv/ > Get "https://proxy.csctvawtfagent.com/vless-sv/1ac453cf-1114-4f52-8ece-ba75dd9a5514": context canceled
16:30:05.194 [XRAY][ERROR] [Xray] 2026/12/28 15:30:05.174320 [Info] [2175818036] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/77a725a0-fdc8-4560-8dbc-fb5613bd0074/0": http2: client connection lost
16:30:05.203 [XRAY][ERROR] [Xray] 2026/12/28 15:30:05.174473 [Info] [3817592319] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/cb96bd7f-3f54-44f5-8c05-23793799cfa7/2": http2: client connection lost
16:30:05.211 [XRAY][ERROR] [Xray] 2026/12/28 15:30:05.174581 [Info] [950558562] transport/internet/splithttp: failed to GET https://proxy.csctvawtfagent.com/vless-sv/ > Get "https://proxy.csctvawtfagent.com/vless-sv/b3370259-9c23-483e-b572-bad4bbfc5618": http2: client connection lost
16:30:05.219 [XRAY][ERROR] [Xray] 2026/12/28 15:30:05.174681 [Info] [2175818036] transport/internet/splithttp: failed to GET https://proxy.csctvawtfagent.com/vless-sv/ > Get "https://proxy.csctvawtfagent.com/vless-sv/77a725a0-fdc8-4560-8dbc-fb5613bd0074": http2: client connection lost
16:30:05.224 [XRAY][ERROR] [Xray] 2026/12/28 15:30:05.175680 [Info] [3817592319] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/cb96bd7f-3f54-44f5-8c05-23793799cfa7/1": http2: client connection lost
16:30:05.229 [XRAY][ERROR] [Xray] 2026/12/28 15:30:05.177810 [Info] [950558562] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/b3370259-9c23-483e-b572-bad4bbfc5618/0": http2: client connection lost
16:30:05.233 [XRAY][ERROR] [Xray] 2026/12/28 15:30:05.179211 [Info] [3817592319] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > http2: client connection lost
16:30:07.270 [XRAY][ERROR] [Xray] 2026/12/28 15:30:07.263262 [Info] [3035256537] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/1ac453cf-1114-4f52-8ece-ba75dd9a5514/17": http2: client connection lost
16:30:07.280 [XRAY][ERROR] [Xray] 2026/12/28 15:30:07.263563 [Info] [3655316418] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/cd4386cf-dca1-4a4f-8025-ab99e3f4259c/2": http2: client connection lost
16:30:07.288 [XRAY][ERROR] [Xray] 2026/12/28 15:30:07.263713 [Info] [3035256537] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/1ac453cf-1114-4f52-8ece-ba75dd9a5514/1": http2: client connection lost
16:30:07.298 [XRAY][ERROR] [Xray] 2026/12/28 15:30:07.264461 [Info] [3035256537] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/1ac453cf-1114-4f52-8ece-ba75dd9a5514/6": http2: client connection lost
16:30:07.304 [XRAY][ERROR] [Xray] 2026/12/28 15:30:07.264657 [Info] [3035256537] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/1ac453cf-1114-4f52-8ece-ba75dd9a5514/7": http2: client connection lost
16:30:07.308 [XRAY][ERROR] [Xray] 2026/12/28 15:30:07.264761 [Info] [3035256537] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/1ac453cf-1114-4f52-8ece-ba75dd9a5514/12": http2: client connection lost
16:30:07.312 [XRAY][ERROR] [Xray] 2026/12/28 15:30:07.265055 [Info] [3035256537] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/1ac453cf-1114-4f52-8ece-ba75dd9a5514/15": http2: client connection lost
16:30:07.316 [XRAY][ERROR] [Xray] 2026/12/28 15:30:07.265291 [Info] [3655316418] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/cd4386cf-dca1-4a4f-8025-ab99e3f4259c/3": http2: client connection lost
16:30:07.321 [XRAY][ERROR] [Xray] 2026/12/28 15:30:07.265449 [Info] [3035256537] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/1ac453cf-1114-4f52-8ece-ba75dd9a5514/9": http2: client connection lost
16:30:07.325 [XRAY][ERROR] [Xray] 2026/12/28 15:30:07.265560 [Info] [3035256537] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/1ac453cf-1114-4f52-8ece-ba75dd9a5514/11": http2: client connection lost
16:30:07.329 [XRAY][ERROR] [Xray] 2026/12/28 15:30:07.265649 [Info] [3035256537] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/1ac453cf-1114-4f52-8ece-ba75dd9a5514/13": http2: client connection lost
16:30:07.333 [XRAY][ERROR] [Xray] 2026/12/28 15:30:07.265878 [Info] [3035256537] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/1ac453cf-1114-4f52-8ece-ba75dd9a5514/14": http2: client connection lost
16:30:07.337 [XRAY][ERROR] [Xray] 2026/12/28 15:30:07.266021 [Info] [3035256537] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/1ac453cf-1114-4f52-8ece-ba75dd9a5514/0": http2: client connection lost
16:30:07.341 [XRAY][ERROR] [Xray] 2026/12/28 15:30:07.266118 [Info] [3035256537] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/1ac453cf-1114-4f52-8ece-ba75dd9a5514/4": http2: client connection lost
16:30:07.345 [XRAY][ERROR] [Xray] 2026/12/28 15:30:07.266206 [Info] [3035256537] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/1ac453cf-1114-4f52-8ece-ba75dd9a5514/3": http2: client connection lost
16:30:07.347 [XRAY][ERROR] [Xray] 2026/12/28 15:30:07.266390 [Info] [1183847205] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/5cc0604c-ed72-42c0-aca0-f69ccf938097/0": http2: client connection lost
16:30:07.349 [XRAY][ERROR] [Xray] 2026/12/28 15:30:07.266516 [Info] [3655316418] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > http2: client connection lost
16:30:07.351 [XRAY][ERROR] [Xray] 2026/12/28 15:30:07.266638 [Info] [3035256537] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/1ac453cf-1114-4f52-8ece-ba75dd9a5514/2": http2: client connection lost
16:30:07.355 [XRAY][ERROR] [Xray] 2026/12/28 15:30:07.266731 [Info] [3035256537] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/1ac453cf-1114-4f52-8ece-ba75dd9a5514/10": http2: client connection lost
16:30:07.357 [XRAY][ERROR] [Xray] 2026/12/28 15:30:07.266898 [Info] [3035256537] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/1ac453cf-1114-4f52-8ece-ba75dd9a5514/5": http2: client connection lost
16:30:07.359 [XRAY][ERROR] [Xray] 2026/12/28 15:30:07.267362 [Info] [3035256537] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/1ac453cf-1114-4f52-8ece-ba75dd9a5514/16": http2: client connection lost
16:30:07.361 [XRAY][ERROR] [Xray] 2026/12/28 15:30:07.267535 [Info] [3035256537] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/1ac453cf-1114-4f52-8ece-ba75dd9a5514/8": http2: client connection lost
16:30:10.046 [XRAY][ERROR] [Xray] 2026/12/28 15:30:10.036518 [Info] [2909234619] transport/internet/splithttp: failed to GET https://proxy.csctvawtfagent.com/vless-sv/ > Get "https://proxy.csctvawtfagent.com/vless-sv/d9124ac1-659e-4569-b6d7-2bbeddddc79d": context canceled
16:30:13.329 [XRAY][ERROR] [Xray] 2026/12/28 15:30:13.324083 [Info] [1067113392] transport/internet/splithttp: failed to GET https://proxy.csctvawtfagent.com/vless-sv/ > Get "https://proxy.csctvawtfagent.com/vless-sv/3946000f-a95d-4669-9fbb-d1e7931f18ad": context canceled
```
