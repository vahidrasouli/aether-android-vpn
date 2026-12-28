# Diagnostic Session Summary

## Active Core & Session
- **Core**: `xray` (v`v26.12.22`)
- **Tunnel Chain**: `TUN (172.19.0.1) -> HEV -> Xray (127.0.0.1:1825) -> vless (tcp+tls)`
- **Outbound Protocol / Transport**: `vless (tcp+tls)`
- **Profile**: `F&F US 🇺🇸 | @Raydikalx | 92B1A9 | 5dbcc3`
- **Build**: `v1.1.0-debug-b266` (`1.1.0-debug-b266`)
- **Device**: Android API `28` / ABI `arm64-v8a`
- **Network**: `wifi` | iface=`wlan0` | MTU=`1500`
- **DPI Evasion Spec**: mode=`Decoy SNI (chatgpt.com, swap, TTL 10)` method=`swap` sni=`chatgpt.com` ttl=`10` drop=`auto` dns_redirect=`false`
- **Session Start (UTC)**: `2026-12-28T12:49:38Z`
- **Session End (UTC)**: `2026-12-28T12:50:37Z`
- **Duration**: `0m 59s`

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
| `188.114.99.0` | `shard` | `-` | `-` | `-` |

## Top Repeated Destinations
- `188.114.99.0:443` — 15x
- `127.0.0.1:1825` — 8x
- `1.1.1.1:443` — 6x

## Updater (Last 5)
_No UPDATER lines recorded._

## DPI_EVASION Timeline (30 events)
```text
13:49:38.383 [XRAY][DPI_EVASION] [Xray] Starting xray-core on 127.0.0.1:1825 [dpiEvasion=Decoy SNI (chatgpt.com, swap, TTL 10)] [iface=wlan0 netType=wifi epoch=1]
13:49:39.005 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=loaded-spec epoch=0 iface=wlan0 loaded mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=auto strict=false dns_redirect=false
13:49:39.097 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=25 ceiling=23 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:49:39.108 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=1 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto
13:49:39.117 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=1 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=shard shard_chunk_min=3 shard_chunk_max=8 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
13:49:39.166 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
13:49:39.223 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
13:49:39.321 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=shard epoch=0 iface=wlan0 segments=28 prefix_bytes=145 pacing_ms=103 forced=true
13:49:39.364 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
13:49:39.366 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=25 ceiling=23 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:49:39.368 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=2 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto
13:49:39.380 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=2 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=shard shard_chunk_min=3 shard_chunk_max=8 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
13:49:39.385 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
13:49:39.397 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=127 srv_sid_len=32 decoy_sid_len=0 real_sid_len=32 match=real
13:49:39.468 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=shard epoch=0 iface=wlan0 segments=25 prefix_bytes=145 pacing_ms=100 forced=true
13:49:39.598 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=128 srv_sid_len=32 decoy_sid_len=0 real_sid_len=32 match=real
13:49:39.895 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
13:49:39.899 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=25 ceiling=23 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:49:39.904 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=3 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto
13:49:39.917 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=3 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=shard shard_chunk_min=3 shard_chunk_max=8 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
13:49:39.923 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
13:49:39.999 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=shard epoch=0 iface=wlan0 segments=28 prefix_bytes=145 pacing_ms=101 forced=true
13:49:40.124 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=124 srv_sid_len=32 decoy_sid_len=0 real_sid_len=32 match=real
13:50:09.177 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
13:50:09.182 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=shard cfg_ttl=10 measured=25 ceiling=23 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:50:09.190 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=4 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=shard cfg_drop=auto
13:50:09.197 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=tuning epoch=0 iface=wlan0 cid=4 settle_floor_ms=10 settle_rtt_pct=25 burst_rx=16384 burst_tx=4096 sustained_rx=6144 sustained_tx=2560 prewarm_max=1 prewarm_idle_s=5 force_strategy=shard shard_chunk_min=3 shard_chunk_max=8 shard_delay_min_ms=2 shard_delay_max_ms=8 shard_budget_ms=100 shard_max_segments=128
13:50:09.204 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=stream epoch=0 iface=wlan0 event=complete bytes=1596 records=1 collect_ms=0 reason=ok
13:50:09.286 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=shard epoch=0 iface=wlan0 segments=28 prefix_bytes=145 pacing_ms=100 forced=true
13:50:09.410 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=123 srv_sid_len=32 decoy_sid_len=0 real_sid_len=32 match=real
```

## Errors (7)
```text
13:49:38.603 [XRAY][ERROR] [Xray] 2026/12/28 12:49:38.601264 from tcp:127.0.0.1:46318 rejected  proxy/socks: failed to read request > EOF
13:49:38.614 [XRAY][ERROR] [Xray] 2026/12/28 12:49:38.603445 [Info] [2494858011] app/proxyman/inbound: connection ends > proxy/socks: failed to read request > proxy/socks: failed to read request > EOF
13:49:55.195 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=1/3 duration_ms=16282 localProxy=127.0.0.1:1825 err=java.net.SocketTimeoutException: SSL handshake timed out cause=none
13:50:07.835 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=2/3 duration_ms=12028 localProxy=127.0.0.1:1825 err=java.net.SocketTimeoutException: SSL handshake timed out cause=none
13:50:08.838 [XRAY][ERROR] [Xray] 2026/12/28 12:50:08.836361 [Info] [2001154801] transport/internet/splithttp: failed to GET https://proxy.csctvawtfagent.com/vless-sv/ > Get "https://proxy.csctvawtfagent.com/vless-sv/ea3f351b-d399-4ae6-ac39-71e1e1b89ac0": context canceled
13:50:23.971 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=3/3 duration_ms=14925 localProxy=127.0.0.1:1825 err=java.net.SocketTimeoutException: SSL handshake timed out cause=none
13:50:24.140 [APP][ERROR] [System] Error: SocketTimeoutException: SSL handshake timed out (NativeCrypto.java:-2)
```
