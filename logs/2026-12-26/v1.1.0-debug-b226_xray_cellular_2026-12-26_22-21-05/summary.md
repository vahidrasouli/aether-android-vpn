# Diagnostic Session Summary

## Active Core & Session
- **Core**: `xray` (v`v26.12.22`)
- **Tunnel Chain**: `TUN (172.19.0.1) -> HEV -> Xray (127.0.0.1:1825) -> vless (ws+tls)`
- **Outbound Protocol / Transport**: `vless (ws+tls)`
- **Profile**: `Decoy222 ID 🇮🇩 | OK`
- **Build**: `v1.1.0-debug-b226` (`1.1.0-debug-b226`)
- **Device**: Android API `28` / ABI `arm64-v8a`
- **Network**: `cellular` | iface=`rmnet0` | MTU=`1400`
- **DPI Evasion Spec**: mode=`Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)` method=`swap` sni=`chatgpt.com` ttl=`10` drop=`auto` dns_redirect=`true`
- **Session Start (UTC)**: `2026-12-26T22:19:55Z`
- **Session End (UTC)**: `2026-12-26T22:21:05Z`
- **Duration**: `1m 9s`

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
- `188.114.99.0:443` — 60x
- `127.0.0.1:1825` — 9x

## Updater (Last 5)
_No UPDATER lines recorded._

## DPI_EVASION Timeline (1 events)
```text
23:19:55.538 [XRAY][DPI_EVASION] [Xray] Starting xray-core on 127.0.0.1:1825 [dpiEvasion=Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)]
```

## Errors (69)
```text
23:19:55.609 [XRAY][ERROR] [Xray] 2026/12/26 22:19:55.604377 [Warning] common/errors: The feature WebSocket transport (with ALPN http/1.1, etc.) is deprecated, not recommended for using and might be removed. Please migrate to XHTTP H2 & H3 as soon as possible.
23:19:55.617 [XRAY][ERROR] [Xray] 2026/12/26 22:19:55.604473 [Warning] common/errors: This feature "host" in "headers" is deprecated, will be removed soon and being migrated to independent "host". Please update your config(s) according to release note and documentation before removal.
23:19:55.661 [XRAY][ERROR] [Xray] 2026/12/26 22:19:55.660692 from tcp:127.0.0.1:45476 rejected  proxy/socks: failed to read request > EOF
23:19:56.526 [XRAY][ERROR] [Xray] 2026/12/26 22:19:56.524851 [Error] [609858021] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:19:56.749 [XRAY][ERROR] [Xray] 2026/12/26 22:19:56.748142 [Error] [1349130522] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:19:56.957 [XRAY][ERROR] [Xray] 2026/12/26 22:19:56.956874 [Error] [609858021] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:19:57.660 [XRAY][ERROR] [Xray] 2026/12/26 22:19:57.659910 [Error] [609858021] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:19:57.673 [XRAY][ERROR] [Xray] 2026/12/26 22:19:57.673339 [Error] [1349130522] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:19:58.328 [XRAY][ERROR] [Xray] 2026/12/26 22:19:58.326630 [Error] [1349130522] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:19:58.546 [XRAY][ERROR] [Xray] 2026/12/26 22:19:58.544703 [Error] [609858021] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:19:59.206 [XRAY][ERROR] [Xray] 2026/12/26 22:19:59.205257 [Error] [1349130522] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:19:59.606 [XRAY][ERROR] [Xray] 2026/12/26 22:19:59.605163 [Error] [609858021] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:20:00.225 [XRAY][ERROR] [Xray] 2026/12/26 22:20:00.224627 [Error] [1349130522] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:20:00.392 [XRAY][ERROR] [Xray] 2026/12/26 22:20:00.391728 [Error] [1703656882] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:20:00.410 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=1/3 duration_ms=4488 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
23:20:00.808 [XRAY][ERROR] [Xray] 2026/12/26 22:20:00.807273 [Error] [1703656882] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:20:01.350 [XRAY][ERROR] [Xray] 2026/12/26 22:20:01.349458 [Error] [4060216198] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:20:01.521 [XRAY][ERROR] [Xray] 2026/12/26 22:20:01.520475 [Error] [1703656882] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:20:01.887 [XRAY][ERROR] [Xray] 2026/12/26 22:20:01.885963 [Error] [4060216198] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:20:02.329 [XRAY][ERROR] [Xray] 2026/12/26 22:20:02.327932 [Error] [1703656882] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:20:02.606 [XRAY][ERROR] [Xray] 2026/12/26 22:20:02.605651 [Error] [4060216198] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:20:03.421 [XRAY][ERROR] [Xray] 2026/12/26 22:20:03.420129 [Error] [1703656882] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:20:03.501 [XRAY][ERROR] [Xray] 2026/12/26 22:20:03.500622 [Error] [4060216198] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:20:04.563 [XRAY][ERROR] [Xray] 2026/12/26 22:20:04.561625 [Error] [4060216198] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:20:05.371 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=2/5 duration_ms=4601 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
23:20:06.662 [XRAY][ERROR] [Xray] 2026/12/26 22:20:06.661652 [Error] [3543958649] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:20:07.078 [XRAY][ERROR] [Xray] 2026/12/26 22:20:07.077860 [Error] [3543958649] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:20:07.821 [XRAY][ERROR] [Xray] 2026/12/26 22:20:07.821213 [Error] [3543958649] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:20:08.729 [XRAY][ERROR] [Xray] 2026/12/26 22:20:08.728501 [Error] [3543958649] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:20:08.735 [XRAY][ERROR] [Xray] 2026/12/26 22:20:08.730511 [Error] [3628090244] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:20:09.191 [XRAY][ERROR] [Xray] 2026/12/26 22:20:09.190200 [Error] [3628090244] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:20:09.829 [XRAY][ERROR] [Xray] 2026/12/26 22:20:09.828008 [Error] [3543958649] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:20:09.845 [XRAY][ERROR] [Xray] 2026/12/26 22:20:09.844003 [Error] [3628090244] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:20:10.631 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=3/5 duration_ms=4549 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
23:20:10.715 [XRAY][ERROR] [Xray] 2026/12/26 22:20:10.715309 [Error] [3628090244] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:20:11.763 [XRAY][ERROR] [Xray] 2026/12/26 22:20:11.762305 [Error] [3628090244] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:20:12.579 [XRAY][ERROR] [Xray] 2026/12/26 22:20:12.578067 [Error] [794426716] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:20:12.982 [XRAY][ERROR] [Xray] 2026/12/26 22:20:12.981406 [Error] [794426716] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:20:13.725 [XRAY][ERROR] [Xray] 2026/12/26 22:20:13.723716 [Error] [794426716] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:20:14.577 [XRAY][ERROR] [Xray] 2026/12/26 22:20:14.576353 [Error] [794426716] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:20:15.671 [XRAY][ERROR] [Xray] 2026/12/26 22:20:15.669728 [Error] [794426716] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:20:16.441 [XRAY][ERROR] [Xray] 2026/12/26 22:20:16.439654 [Error] [2967638356] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:20:16.475 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=4/5 duration_ms=4440 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
23:20:16.918 [XRAY][ERROR] [Xray] 2026/12/26 22:20:16.917461 [Error] [2967638356] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:20:17.105 [XRAY][ERROR] [Xray] 2026/12/26 22:20:17.104098 [Error] [1732694113] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:20:17.509 [XRAY][ERROR] [Xray] 2026/12/26 22:20:17.508717 [Error] [2832452920] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:20:17.526 [XRAY][ERROR] [Xray] 2026/12/26 22:20:17.526017 [Error] [1732694113] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:20:17.588 [XRAY][ERROR] [Xray] 2026/12/26 22:20:17.587861 [Error] [2967638356] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:20:17.984 [XRAY][ERROR] [Xray] 2026/12/26 22:20:17.983543 [Error] [2832452920] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:20:18.231 [XRAY][ERROR] [Xray] 2026/12/26 22:20:18.230857 [Error] [1732694113] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:20:18.410 [XRAY][ERROR] [Xray] 2026/12/26 22:20:18.408623 [Error] [2967638356] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:20:18.667 [XRAY][ERROR] [Xray] 2026/12/26 22:20:18.667121 [Error] [2832452920] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:20:18.981 [XRAY][ERROR] [Xray] 2026/12/26 22:20:18.980947 [Error] [488382352] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:20:19.132 [XRAY][ERROR] [Xray] 2026/12/26 22:20:19.131570 [Error] [1732694113] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:20:19.456 [XRAY][ERROR] [Xray] 2026/12/26 22:20:19.455340 [Error] [488382352] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:20:19.473 [XRAY][ERROR] [Xray] 2026/12/26 22:20:19.466418 [Error] [2832452920] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:20:19.557 [XRAY][ERROR] [Xray] 2026/12/26 22:20:19.556411 [Error] [2967638356] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:20:20.112 [XRAY][ERROR] [Xray] 2026/12/26 22:20:20.112102 [Error] [488382352] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:20:20.141 [XRAY][ERROR] [Xray] 2026/12/26 22:20:20.140731 [Error] [1732694113] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:20:20.514 [XRAY][ERROR] [Xray] 2026/12/26 22:20:20.514117 [Error] [2832452920] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:20:20.865 [XRAY][ERROR] [Xray] 2026/12/26 22:20:20.864454 [Error] [280104165] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:20:20.977 [XRAY][ERROR] [Xray] 2026/12/26 22:20:20.977012 [Error] [488382352] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:20:21.295 [XRAY][ERROR] [Xray] 2026/12/26 22:20:21.294262 [Error] [280104165] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:20:22.022 [XRAY][ERROR] [Xray] 2026/12/26 22:20:22.021562 [Error] [488382352] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:20:22.064 [XRAY][ERROR] [Xray] 2026/12/26 22:20:22.062923 [Error] [280104165] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:20:22.351 [XRAY][ERROR] [Xray] 2026/12/26 22:20:22.350522 [Error] [498803070] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:20:22.827 [XRAY][ERROR] [Xray] 2026/12/26 22:20:22.825705 [Error] [498803070] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
23:20:22.831 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=5/5 duration_ms=4347 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
23:20:23.007 [APP][ERROR] [System] Error: SSLHandshakeException: Connection closed by peer (NativeCrypto.java:-2)
```
