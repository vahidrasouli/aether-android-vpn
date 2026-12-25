# Diagnostic Session Summary

## Active Core & Session
- **Core**: `xray` (v`v26.12.22`)
- **Tunnel Chain**: `TUN (172.19.0.1) -> HEV -> Xray (127.0.0.1:1825) -> vless (tcp+tls)`
- **Outbound Protocol / Transport**: `vless (tcp+tls)`
- **Profile**: `🇺🇸 USA | VLESS | XHTTP • TLS 35 | 8755b6`
- **Build**: `v1.1.0-debug-b202` (`1.1.0-debug-b202`)
- **Device**: Android API `28` / ABI `arm64-v8a`
- **Network**: `wifi` | iface=`wlan0` | MTU=`1500`
- **DPI Evasion Spec**: mode=`Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)` method=`swap` sni=`chatgpt.com` ttl=`10` drop=`auto` dns_redirect=`true`
- **Session Start (UTC)**: `2026-12-25T18:46:56Z`
- **Session End (UTC)**: `2026-12-25T18:48:52Z`
- **Duration**: `1m 56s`

## Aggregated Counters
| Metric | Count |
|---|---|
| `ssl-fail` | 1 |
| `no-answer` | 1 |
| `eof-step` | 1 |
| `eof-reset` | 1 |
| `settle-cap` | 1 |
| `fallback-drop` | 0 |
| `eof_cooldown` | 0 |
| `reached` | 0 |
| `fallback-plain` | 0 |
| `churn` | 0 |
| `redirects_10s (peak)` | 3 |

## Per-Host End-of-Session State
| Host | Drop | eff_ttl | ttl_fails | ipopt_fails |
|---|---|---|---|---|
| `104.18.32.47` | `ttl` | `14` | `0` | `0` |

## Top Repeated Destinations
- `188.114.99.0:443` — 5x
- `127.0.0.1:1825` — 4x

## Updater (Last 5)
```text
19:46:56.443 [APP][UPDATER] [Updater] App updated to v1.1.0-debug-b202; relaunching MainActivity
```

## DPI_EVASION Timeline (12 events)
```text
19:47:46.637 [XRAY][DPI_EVASION] [Xray] Starting xray-core on 127.0.0.1:1825 [dpiEvasion=Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)]
19:47:47.242 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=loaded-spec epoch=0 iface=- loaded mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=auto strict=false dns_redirect=true
19:47:47.684 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=- dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
19:47:47.704 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=- dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
19:47:47.797 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=- dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
19:47:51.002 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=settle-cap epoch=0 iface=wlan0 transient no-answer ignored tcp=104.18.32.47:443 sni=chatgpt.com drop=ttl ttl=10 settle_capped=true grace=true suppressed=1/2
19:47:56.002 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=hops-measured epoch=0 iface=wlan0 hops host=104.18.32.47 measured=14 eff_ttl=13 mark=0
19:47:57.945 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 net_type=wifi conn_id=2 dst_ip=104.18.32.47 real_sni=usa.fortunate.de5.net decoy_sni=chatgpt.com path=memfd+ttl eff_ttl=10 hops=0 swap_ms=52 settle_ms=50 rx_bytes=0 rst=false match=none err_class=eof rtt_ms=306 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=3 reason=eof
19:47:57.972 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=eof-step epoch=0 iface=wlan0 eof-step host=104.18.32.47 old_ttl=10 new_ttl=14 eof_fails=1
19:47:58.330 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
19:47:58.544 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=eof-reset epoch=0 iface=wlan0 host=104.18.32.47 drop=ttl old_eof_fails=1 used_ttl=14 cur_ttl=14 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=1 reason=tls_handshake_progress
19:47:58.568 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=wlan0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
```

## Errors (2)
```text
19:47:46.803 [XRAY][ERROR] [Xray] 2026/12/25 18:47:46.803058 from tcp:127.0.0.1:47914 rejected  proxy/socks: failed to read request > EOF
19:48:03.940 [APP][ERROR] [System] Error: SSLHandshakeException: Connection closed by peer (NativeCrypto.java:-2)
```
