# Diagnostic Session Summary

## Active Core & Session
- **Core**: `xray` (v`v26.12.22`)
- **Tunnel Chain**: `TUN (172.19.0.1) -> HEV -> Xray (127.0.0.1:1825) -> vless (tcp+tls)`
- **Outbound Protocol / Transport**: `vless (tcp+tls)`
- **Profile**: `F&F US 🇺🇸 | @Raydikalx | 92B1A9 | 5dbcc3`
- **Build**: `v1.1.0-debug-b266` (`1.1.0-debug-b266`)
- **Device**: Android API `28` / ABI `arm64-v8a`
- **Network**: `wifi` | iface=`wlan0` | MTU=`1500`
- **DPI Evasion Spec**: mode=`off` method=`-` sni=`-` ttl=`-` drop=`-` dns_redirect=`-`
- **Session Start (UTC)**: `2026-12-28T12:51:15Z`
- **Session End (UTC)**: `2026-12-28T12:52:25Z`
- **Duration**: `1m 10s`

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

## Top Repeated Destinations
- `188.114.99.0:443` — 35x
- `149.154.165.136:443` — 24x
- `149.154.167.92:443` — 18x
- `127.0.0.1:1825` — 5x
- `149.154.167.92:5222` — 3x

## Updater (Last 5)
_No UPDATER lines recorded._

## DPI_EVASION Timeline (1 events)
```text
13:51:15.181 [XRAY][DPI_EVASION] [Xray] Starting xray-core on 127.0.0.1:1825 [dpiEvasion=Off] [iface=wlan0 netType=wifi epoch=1]
```

## Errors (22)
```text
13:51:15.321 [XRAY][ERROR] [Xray] 2026/12/28 12:51:15.314898 from tcp:127.0.0.1:46468 rejected  proxy/socks: failed to read request > EOF
13:51:15.326 [XRAY][ERROR] [Xray] 2026/12/28 12:51:15.315131 [Info] [1603825863] app/proxyman/inbound: connection ends > proxy/socks: failed to read request > proxy/socks: failed to read request > EOF
13:51:24.882 [XRAY][ERROR] [Xray] 2026/12/28 12:51:24.880993 [Info] [1364702776] transport/internet/splithttp: failed to GET https://proxy.csctvawtfagent.com/vless-sv/ > Get "https://proxy.csctvawtfagent.com/vless-sv/539f718e-4174-49a2-a669-7cf2d46e699c": context canceled
13:51:29.928 [XRAY][ERROR] [Xray] 2026/12/28 12:51:29.926195 [Info] [1155736872] transport/internet/splithttp: failed to GET https://proxy.csctvawtfagent.com/vless-sv/ > Get "https://proxy.csctvawtfagent.com/vless-sv/680d8584-8282-4e6f-ac4b-2c35a365339b": context canceled
13:51:45.708 [XRAY][ERROR] [Xray] 2026/12/28 12:51:45.706021 [Info] [3629132369] transport/internet/splithttp: failed to GET https://proxy.csctvawtfagent.com/vless-sv/ > Get "https://proxy.csctvawtfagent.com/vless-sv/968407d1-e21c-4666-a62c-4b029f0093a7": context canceled
13:51:45.713 [XRAY][ERROR] [Xray] 2026/12/28 12:51:45.706266 [Info] [3274546412] transport/internet/splithttp: failed to GET https://proxy.csctvawtfagent.com/vless-sv/ > Get "https://proxy.csctvawtfagent.com/vless-sv/bb93d9d9-98fa-43b1-8ded-ca0e1e159584": context canceled
13:51:50.726 [XRAY][ERROR] [Xray] 2026/12/28 12:51:50.725645 [Info] [3197979429] transport/internet/splithttp: failed to GET https://proxy.csctvawtfagent.com/vless-sv/ > Get "https://proxy.csctvawtfagent.com/vless-sv/912835e8-284b-4d86-b910-293a2a8dfc48": context canceled
13:51:53.740 [XRAY][ERROR] [Xray] 2026/12/28 12:51:53.734397 [Info] [631436123] transport/internet/splithttp: failed to GET https://proxy.csctvawtfagent.com/vless-sv/ > Get "https://proxy.csctvawtfagent.com/vless-sv/67a13ff8-7aae-4ffd-b109-ab4492e19d14": context canceled
13:51:53.750 [XRAY][ERROR] [Xray] 2026/12/28 12:51:53.736674 [Info] [478770827] transport/internet/splithttp: failed to GET https://proxy.csctvawtfagent.com/vless-sv/ > Get "https://proxy.csctvawtfagent.com/vless-sv/9a59f9a6-abc5-4951-a98b-3a0380d129de": context canceled
13:51:53.755 [XRAY][ERROR] [Xray] 2026/12/28 12:51:53.737122 [Info] [478770827] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/9a59f9a6-abc5-4951-a98b-3a0380d129de/0": context canceled
13:51:53.759 [XRAY][ERROR] [Xray] 2026/12/28 12:51:53.737711 [Info] [3629132369] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/968407d1-e21c-4666-a62c-4b029f0093a7/0": context canceled
13:51:53.764 [XRAY][ERROR] [Xray] 2026/12/28 12:51:53.737879 [Info] [307668001] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/7c52cfc0-5e14-4e9b-9ed9-afbbb74d8241/3": context canceled
13:51:53.770 [XRAY][ERROR] [Xray] 2026/12/28 12:51:53.737979 [Info] [307668001] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/7c52cfc0-5e14-4e9b-9ed9-afbbb74d8241/4": context canceled
13:52:19.371 [XRAY][ERROR] [Xray] 2026/12/28 12:52:19.367362 [Info] [1391474525] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/0c331be5-3bc3-4f7c-9241-2b6028a7bd9c/0": http2: client connection lost
13:52:19.382 [XRAY][ERROR] [Xray] 2026/12/28 12:52:19.367649 [Info] [2962847679] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/2f0f226e-c184-4ddc-9bd9-6de03ab5ef2e/2": http2: client connection lost
13:52:19.391 [XRAY][ERROR] [Xray] 2026/12/28 12:52:19.367795 [Info] [1112323792] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/ae89969b-6f6f-41a4-8d2b-a1c52efbf461/2": http2: client connection lost
13:52:19.396 [XRAY][ERROR] [Xray] 2026/12/28 12:52:19.367906 [Info] [3274546412] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/bb93d9d9-98fa-43b1-8ded-ca0e1e159584/0": http2: client connection lost
13:52:19.402 [XRAY][ERROR] [Xray] 2026/12/28 12:52:19.367997 [Info] [1112323792] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/ae89969b-6f6f-41a4-8d2b-a1c52efbf461/1": http2: client connection lost
13:52:19.410 [XRAY][ERROR] [Xray] 2026/12/28 12:52:19.368082 [Info] [2962847679] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/2f0f226e-c184-4ddc-9bd9-6de03ab5ef2e/1": http2: client connection lost
13:52:19.415 [XRAY][ERROR] [Xray] 2026/12/28 12:52:19.368164 [Info] [3197979429] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/912835e8-284b-4d86-b910-293a2a8dfc48/0": http2: client connection lost
13:52:19.419 [XRAY][ERROR] [Xray] 2026/12/28 12:52:19.368249 [Info] [3197979429] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/912835e8-284b-4d86-b910-293a2a8dfc48/1": http2: client connection lost
13:52:19.424 [XRAY][ERROR] [Xray] 2026/12/28 12:52:19.368885 [Info] [2962847679] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > http2: client connection lost
```
