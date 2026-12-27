# Diagnostic Session Summary

## Active Core & Session
- **Core**: `xray` (v`v26.12.22`)
- **Tunnel Chain**: `TUN (172.19.0.1) -> HEV -> Xray (127.0.0.1:1825) -> vless (ws+tls)`
- **Outbound Protocol / Transport**: `vless (ws+tls)`
- **Profile**: `Decoy222 ID 🇮🇩 | OK`
- **Build**: `v1.1.0-debug-b245` (`1.1.0-debug-b245`)
- **Device**: Android API `28` / ABI `arm64-v8a`
- **Network**: `cellular` | iface=`rmnet0` | MTU=`1400`
- **DPI Evasion Spec**: mode=`off` method=`-` sni=`-` ttl=`-` drop=`-` dns_redirect=`-`
- **Session Start (UTC)**: `2026-12-27T13:22:43Z`
- **Session End (UTC)**: `2026-12-27T13:24:34Z`
- **Duration**: `1m 50s`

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
- `188.114.99.0:443` — 65x
- `149.154.165.136:443` — 9x
- `194.221.250.50:443` — 8x
- `127.0.0.1:1825` — 6x
- `1.1.1.1:443` — 4x

## Updater (Last 5)
_No UPDATER lines recorded._

## DPI_EVASION Timeline (1 events)
```text
14:22:43.623 [XRAY][DPI_EVASION] [Xray] Starting xray-core on 127.0.0.1:1825 [dpiEvasion=Off] [iface=rmnet0 netType=cellular epoch=1]
```

## Errors (7)
```text
14:22:43.691 [XRAY][ERROR] [Xray] 2026/12/27 13:22:43.689083 [Warning] common/errors: The feature WebSocket transport (with ALPN http/1.1, etc.) is deprecated, not recommended for using and might be removed. Please migrate to XHTTP H2 & H3 as soon as possible.
14:22:43.695 [XRAY][ERROR] [Xray] 2026/12/27 13:22:43.690518 [Warning] common/errors: This feature "host" in "headers" is deprecated, will be removed soon and being migrated to independent "host". Please update your config(s) according to release note and documentation before removal.
14:22:43.750 [XRAY][ERROR] [Xray] 2026/12/27 13:22:43.749698 from tcp:127.0.0.1:36270 rejected  proxy/socks: failed to read request > EOF
14:22:43.753 [XRAY][ERROR] [Xray] 2026/12/27 13:22:43.749779 [Info] [1012687438] app/proxyman/inbound: connection ends > proxy/socks: failed to read request > proxy/socks: failed to read request > EOF
14:22:57.214 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=1/3 duration_ms=13115 localProxy=127.0.0.1:1825 err=java.net.SocketTimeoutException: SSL handshake timed out cause=none
14:23:00.445 [XRAY][ERROR] [Xray] 2026/12/27 13:23:00.443057 [Info] [4174661022] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer request payload > websocket: close sent
14:23:22.022 [XRAY][ERROR] [Xray] 2026/12/27 13:23:22.021696 [Info] [703531219] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer request payload > websocket: close sent
```
