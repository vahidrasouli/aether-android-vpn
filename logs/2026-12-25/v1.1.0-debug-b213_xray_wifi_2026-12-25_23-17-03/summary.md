# Diagnostic Session Summary

## Active Core & Session
- **Core**: `xray` (v`v26.12.22`)
- **Tunnel Chain**: `TUN (172.19.0.1) -> HEV -> Xray (127.0.0.1:1825) -> vless (tcp+tls)`
- **Outbound Protocol / Transport**: `vless (tcp+tls)`
- **Profile**: `🇺🇸 USA | VLESS | XHTTP • TLS 35 | 8755b6`
- **Build**: `v1.1.0-debug-b213` (`1.1.0-debug-b213`)
- **Device**: Android API `28` / ABI `arm64-v8a`
- **Network**: `wifi` | iface=`wlan0` | MTU=`1500`
- **DPI Evasion Spec**: mode=`Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)` method=`swap` sni=`chatgpt.com` ttl=`10` drop=`auto` dns_redirect=`true`
- **Session Start (UTC)**: `2026-12-25T23:14:09Z`
- **Session End (UTC)**: `2026-12-25T23:17:03Z`
- **Duration**: `2m 54s`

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
| `172.64.155.209` | `ipopt` | `10` | `-` | `-` |

## Top Repeated Destinations
- `188.114.99.0:443` — 17x
- `1.1.1.1:443` — 10x
- `127.0.0.1:1825` — 10x

## Updater (Last 5)
```text
00:14:09.340 [APP][UPDATER] [Updater] App updated to v1.1.0-debug-b213; relaunching MainActivity
```

## DPI_EVASION Timeline (12 events)
```text
00:14:26.162 [XRAY][DPI_EVASION] [Xray] Starting xray-core on 127.0.0.1:1825 [dpiEvasion=Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)]
00:14:27.374 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=loaded-spec epoch=0 iface=- loaded mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=auto strict=false dns_redirect=true
00:14:27.453 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=- dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
00:14:27.610 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=- dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
00:14:27.624 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=warn comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=11 eof_fails=0 final_eff_ttl=10 src=cached
00:14:27.627 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=warn comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=11 eof_fails=0 final_eff_ttl=10 src=cached
00:14:28.528 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
00:14:28.577 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=warn comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
00:14:30.588 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=warn comp=hops-measured epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com cfg_ttl=10 measured=13 ceiling=10 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached prev_ttl=10
00:14:30.593 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=hops-measured epoch=0 iface=wlan0 hops host=172.64.155.209 measured=13 eff_ttl=10 mark=0
00:14:43.680 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
00:14:43.733 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=warn comp=ttl-pick epoch=0 iface=wlan0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
```

## Errors (14)
```text
00:14:26.839 [XRAY][ERROR] [Xray] 2026/12/25 23:14:26.837239 [Info] [882479136] app/proxyman/inbound: connection ends > proxy/socks: failed to read request > proxy/socks: failed to read request > EOF
00:14:26.844 [XRAY][ERROR] [Xray] 2026/12/25 23:14:26.837540 from tcp:127.0.0.1:44280 rejected  proxy/socks: failed to read request > EOF
00:14:28.110 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=1/3 duration_ms=848 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
00:14:28.126 [XRAY][ERROR] [Xray] 2026/12/25 23:14:28.124192 [Info] [2497719087] transport/internet/splithttp: failed to send upload > transport/internet/splithttp: bad status code:403 Forbidden
00:14:28.266 [XRAY][ERROR] [Xray] 2026/12/25 23:14:28.264521 [Info] [1780887017] transport/internet/splithttp: failed to send upload > transport/internet/splithttp: bad status code:403 Forbidden
00:14:29.067 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=2/5 duration_ms=596 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
00:14:29.076 [XRAY][ERROR] [Xray] 2026/12/25 23:14:29.075270 [Info] [2503552101] transport/internet/splithttp: failed to send upload > transport/internet/splithttp: bad status code:403 Forbidden
00:14:41.809 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=3/5 duration_ms=12028 localProxy=127.0.0.1:1825 err=java.net.SocketTimeoutException: SSL handshake timed out cause=none
00:14:42.813 [XRAY][ERROR] [Xray] 2026/12/25 23:14:42.811990 [Info] [2738867476] transport/internet/splithttp: failed to GET https://usa.fortunate.de5.net/ > Get "https://usa.fortunate.de5.net/7af910f0-1d86-47ef-9c1f-303f4fe5d6fd": context canceled
00:14:43.686 [XRAY][ERROR] [Xray] 2026/12/25 23:14:43.638354 [Info] [2738867476] transport/internet/splithttp: failed to send upload > Post "https://usa.fortunate.de5.net/7af910f0-1d86-47ef-9c1f-303f4fe5d6fd/0": context canceled
00:14:44.213 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=4/5 duration_ms=598 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
00:14:44.223 [XRAY][ERROR] [Xray] 2026/12/25 23:14:44.222854 [Info] [103739254] transport/internet/splithttp: failed to send upload > transport/internet/splithttp: bad status code:403 Forbidden
00:14:58.265 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=5/5 duration_ms=12043 localProxy=127.0.0.1:1825 err=java.net.SocketTimeoutException: SSL handshake timed out cause=none
00:14:58.450 [APP][ERROR] [System] Error: SocketTimeoutException: SSL handshake timed out (NativeCrypto.java:-2)
```
