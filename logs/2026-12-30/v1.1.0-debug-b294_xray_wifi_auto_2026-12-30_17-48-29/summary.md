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
- **Session Start (UTC)**: `2026-12-30T17:32:24Z`
- **Session End (UTC)**: `2026-12-30T17:48:29Z`
- **Duration**: `16m 4s`

## Aggregated Counters
| Metric | Count |
|---|---|
| `ssl-fail` | 1 |
| `no-answer` | 2 |
| `eof-step` | 1 |
| `eof-reset` | 0 |
| `settle-cap` | 3 |
| `fallback-drop` | 0 |
| `eof_cooldown` | 0 |
| `reached` | 0 |
| `fallback-plain` | 0 |
| `churn` | 0 |
| `redirects_10s (peak)` | 1 |

## Per-Host End-of-Session State
| Host | Drop | eff_ttl | ttl_fails | ipopt_fails |
|---|---|---|---|---|
| `104.18.32.47` | `ttl` | `10` | `1` | `0` |
| `172.64.155.209` | `ttl` | `10` | `-` | `-` |

## Top Repeated Destinations
- `188.114.99.0:443` — 58x
- `149.154.165.136:443` — 24x
- `149.154.175.56:443` — 21x
- `149.154.167.92:443` — 18x
- `149.154.167.222:443` — 12x

## Updater (Last 5)
```text
18:32:24.108 [APP][UPDATER] [Updater] App updated to v1.1.0-debug-b294; relaunching MainActivity
```

## DPI_EVASION Timeline (42 events)
```text
18:41:16.654 [XRAY][DPI_EVASION] [Xray] Starting xray-core on 127.0.0.1:1825 [dpiEvasion=Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)] [iface=wlan0 netType=wifi epoch=1]
18:41:17.661 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=loaded-spec epoch=0 iface=wlan0 loaded mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=auto strict=false dns_redirect=true
18:41:17.780 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
18:41:17.834 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=planner epoch=0 iface=wlan0 key=dbd4e46a chosen=decoy reason=cold_start cooldowns=0
18:41:17.843 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=14 ceiling=12 cached_ttl=12 eof_fails=0 final_eff_ttl=10 src=cached
18:41:17.862 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=decoy-pool epoch=0 iface=wlan0 cid=1 host=104.18.32.47 chosen_sni=chatgpt.com user_sni=chatgpt.com auto=false reason=user_sni fp=http11_x25519
18:41:17.878 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=1 ip=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto
18:41:17.908 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=1 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=4096 sustained_tx=2048 prewarm_max=0 prewarm_idle_s=5 force_strategy=auto shard_chunk_min=3 shard_chunk_max=8 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
18:41:17.915 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1996 records=1 collect_ms=0 reason=ok
18:41:17.919 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=coverage epoch=0 iface=wlan0 ech=true outer_sni=true reason=ech_outer action=decoy
18:41:17.923 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=23 settle_ms=10 settle_capped=false rtt_ms=41 pre_ms=1 post_ms=22 wmem_ms=1
18:41:17.929 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=1 tcp=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl path=memfd+ttl real_bytes=1996 swap_ms=23 settle_ms=10
18:41:17.982 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=110 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
18:41:25.528 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=hops-measured epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com cfg_ttl=10 measured=14 ceiling=10 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached prev_ttl=10
18:41:25.546 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=hops-measured epoch=0 iface=wlan0 hops host=104.18.32.47 measured=14 eff_ttl=10 mark=0
18:41:56.808 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
18:41:56.837 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=planner epoch=0 iface=wlan0 key=dbd4e46a chosen=decoy reason=cold_start cooldowns=0
18:41:56.840 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=measured
18:41:56.843 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=decoy-pool epoch=0 iface=wlan0 cid=2 host=104.18.32.47 chosen_sni=chatgpt.com user_sni=chatgpt.com auto=false reason=user_sni fp=h2_http11_x25519
18:41:56.847 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=2 ip=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto
18:41:56.849 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=2 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=4096 sustained_tx=2048 prewarm_max=0 prewarm_idle_s=5 force_strategy=auto shard_chunk_min=3 shard_chunk_max=8 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
18:41:56.852 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1964 records=1 collect_ms=0 reason=ok
18:41:56.855 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=coverage epoch=0 iface=wlan0 ech=true outer_sni=true reason=ech_outer action=decoy
18:41:56.857 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=16 settle_ms=15 settle_capped=false rtt_ms=60 pre_ms=0 post_ms=15 wmem_ms=0
18:41:56.860 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=2 tcp=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl path=memfd+ttl real_bytes=1964 swap_ms=16 settle_ms=15
18:41:59.834 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=no-answer epoch=0 iface=wlan0 no-answer tcp=104.18.32.47:443 sni=chatgpt.com drop=ttl ttl=10 window=3s
18:42:06.816 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 net_type=wifi conn_id=2 dst_ip=104.18.32.47 real_sni=proxy.csctvawtfagent.com decoy_sni=chatgpt.com path=memfd+ttl eff_ttl=10 hops=14 swap_ms=16 settle_ms=15 rx_bytes=0 rst=false match=none err_class=eof rtt_ms=60 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=1 ipopt_fails=0 eof_fails=0 redirects_10s=1 reason=eof
18:42:06.839 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=eof-step epoch=0 iface=wlan0 eof-step host=104.18.32.47 old_ttl=10 new_ttl=12 eof_fails=1
18:42:06.850 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=2 dst_ip=104.18.32.47 real_sni=proxy.csctvawtfagent.com drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1964 rx_bytes=0 duration_ms=10003 stage=no_answer_close err=io.EOF
18:42:06.937 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
18:42:06.961 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=planner epoch=0 iface=wlan0 key=a7782510 chosen=decoy reason=cold_start cooldowns=0
18:42:06.963 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
18:42:06.965 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=decoy-pool epoch=0 iface=wlan0 cid=3 host=172.64.155.209 chosen_sni=chatgpt.com user_sni=chatgpt.com auto=false reason=user_sni fp=http11_x25519
18:42:06.967 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=3 ip=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto
18:42:06.971 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=3 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=4096 sustained_tx=2048 prewarm_max=0 prewarm_idle_s=5 force_strategy=auto shard_chunk_min=3 shard_chunk_max=8 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
18:42:06.974 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=2028 records=1 collect_ms=0 reason=ok
18:42:06.977 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=coverage epoch=0 iface=wlan0 ech=true outer_sni=true reason=ech_outer action=decoy
18:42:06.979 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=17 settle_ms=16 settle_capped=false rtt_ms=64 pre_ms=0 post_ms=17 wmem_ms=0
18:42:06.982 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=3 tcp=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl path=memfd+ttl real_bytes=2028 swap_ms=17 settle_ms=16
18:42:07.036 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=116 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
18:42:14.608 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=hops-measured epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com cfg_ttl=10 measured=14 ceiling=10 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached prev_ttl=10
18:42:14.614 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=hops-measured epoch=0 iface=wlan0 hops host=172.64.155.209 measured=14 eff_ttl=10 mark=0
```

## Errors (13)
```text
18:41:17.148 [XRAY][ERROR] [Xray] 2026/12/30 17:41:17.146189 [Info] [2074216854] app/proxyman/inbound: connection ends > proxy/socks: failed to read request > proxy/socks: failed to read request > EOF
18:41:17.156 [XRAY][ERROR] [Xray] 2026/12/30 17:41:17.155409 from tcp:127.0.0.1:34404 rejected  proxy/socks: failed to read request > EOF
18:42:06.871 [XRAY][ERROR] [Xray] 2026/12/30 17:42:06.816874 [Info] [1591544521] transport/internet/splithttp: failed to GET https://proxy.csctvawtfagent.com/vless-sv/ > Get "https://proxy.csctvawtfagent.com/vless-sv/da93d945-187e-41fc-b5c3-8a079dc9203d": context deadline exceeded
18:42:06.877 [XRAY][ERROR] [Xray] 2026/12/30 17:42:06.817152 [Info] [159161376] transport/internet/splithttp: failed to GET https://proxy.csctvawtfagent.com/vless-sv/ > Get "https://proxy.csctvawtfagent.com/vless-sv/296dec53-8963-4a96-ba96-e2c70036e09f": context deadline exceeded
18:42:06.885 [XRAY][ERROR] [Xray] 2026/12/30 17:42:06.817317 [Info] [2967014428] transport/internet/splithttp: failed to GET https://proxy.csctvawtfagent.com/vless-sv/ > Get "https://proxy.csctvawtfagent.com/vless-sv/29e781e2-cf75-43ce-a1fb-bbc439fa477d": context deadline exceeded
18:42:06.893 [XRAY][ERROR] [Xray] 2026/12/30 17:42:06.817413 [Info] [769714998] transport/internet/splithttp: failed to GET https://proxy.csctvawtfagent.com/vless-sv/ > Get "https://proxy.csctvawtfagent.com/vless-sv/5a30daa9-262b-455d-af2a-32578bab61c7": context deadline exceeded
18:42:06.913 [XRAY][ERROR] [Xray] 2026/12/30 17:42:06.820530 [Info] [680427333] transport/internet/splithttp: failed to GET https://proxy.csctvawtfagent.com/vless-sv/ > Get "https://proxy.csctvawtfagent.com/vless-sv/c7114db5-b69c-4ffb-aef8-6b730492ba00": context deadline exceeded
18:43:28.530 [XRAY][ERROR] [Xray] 2026/12/30 17:43:28.527314 [Info] [1038305088] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > stream error: stream ID 9; INTERNAL_ERROR; received from peer
18:43:47.600 [XRAY][ERROR] [Xray] 2026/12/30 17:43:47.596846 [Info] [66789921] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > stream error: stream ID 79; INTERNAL_ERROR; received from peer
18:44:37.424 [XRAY][ERROR] [Xray] 2026/12/30 17:44:37.412163 [Info] [4280486155] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > stream error: stream ID 51; INTERNAL_ERROR; received from peer
18:45:41.590 [XRAY][ERROR] [Xray] 2026/12/30 17:45:41.588708 [Info] [3080265113] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > stream error: stream ID 443; INTERNAL_ERROR; received from peer
18:46:02.349 [XRAY][ERROR] [Xray] 2026/12/30 17:46:02.347266 [Info] [1792841950] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > stream error: stream ID 485; INTERNAL_ERROR; received from peer
18:47:41.661 [XRAY][ERROR] [Xray] 2026/12/30 17:47:41.659306 [Info] [3627645950] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > write tcp 127.0.0.1:1825->127.0.0.1:34636: write: broken pipe
```
