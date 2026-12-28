# Diagnostic Session Summary

## Active Core & Session
- **Core**: `xray` (v`v26.12.22`)
- **Tunnel Chain**: `TUN (172.19.0.1) -> HEV -> Xray (127.0.0.1:1825) -> vless (tcp+tls)`
- **Outbound Protocol / Transport**: `vless (tcp+tls)`
- **Profile**: `F&F US 🇺🇸 | @Raydikalx | 92B1A9 | 5dbcc3`
- **Build**: `v1.1.0-debug-b269` (`1.1.0-debug-b269`)
- **Device**: Android API `28` / ABI `arm64-v8a`
- **Network**: `wifi` | iface=`wlan0` | MTU=`1500`
- **DPI Evasion Spec**: mode=`off` force_strategy=`shard` method=`-` sni=`-` ttl=`-` drop=`-` dns_redirect=`-`
- **Session Start (UTC)**: `2026-12-28T14:17:30Z`
- **Session End (UTC)**: `2026-12-28T14:23:16Z`
- **Duration**: `5m 46s`

## Aggregated Counters
| Metric | Count |
|---|---|
| `ssl-fail` | 0 |
| `no-answer` | 0 |
| `eof-step` | 0 |
| `eof-reset` | 0 |
| `settle-cap` | 0 |
| `fallback-drop` | 0 |
| `eof_cooldown` | 0 |
| `reached` | 0 |
| `fallback-plain` | 0 |
| `churn` | 0 |
| `redirects_10s (peak)` | 0 |

## Per-Host End-of-Session State
| Host | Drop | eff_ttl | ttl_fails | ipopt_fails |
|---|---|---|---|---|
| `188.114.99.0` | `shard` | `0` | `-` | `-` |

## Top Repeated Destinations
- `188.114.99.0:443` — 17x
- `127.0.0.1:1825` — 8x
- `1.1.1.1:443` — 6x

## Updater (Last 5)
```text
15:17:30.243 [APP][UPDATER] [Updater] App updated to v1.1.0-debug-b269; relaunching MainActivity
```

## DPI_EVASION Timeline (31 events)
```text
15:19:00.454 [XRAY][DPI_EVASION] [Xray] Starting xray-core on 127.0.0.1:1825 [dpiEvasion=Off] [iface=wlan0 netType=wifi epoch=1]
15:19:01.779 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=loaded-spec epoch=0 iface=wlan0 loaded mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=auto strict=false dns_redirect=false
15:19:01.896 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=25 ceiling=23 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
15:19:01.902 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=1 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto
15:19:01.907 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=1 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=shard shard_chunk_min=3 shard_chunk_max=8 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
15:19:01.978 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
15:19:02.037 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
15:19:02.104 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=shard epoch=0 iface=wlan0 segments=27 prefix_bytes=145 pacing_ms=100 forced=true
15:19:02.136 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
15:19:02.140 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=25 ceiling=23 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
15:19:02.143 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=2 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto
15:19:02.147 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=2 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=shard shard_chunk_min=3 shard_chunk_max=8 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
15:19:02.158 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
15:19:02.204 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=226 srv_sid_len=32 decoy_sid_len=0 real_sid_len=32 match=real
15:19:02.242 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=shard epoch=0 iface=wlan0 segments=27 prefix_bytes=145 pacing_ms=101 forced=true
15:19:02.376 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=235 srv_sid_len=32 decoy_sid_len=0 real_sid_len=32 match=real
15:19:02.581 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
15:19:02.586 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=25 ceiling=23 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
15:19:02.589 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=3 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto
15:19:02.598 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=3 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=shard shard_chunk_min=3 shard_chunk_max=8 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
15:19:02.602 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
15:19:02.687 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=shard epoch=0 iface=wlan0 segments=28 prefix_bytes=145 pacing_ms=102 forced=true
15:19:02.825 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=239 srv_sid_len=32 decoy_sid_len=0 real_sid_len=32 match=real
15:19:19.001 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=1 dst_ip=188.114.99.0 real_sni=chatgpt.com drop_mode=shard cfg_ttl=10 eff_ttl=0 measured_hops=25 tx_bytes=4669 rx_bytes=10218 duration_ms=17103 stage=confirmed_close err=clean_close
15:19:29.119 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
15:19:29.123 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=shard cfg_ttl=10 measured=25 ceiling=23 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
15:19:29.127 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=4 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=shard cfg_drop=auto
15:19:29.131 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=4 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=shard shard_chunk_min=3 shard_chunk_max=8 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
15:19:29.135 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
15:19:29.223 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=shard epoch=0 iface=wlan0 segments=27 prefix_bytes=145 pacing_ms=100 forced=true
15:19:29.351 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=227 srv_sid_len=32 decoy_sid_len=0 real_sid_len=32 match=real
```

## Errors (8)
```text
15:19:01.141 [XRAY][ERROR] [Xray] 2026/12/28 14:19:01.139563 from tcp:127.0.0.1:49676 rejected  proxy/socks: failed to read request > EOF
15:19:01.157 [XRAY][ERROR] [Xray] 2026/12/28 14:19:01.139617 [Info] [3570446564] app/proxyman/inbound: connection ends > proxy/socks: failed to read request > proxy/socks: failed to read request > EOF
15:19:15.165 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=1/3 duration_ms=13505 localProxy=127.0.0.1:1825 err=java.net.SocketTimeoutException: SSL handshake timed out cause=none
15:19:19.011 [XRAY][ERROR] [Xray] 2026/12/28 14:19:19.001816 [Info] [357340294] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/611d6cdc-fe8b-4605-b6ae-30d3fd20e371/1": stream error: stream ID 5; PROTOCOL_ERROR; received from peer
15:19:27.793 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=2/3 duration_ms=12023 localProxy=127.0.0.1:1825 err=java.net.SocketTimeoutException: SSL handshake timed out cause=none
15:19:28.796 [XRAY][ERROR] [Xray] 2026/12/28 14:19:28.794194 [Info] [141660003] transport/internet/splithttp: failed to GET https://proxy.csctvawtfagent.com/vless-sv/ > Get "https://proxy.csctvawtfagent.com/vless-sv/142bb6b5-33f6-4e5f-928c-4498aa905b0e": context canceled
15:19:42.439 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=3/3 duration_ms=13438 localProxy=127.0.0.1:1825 err=java.net.SocketTimeoutException: SSL handshake timed out cause=none
15:19:42.620 [APP][ERROR] [System] Error: SocketTimeoutException: SSL handshake timed out (NativeCrypto.java:-2)
```
