# Diagnostic Session Summary

## Active Core & Session
- **Core**: `xray` (v`v26.12.22`)
- **Tunnel Chain**: `TUN (172.19.0.1) -> HEV -> Xray (127.0.0.1:1825) -> vless (ws+tls)`
- **Outbound Protocol / Transport**: `vless (ws+tls)`
- **Profile**: `Decoy222 ID 🇮🇩 | OK`
- **Build**: `v1.1.0-debug-b227` (`1.1.0-debug-b227`)
- **Device**: Android API `28` / ABI `arm64-v8a`
- **Network**: `cellular` | iface=`rmnet0` | MTU=`1400`
- **DPI Evasion Spec**: mode=`Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)` method=`swap` sni=`chatgpt.com` ttl=`10` drop=`auto` dns_redirect=`true`
- **Session Start (UTC)**: `2026-12-26T22:58:18Z`
- **Session End (UTC)**: `2026-12-26T23:02:11Z`
- **Duration**: `3m 52s`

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
| `fallback-plain` | 18 |
| `churn` | 20 |
| `redirects_10s (peak)` | 16 |

## Per-Host End-of-Session State
| Host | Drop | eff_ttl | ttl_fails | ipopt_fails |
|---|---|---|---|---|
| `172.64.155.209` | `plain` | `-` | `0` | `0` |

## Top Repeated Destinations
- `188.114.99.0:443` — 60x
- `127.0.0.1:1825` — 19x
- `198.18.0.2:53` — 3x
- `172.64.155.209:443` — 2x

## Updater (Last 5)
_No UPDATER lines recorded._

## DPI_EVASION Timeline (23 events)
```text
23:58:18.976 [XRAY][DPI_EVASION] [Xray] Starting xray-core on 127.0.0.1:1825 [dpiEvasion=Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)]
23:58:25.255 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=churn epoch=0 iface=rmnet0 churn ip=172.64.155.209:443 count=15 window=10s avg_dur_ms=359 rx_bytes=59282 tx_bytes=23925 reason=close
23:58:25.270 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 iface=rmnet0 net_type=cellular host=172.64.155.209 ttl_s=600 rotated=true rtt_ms=0 plain_rem_s=599 ipopt_cd_s=59 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=15 reason=churn_close
23:58:25.566 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 iface=rmnet0 comp=fallback-plain host=172.64.155.209 sni=chatgpt.com iface=rmnet0 net_type=cellular reason=churn_close ttl_s=600
23:58:25.589 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 iface=rmnet0 comp=fallback-plain host=172.64.155.209 sni=chatgpt.com iface=rmnet0 net_type=cellular reason=churn_close ttl_s=600
23:58:33.117 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 iface=rmnet0 comp=fallback-plain host=172.64.155.209 sni=chatgpt.com iface=rmnet0 net_type=cellular reason=churn_close ttl_s=600
23:58:33.883 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 iface=rmnet0 comp=fallback-plain host=172.64.155.209 sni=chatgpt.com iface=rmnet0 net_type=cellular reason=churn_close ttl_s=600
23:58:43.966 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 comp=fallback-plain host=172.64.155.209 sni=chatgpt.com iface=rmnet0 net_type=cellular reason=churn_close ttl_s=600 count=5 suppressed=4 iface=rmnet0
23:58:57.318 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 iface=rmnet0 comp=fallback-plain host=172.64.155.209 sni=chatgpt.com iface=rmnet0 net_type=cellular reason=churn_close ttl_s=600
23:59:07.348 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 comp=fallback-plain host=172.64.155.209 sni=chatgpt.com iface=rmnet0 net_type=cellular reason=churn_close ttl_s=600 count=2 suppressed=1 iface=rmnet0
23:59:24.073 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 comp=fallback-plain host=172.64.155.209 sni=chatgpt.com iface=rmnet0 net_type=cellular reason=churn_close ttl_s=600 count=6 suppressed=5 iface=rmnet0
23:59:51.530 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 comp=fallback-plain host=172.64.155.209 sni=chatgpt.com iface=rmnet0 net_type=cellular reason=churn_close ttl_s=600 count=6 suppressed=5 iface=rmnet0
00:00:02.963 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 comp=fallback-plain host=172.64.155.209 sni=chatgpt.com iface=rmnet0 net_type=cellular reason=churn_close ttl_s=600 count=4 suppressed=3 iface=rmnet0
00:00:20.326 [XRAY][DPI_EVASION] [Xray] Starting xray-core on 127.0.0.1:1825 [dpiEvasion=Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)]
00:00:26.424 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=churn epoch=0 iface=rmnet0 churn ip=172.64.155.209:443 count=15 window=10s avg_dur_ms=355 rx_bytes=59357 tx_bytes=23925 reason=close
00:00:26.441 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 iface=rmnet0 net_type=cellular host=172.64.155.209 ttl_s=600 rotated=true rtt_ms=0 plain_rem_s=599 ipopt_cd_s=59 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=16 reason=churn_close
00:00:26.605 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 iface=rmnet0 comp=fallback-plain host=172.64.155.209 sni=chatgpt.com iface=rmnet0 net_type=cellular reason=churn_close ttl_s=600
00:00:26.736 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 iface=rmnet0 comp=fallback-plain host=172.64.155.209 sni=chatgpt.com iface=rmnet0 net_type=cellular reason=churn_close ttl_s=600
00:00:26.907 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 iface=rmnet0 comp=fallback-plain host=172.64.155.209 sni=chatgpt.com iface=rmnet0 net_type=cellular reason=churn_close ttl_s=600
00:00:31.727 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 iface=rmnet0 comp=fallback-plain host=172.64.155.209 sni=chatgpt.com iface=rmnet0 net_type=cellular reason=churn_close ttl_s=600
00:00:46.552 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 comp=fallback-plain host=172.64.155.209 sni=chatgpt.com iface=rmnet0 net_type=cellular reason=churn_close ttl_s=600 count=4 suppressed=3 iface=rmnet0
00:00:57.012 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 comp=fallback-plain host=172.64.155.209 sni=chatgpt.com iface=rmnet0 net_type=cellular reason=churn_close ttl_s=600 count=2 suppressed=1 iface=rmnet0
00:01:27.843 [XRAY][DPI_EVASION] [Xray] Starting xray-core on 127.0.0.1:1825 [dpiEvasion=Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)]
```

## Errors (77)
```text
23:58:19.042 [XRAY][ERROR] [Xray] 2026/12/26 22:58:19.039685 [Warning] common/errors: The feature WebSocket transport (with ALPN http/1.1, etc.) is deprecated, not recommended for using and might be removed. Please migrate to XHTTP H2 & H3 as soon as possible.
23:58:19.044 [XRAY][ERROR] [Xray] 2026/12/26 22:58:19.040706 [Warning] common/errors: This feature "host" in "headers" is deprecated, will be removed soon and being migrated to independent "host". Please update your config(s) according to release note and documentation before removal.
23:58:19.101 [XRAY][ERROR] [Xray] 2026/12/26 22:58:19.101018 from tcp:127.0.0.1:47716 rejected  proxy/socks: failed to read request > EOF
23:58:24.032 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=1/3 duration_ms=4661 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
00:00:20.449 [XRAY][ERROR] [Xray] 2026/12/26 23:00:20.446158 [Warning] common/errors: The feature WebSocket transport (with ALPN http/1.1, etc.) is deprecated, not recommended for using and might be removed. Please migrate to XHTTP H2 & H3 as soon as possible.
00:00:20.452 [XRAY][ERROR] [Xray] 2026/12/26 23:00:20.447350 [Warning] common/errors: This feature "host" in "headers" is deprecated, will be removed soon and being migrated to independent "host". Please update your config(s) according to release note and documentation before removal.
00:00:20.549 [XRAY][ERROR] [Xray] 2026/12/26 23:00:20.548182 from tcp:127.0.0.1:47988 rejected  proxy/socks: failed to read request > EOF
00:00:25.078 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=1/3 duration_ms=4236 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
00:01:27.922 [XRAY][ERROR] [Xray] 2026/12/26 23:01:27.909844 [Warning] common/errors: The feature WebSocket transport (with ALPN http/1.1, etc.) is deprecated, not recommended for using and might be removed. Please migrate to XHTTP H2 & H3 as soon as possible.
00:01:27.924 [XRAY][ERROR] [Xray] 2026/12/26 23:01:27.910274 [Warning] common/errors: This feature "host" in "headers" is deprecated, will be removed soon and being migrated to independent "host". Please update your config(s) according to release note and documentation before removal.
00:01:27.970 [XRAY][ERROR] [Xray] 2026/12/26 23:01:27.969793 from tcp:127.0.0.1:48156 rejected  proxy/socks: failed to read request > EOF
00:01:28.863 [XRAY][ERROR] [Xray] 2026/12/26 23:01:28.859300 [Error] [3410600602] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:28.877 [XRAY][ERROR] [Xray] 2026/12/26 23:01:28.870656 [Error] [2177120647] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:29.333 [XRAY][ERROR] [Xray] 2026/12/26 23:01:29.332439 [Error] [2177120647] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:29.388 [XRAY][ERROR] [Xray] 2026/12/26 23:01:29.386701 [Error] [3410600602] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:29.688 [XRAY][ERROR] [Xray] 2026/12/26 23:01:29.687530 [Error] [1486951439] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:29.993 [XRAY][ERROR] [Xray] 2026/12/26 23:01:29.992057 [Error] [2177120647] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:30.062 [XRAY][ERROR] [Xray] 2026/12/26 23:01:30.061828 [Error] [3410600602] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:30.120 [XRAY][ERROR] [Xray] 2026/12/26 23:01:30.119288 [Error] [1486951439] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:30.851 [XRAY][ERROR] [Xray] 2026/12/26 23:01:30.849369 [Error] [1486951439] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:30.894 [XRAY][ERROR] [Xray] 2026/12/26 23:01:30.893835 [Error] [2177120647] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:30.939 [XRAY][ERROR] [Xray] 2026/12/26 23:01:30.938999 [Error] [3410600602] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:31.670 [XRAY][ERROR] [Xray] 2026/12/26 23:01:31.669408 [Error] [1486951439] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:31.955 [XRAY][ERROR] [Xray] 2026/12/26 23:01:31.953724 [Error] [3410600602] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:32.035 [XRAY][ERROR] [Xray] 2026/12/26 23:01:32.034282 [Error] [2177120647] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:32.721 [XRAY][ERROR] [Xray] 2026/12/26 23:01:32.719512 [Error] [1486951439] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:32.757 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=1/3 duration_ms=4505 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
00:01:32.777 [XRAY][ERROR] [Xray] 2026/12/26 23:01:32.776710 [Error] [2152373055] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:33.295 [XRAY][ERROR] [Xray] 2026/12/26 23:01:33.294066 [Error] [2152373055] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:33.596 [XRAY][ERROR] [Xray] 2026/12/26 23:01:33.595813 [Error] [4001054175] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:33.947 [XRAY][ERROR] [Xray] 2026/12/26 23:01:33.946123 [Error] [2152373055] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:33.982 [XRAY][ERROR] [Xray] 2026/12/26 23:01:33.955435 [Error] [2764464246] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:34.045 [XRAY][ERROR] [Xray] 2026/12/26 23:01:34.044587 [Error] [4001054175] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:34.507 [XRAY][ERROR] [Xray] 2026/12/26 23:01:34.505222 [Error] [2764464246] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:34.650 [XRAY][ERROR] [Xray] 2026/12/26 23:01:34.649120 [Error] [4001054175] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:34.877 [XRAY][ERROR] [Xray] 2026/12/26 23:01:34.876473 [Error] [2152373055] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:35.109 [XRAY][ERROR] [Xray] 2026/12/26 23:01:35.108256 [Error] [2764464246] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:35.632 [XRAY][ERROR] [Xray] 2026/12/26 23:01:35.630937 [Error] [4001054175] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:35.923 [XRAY][ERROR] [Xray] 2026/12/26 23:01:35.921440 [Error] [2152373055] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:36.030 [XRAY][ERROR] [Xray] 2026/12/26 23:01:36.029148 [Error] [2764464246] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:36.638 [XRAY][ERROR] [Xray] 2026/12/26 23:01:36.636843 [Error] [4001054175] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:37.132 [XRAY][ERROR] [Xray] 2026/12/26 23:01:37.130784 [Error] [2764464246] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:37.441 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=2/5 duration_ms=4328 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
00:01:38.633 [XRAY][ERROR] [Xray] 2026/12/26 23:01:38.632115 [Error] [370263022] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:39.100 [XRAY][ERROR] [Xray] 2026/12/26 23:01:39.099260 [Error] [370263022] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:39.731 [XRAY][ERROR] [Xray] 2026/12/26 23:01:39.728224 [Error] [370263022] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:40.620 [XRAY][ERROR] [Xray] 2026/12/26 23:01:40.618986 [Error] [370263022] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:41.178 [XRAY][ERROR] [Xray] 2026/12/26 23:01:41.177792 [Error] [372794314] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:41.613 [XRAY][ERROR] [Xray] 2026/12/26 23:01:41.612763 [Error] [370263022] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:41.746 [XRAY][ERROR] [Xray] 2026/12/26 23:01:41.745626 [Error] [372794314] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:42.417 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=3/5 duration_ms=4269 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
00:01:42.478 [XRAY][ERROR] [Xray] 2026/12/26 23:01:42.478028 [Error] [372794314] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:43.319 [XRAY][ERROR] [Xray] 2026/12/26 23:01:43.318274 [Error] [372794314] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:44.335 [XRAY][ERROR] [Xray] 2026/12/26 23:01:44.334011 [Error] [4112096441] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:44.360 [XRAY][ERROR] [Xray] 2026/12/26 23:01:44.359354 [Error] [372794314] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:44.744 [XRAY][ERROR] [Xray] 2026/12/26 23:01:44.743089 [Error] [1795940843] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:44.801 [XRAY][ERROR] [Xray] 2026/12/26 23:01:44.800343 [Error] [4112096441] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:45.155 [XRAY][ERROR] [Xray] 2026/12/26 23:01:45.154183 [Error] [1795940843] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:45.498 [XRAY][ERROR] [Xray] 2026/12/26 23:01:45.497948 [Error] [4112096441] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:45.873 [XRAY][ERROR] [Xray] 2026/12/26 23:01:45.872189 [Error] [1795940843] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:46.401 [XRAY][ERROR] [Xray] 2026/12/26 23:01:46.399835 [Error] [4112096441] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:46.692 [XRAY][ERROR] [Xray] 2026/12/26 23:01:46.691295 [Error] [1795940843] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:47.497 [XRAY][ERROR] [Xray] 2026/12/26 23:01:47.495714 [Error] [4112096441] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:47.705 [XRAY][ERROR] [Xray] 2026/12/26 23:01:47.704807 [Error] [1795940843] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:48.304 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=4/5 duration_ms=4481 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
00:01:49.779 [XRAY][ERROR] [Xray] 2026/12/26 23:01:49.778428 [Error] [1291808144] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:50.189 [XRAY][ERROR] [Xray] 2026/12/26 23:01:50.188140 [Error] [1291808144] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:50.853 [XRAY][ERROR] [Xray] 2026/12/26 23:01:50.852838 [Error] [2673985739] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:50.858 [XRAY][ERROR] [Xray] 2026/12/26 23:01:50.855069 [Error] [1291808144] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:51.312 [XRAY][ERROR] [Xray] 2026/12/26 23:01:51.310295 [Error] [2673985739] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:51.694 [XRAY][ERROR] [Xray] 2026/12/26 23:01:51.691914 [Error] [1291808144] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:51.988 [XRAY][ERROR] [Xray] 2026/12/26 23:01:51.987209 [Error] [2673985739] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:52.731 [XRAY][ERROR] [Xray] 2026/12/26 23:01:52.729250 [Error] [1291808144] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:52.858 [XRAY][ERROR] [Xray] 2026/12/26 23:01:52.856102 [Error] [2673985739] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:53.926 [XRAY][ERROR] [Xray] 2026/12/26 23:01:53.925024 [Error] [2673985739] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
00:01:54.728 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=5/5 duration_ms=4413 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
00:01:54.871 [APP][ERROR] [System] Error: SSLHandshakeException: Connection closed by peer (NativeCrypto.java:-2)
```
