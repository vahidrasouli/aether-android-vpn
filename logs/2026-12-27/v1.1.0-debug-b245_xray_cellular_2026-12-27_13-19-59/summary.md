# Diagnostic Session Summary

## Active Core & Session
- **Core**: `xray` (v`v26.12.22`)
- **Tunnel Chain**: `TUN (172.19.0.1) -> HEV -> Xray (127.0.0.1:1825) -> vless (ws+tls)`
- **Outbound Protocol / Transport**: `vless (ws+tls)`
- **Profile**: `Decoy222 ID 🇮🇩 | OK`
- **Build**: `v1.1.0-debug-b245` (`1.1.0-debug-b245`)
- **Device**: Android API `28` / ABI `arm64-v8a`
- **Network**: `cellular` | iface=`rmnet0` | MTU=`1400`
- **DPI Evasion Spec**: mode=`Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)` method=`swap` sni=`chatgpt.com` ttl=`10` drop=`auto` dns_redirect=`true`
- **Session Start (UTC)**: `2026-12-27T13:17:23Z`
- **Session End (UTC)**: `2026-12-27T13:19:59Z`
- **Duration**: `2m 35s`

## Aggregated Counters
| Metric | Count |
|---|---|
| `ssl-fail` | 6 |
| `no-answer` | 0 |
| `eof-step` | 0 |
| `eof-reset` | 0 |
| `settle-cap` | 5 |
| `fallback-drop` | 5 |
| `eof_cooldown` | 0 |
| `reached` | 0 |
| `fallback-plain` | 6 |
| `churn` | 0 |
| `redirects_10s (peak)` | 29 |

## Per-Host End-of-Session State
| Host | Drop | eff_ttl | ttl_fails | ipopt_fails |
|---|---|---|---|---|
| `172.64.155.209` | `plain` | `0` | `0` | `0` |

## Top Repeated Destinations
- `188.114.99.0:443` — 169x
- `172.64.155.209:443` — 22x
- `127.0.0.1:1825` — 8x
- `149.154.165.136:443` — 6x
- `149.154.167.92:5222` — 6x

## Updater (Last 5)
```text
14:17:23.611 [APP][UPDATER] [Updater] App updated to v1.1.0-debug-b245; relaunching MainActivity
```

## DPI_EVASION Timeline (122 events)
```text
14:18:10.613 [XRAY][DPI_EVASION] [Xray] Starting xray-core on 127.0.0.1:1825 [dpiEvasion=Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)] [iface=rmnet0 netType=cellular epoch=1]
14:18:11.640 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=loaded-spec epoch=0 iface=rmnet0 loaded mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=auto strict=false dns_redirect=true
14:18:11.784 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=rmnet0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
14:18:11.790 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=rmnet0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
14:18:11.795 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=rmnet0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
14:18:11.797 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=rmnet0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
14:18:11.884 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
14:18:11.887 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=rmnet0 cid=1 ip=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto
14:18:11.890 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
14:18:11.897 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=rmnet0 cid=2 ip=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto
14:18:11.901 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
14:18:11.903 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=rmnet0 cid=3 ip=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto
14:18:11.906 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
14:18:11.908 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=rmnet0 cid=4 ip=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto
14:18:11.998 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=rmnet0 swap_ms=74 settle_ms=72 settle_capped=false rtt_ms=144 pre_ms=0 post_ms=73 wmem_ms=0
14:18:12.002 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=rmnet0 fired cid=1 tcp=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=1913 swap_ms=74 settle_ms=72
14:18:12.005 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=rmnet0 swap_ms=79 settle_ms=78 settle_capped=false rtt_ms=157 pre_ms=0 post_ms=79 wmem_ms=0
14:18:12.011 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=rmnet0 fired cid=3 tcp=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=1945 swap_ms=79 settle_ms=78
14:18:12.019 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=rmnet0 swap_ms=74 settle_ms=73 settle_capped=false rtt_ms=147 pre_ms=0 post_ms=74 wmem_ms=0
14:18:12.022 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=rmnet0 fired cid=2 tcp=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=1913 swap_ms=74 settle_ms=73
14:18:12.025 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=rmnet0 swap_ms=83 settle_ms=80 settle_capped=false rtt_ms=161 pre_ms=2 post_ms=81 wmem_ms=0
14:18:12.027 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=rmnet0 fired cid=4 tcp=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=1913 swap_ms=83 settle_ms=80
14:18:12.245 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=rmnet0 first_rx_ms=321 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
14:18:12.280 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=rmnet0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
14:18:12.290 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=rmnet0 first_rx_ms=348 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
14:18:12.319 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=rmnet0 first_rx_ms=392 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
14:18:12.322 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=rmnet0 first_rx_ms=388 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
14:18:12.377 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
14:18:12.383 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=rmnet0 cid=5 ip=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto
14:18:12.423 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
14:18:12.428 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
14:18:12.432 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
14:18:12.456 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=rmnet0 swap_ms=75 settle_ms=75 settle_capped=false rtt_ms=150 pre_ms=0 post_ms=75 wmem_ms=0
14:18:12.460 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=rmnet0 fired cid=5 tcp=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=2009 swap_ms=75 settle_ms=75
14:18:12.713 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=rmnet0 first_rx_ms=332 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
14:18:13.032 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
14:18:13.043 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
14:18:13.052 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
14:18:13.059 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
14:18:13.868 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
14:18:13.879 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
14:18:13.883 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
14:18:13.889 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
14:18:14.902 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
14:18:14.910 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
14:18:14.913 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
14:18:14.938 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
14:18:16.279 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
14:18:16.310 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
14:18:16.491 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
14:18:16.726 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
14:18:16.732 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
14:18:16.906 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
14:18:17.258 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=rmnet0 tcp=172.64.155.209:443 sni=chatgpt.com drop=ipopt ttl=10 rx=3317 tx=1943 dur_ms=5362 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=27 reason=short_confirmed_close
14:18:17.263 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=1 dst_ip=172.64.155.209 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1943 rx_bytes=3317 duration_ms=5362 stage=confirmed_timeout err=short_confirmed_close
14:18:17.281 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=rmnet0 tcp=172.64.155.209:443 sni=chatgpt.com drop=ipopt ttl=10 rx=3317 tx=1943 dur_ms=5390 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=28 reason=short_confirmed_close
14:18:17.286 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-drop epoch=0 iface=rmnet0 tcp=172.64.155.209:443 sni=chatgpt.com from=ipopt to=frag reason=short_confirmed_close
14:18:17.291 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=2 dst_ip=172.64.155.209 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1943 rx_bytes=3317 duration_ms=5390 stage=confirmed_timeout err=short_confirmed_close
14:18:17.318 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=rmnet0 tcp=172.64.155.209:443 sni=chatgpt.com drop=ipopt ttl=10 rx=3340 tx=1945 dur_ms=5427 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=59 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=28 reason=short_confirmed_close
14:18:17.323 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=3 dst_ip=172.64.155.209 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1945 rx_bytes=3340 duration_ms=5427 stage=confirmed_timeout err=short_confirmed_close
14:18:17.327 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=rmnet0 tcp=172.64.155.209:443 sni=chatgpt.com drop=ipopt ttl=10 rx=3340 tx=1913 dur_ms=5426 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=59 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=28 reason=short_confirmed_close
14:18:17.331 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-drop epoch=0 iface=rmnet0 tcp=172.64.155.209:443 sni=chatgpt.com from=ipopt to=frag reason=short_confirmed_close
14:18:17.336 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=4 dst_ip=172.64.155.209 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1913 rx_bytes=3340 duration_ms=5426 stage=confirmed_timeout err=short_confirmed_close
14:18:17.346 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=frag cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
14:18:17.350 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=frag cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
14:18:17.358 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-frag epoch=0 iface=rmnet0 cid=27 variant=tls_rec host=172.64.155.209 sni=chatgpt.com sni_found=true sni_start=577 sni_end=594 cuts=[581 585 589] segs=4 delay_ms=6 tx=1945 bytes=1945
14:18:17.362 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-frag epoch=0 iface=rmnet0 cid=28 variant=tls_rec host=172.64.155.209 sni=chatgpt.com sni_found=true sni_start=155 sni_end=172 cuts=[159 163 167] segs=4 delay_ms=6 tx=1945 bytes=1945
14:18:17.548 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=frag cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
14:18:17.562 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-frag epoch=0 iface=rmnet0 cid=29 variant=tls_rec host=172.64.155.209 sni=chatgpt.com sni_found=true sni_start=1880 sni_end=1897 cuts=[1884 1888 1892] segs=4 delay_ms=6 tx=1913 bytes=1913
14:18:17.720 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=rmnet0 tcp=172.64.155.209:443 sni=chatgpt.com drop=ipopt ttl=10 rx=3340 tx=2039 dur_ms=5338 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=119 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=29 reason=short_confirmed_close
14:18:17.724 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=5 dst_ip=172.64.155.209 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=2039 rx_bytes=3340 duration_ms=5338 stage=confirmed_timeout err=short_confirmed_close
14:18:17.738 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-drop epoch=0 iface=rmnet0 tcp=172.64.155.209:443 sni=chatgpt.com from=ipopt to=frag reason=short_confirmed_close
14:18:17.742 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=6 dst_ip=172.64.155.209 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=2009 rx_bytes=3342 duration_ms=5315 stage=confirmed_timeout err=short_confirmed_close
14:18:17.748 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=8 dst_ip=172.64.155.209 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=2009 rx_bytes=3340 duration_ms=5313 stage=confirmed_timeout err=short_confirmed_close
14:18:17.754 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-drop epoch=0 iface=rmnet0 tcp=172.64.155.209:443 sni=chatgpt.com from=ipopt to=frag reason=short_confirmed_close
14:18:17.760 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=7 dst_ip=172.64.155.209 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1977 rx_bytes=3342 duration_ms=5317 stage=confirmed_timeout err=short_confirmed_close
14:18:18.369 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=11 dst_ip=172.64.155.209 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1913 rx_bytes=3341 duration_ms=5325 stage=confirmed_timeout err=short_confirmed_close
14:18:18.375 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=10 dst_ip=172.64.155.209 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1943 rx_bytes=3341 duration_ms=5330 stage=confirmed_timeout err=short_confirmed_close
14:18:18.389 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-drop epoch=0 iface=rmnet0 tcp=172.64.155.209:443 sni=chatgpt.com from=ipopt to=frag reason=short_confirmed_close
14:18:18.400 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=9 dst_ip=172.64.155.209 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1943 rx_bytes=3341 duration_ms=5340 stage=confirmed_timeout err=short_confirmed_close
14:18:18.406 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=12 dst_ip=172.64.155.209 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1913 rx_bytes=3341 duration_ms=5340 stage=confirmed_timeout err=short_confirmed_close
14:18:19.196 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=13 dst_ip=172.64.155.209 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=2009 rx_bytes=3341 duration_ms=5326 stage=confirmed_timeout err=short_confirmed_close
14:18:19.211 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=16 dst_ip=172.64.155.209 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1913 rx_bytes=3341 duration_ms=5317 stage=confirmed_timeout err=short_confirmed_close
14:18:19.222 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=14 dst_ip=172.64.155.209 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1945 rx_bytes=3341 duration_ms=5334 stage=confirmed_timeout err=short_confirmed_close
14:18:19.231 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=15 dst_ip=172.64.155.209 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1943 rx_bytes=3316 duration_ms=5334 stage=confirmed_timeout err=short_confirmed_close
14:18:19.424 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=27 dst_ip=172.64.155.209 real_sni=chatgpt.com drop_mode=frag cfg_ttl=10 eff_ttl=0 measured_hops=14 tx_bytes=3060 rx_bytes=9645 duration_ms=2086 stage=short_confirmed_close err=short_confirmed_close
14:18:19.807 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=hops-measured epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com cfg_ttl=10 measured=14 ceiling=10 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached prev_ttl=10
14:18:19.813 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=hops-measured epoch=0 iface=rmnet0 hops host=172.64.155.209 measured=14 eff_ttl=10 mark=0
14:18:20.221 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=18 dst_ip=172.64.155.209 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1913 rx_bytes=3340 duration_ms=5311 stage=confirmed_timeout err=short_confirmed_close
14:18:20.227 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=19 dst_ip=172.64.155.209 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1977 rx_bytes=3342 duration_ms=5315 stage=confirmed_timeout err=short_confirmed_close
14:18:20.232 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=17 dst_ip=172.64.155.209 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=2009 rx_bytes=3342 duration_ms=5322 stage=confirmed_timeout err=short_confirmed_close
14:18:20.258 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=20 dst_ip=172.64.155.209 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1977 rx_bytes=3342 duration_ms=5319 stage=confirmed_timeout err=short_confirmed_close
14:18:21.618 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=21 dst_ip=172.64.155.209 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1945 rx_bytes=3340 duration_ms=5337 stage=confirmed_timeout err=short_confirmed_close
14:18:21.631 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=22 dst_ip=172.64.155.209 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1945 rx_bytes=3341 duration_ms=5310 stage=confirmed_timeout err=short_confirmed_close
14:18:21.804 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=23 dst_ip=172.64.155.209 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1977 rx_bytes=3340 duration_ms=5312 stage=confirmed_timeout err=short_confirmed_close
14:18:22.042 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=24 dst_ip=172.64.155.209 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1913 rx_bytes=3340 duration_ms=5315 stage=confirmed_timeout err=short_confirmed_close
14:18:22.052 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=25 dst_ip=172.64.155.209 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=2009 rx_bytes=3340 duration_ms=5312 stage=confirmed_timeout err=short_confirmed_close
14:18:22.218 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=26 dst_ip=172.64.155.209 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1977 rx_bytes=3340 duration_ms=5311 stage=confirmed_timeout err=short_confirmed_close
14:18:22.490 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=28 dst_ip=172.64.155.209 real_sni=chatgpt.com drop_mode=frag cfg_ttl=10 eff_ttl=0 measured_hops=14 tx_bytes=2971 rx_bytes=9597 duration_ms=5138 stage=confirmed_timeout err=short_confirmed_close
14:18:22.684 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=29 dst_ip=172.64.155.209 real_sni=chatgpt.com drop_mode=frag cfg_ttl=10 eff_ttl=0 measured_hops=14 tx_bytes=3088 rx_bytes=7360 duration_ms=5133 stage=confirmed_timeout err=short_confirmed_close
14:18:25.970 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com count=25 suppressed=24 iface=rmnet0
14:18:26.083 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=frag_tcp cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
14:18:26.088 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 cid=30 ip=172.64.155.209:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=frag_tcp cfg_drop=auto count=25 suppressed=24 iface=rmnet0
14:18:26.165 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-frag epoch=0 iface=rmnet0 cid=30 variant=tcp_seg host=172.64.155.209 sni=chatgpt.com sni_found=true sni_start=1907 sni_end=1924 cuts=[1911 1915 1919] segs=4 delay_ms=75 tx=1945 bytes=1945
14:18:26.271 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 first_rx_ms=106 srv_sid_len=32 decoy_sid_len=0 real_sid_len=32 match=real count=25 suppressed=24 iface=rmnet0
14:18:31.273 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 tcp=172.64.155.209:443 sni=chatgpt.com drop=frag_tcp ttl=0 rx=10284 tx=6229 dur_ms=5189 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=290 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=1 reason=short_confirmed_close count=25 suppressed=24 iface=rmnet0
14:18:31.284 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 iface=rmnet0 net_type=cellular host=172.64.155.209 sni=chatgpt.com ttl_s=90 reason=short_confirmed_close
14:18:31.293 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=30 dst_ip=172.64.155.209 real_sni=chatgpt.com drop_mode=frag_tcp cfg_ttl=10 eff_ttl=0 measured_hops=14 tx_bytes=6229 rx_bytes=10284 duration_ms=5189 stage=confirmed_timeout err=short_confirmed_close
14:18:31.948 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 iface=rmnet0 comp=fallback-plain host=172.64.155.209 sni=chatgpt.com iface=rmnet0 net_type=cellular reason=short_confirmed_close ttl_s=90
14:18:31.953 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=0 dst_ip=172.64.155.209 real_sni=- drop_mode=plain cfg_ttl=10 eff_ttl=0 measured_hops=0 tx_bytes=0 rx_bytes=0 duration_ms=0 stage=wrap_bypass err=plain_fallback:short_confirmed_close
14:18:41.931 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com count=3 suppressed=2 iface=rmnet0
14:18:42.038 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 iface=rmnet0 comp=fallback-plain host=172.64.155.209 sni=chatgpt.com iface=rmnet0 net_type=cellular reason=short_confirmed_close ttl_s=90
14:18:42.044 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=0 dst_ip=172.64.155.209 real_sni=- drop_mode=plain cfg_ttl=10 eff_ttl=0 measured_hops=0 tx_bytes=0 rx_bytes=0 duration_ms=0 stage=wrap_bypass err=plain_fallback:short_confirmed_close
14:18:53.537 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com count=12 suppressed=11 iface=rmnet0
14:18:53.619 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 iface=rmnet0 comp=fallback-plain host=172.64.155.209 sni=chatgpt.com iface=rmnet0 net_type=cellular reason=short_confirmed_close ttl_s=90
14:18:53.626 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=0 dst_ip=172.64.155.209 real_sni=- drop_mode=plain cfg_ttl=10 eff_ttl=0 measured_hops=0 tx_bytes=0 rx_bytes=0 duration_ms=0 stage=wrap_bypass err=plain_fallback:short_confirmed_close
14:19:07.299 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com count=6 suppressed=5 iface=rmnet0
14:19:07.401 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 iface=rmnet0 comp=fallback-plain host=172.64.155.209 sni=chatgpt.com iface=rmnet0 net_type=cellular reason=short_confirmed_close ttl_s=90
14:19:07.408 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=0 dst_ip=172.64.155.209 real_sni=- drop_mode=plain cfg_ttl=10 eff_ttl=0 measured_hops=0 tx_bytes=0 rx_bytes=0 duration_ms=0 stage=wrap_bypass err=plain_fallback:short_confirmed_close
14:19:27.217 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com count=4 suppressed=3 iface=rmnet0
14:19:27.320 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 iface=rmnet0 comp=fallback-plain host=172.64.155.209 sni=chatgpt.com iface=rmnet0 net_type=cellular reason=short_confirmed_close ttl_s=90
14:19:27.325 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=0 dst_ip=172.64.155.209 real_sni=- drop_mode=plain cfg_ttl=10 eff_ttl=0 measured_hops=0 tx_bytes=0 rx_bytes=0 duration_ms=0 stage=wrap_bypass err=plain_fallback:short_confirmed_close
```

## Errors (38)
```text
14:18:11.009 [XRAY][ERROR] [Xray] 2026/12/27 13:18:11.002966 [Warning] common/errors: The feature WebSocket transport (with ALPN http/1.1, etc.) is deprecated, not recommended for using and might be removed. Please migrate to XHTTP H2 & H3 as soon as possible.
14:18:11.013 [XRAY][ERROR] [Xray] 2026/12/27 13:18:11.003554 [Warning] common/errors: This feature "host" in "headers" is deprecated, will be removed soon and being migrated to independent "host". Please update your config(s) according to release note and documentation before removal.
14:18:11.099 [XRAY][ERROR] [Xray] 2026/12/27 13:18:11.098463 from tcp:127.0.0.1:35648 rejected  proxy/socks: failed to read request > EOF
14:18:11.101 [XRAY][ERROR] [Xray] 2026/12/27 13:18:11.098518 [Info] [2199854269] app/proxyman/inbound: connection ends > proxy/socks: failed to read request > proxy/socks: failed to read request > EOF
14:18:12.276 [XRAY][ERROR] [Xray] 2026/12/27 13:18:12.275164 [Error] [1901213895] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
14:18:12.325 [XRAY][ERROR] [Xray] 2026/12/27 13:18:12.317831 [Error] [1602258210] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
14:18:12.338 [XRAY][ERROR] [Xray] 2026/12/27 13:18:12.319198 [Error] [2508181352] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
14:18:12.346 [XRAY][ERROR] [Xray] 2026/12/27 13:18:12.319610 [Error] [2529866747] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
14:18:12.722 [XRAY][ERROR] [Xray] 2026/12/27 13:18:12.721902 [Error] [1901213895] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
14:18:12.739 [XRAY][ERROR] [Xray] 2026/12/27 13:18:12.739061 [Error] [2508181352] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
14:18:12.745 [XRAY][ERROR] [Xray] 2026/12/27 13:18:12.740981 [Error] [2529866747] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
14:18:12.749 [XRAY][ERROR] [Xray] 2026/12/27 13:18:12.741061 [Error] [1602258210] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
14:18:13.371 [XRAY][ERROR] [Xray] 2026/12/27 13:18:13.370405 [Error] [1602258210] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
14:18:13.380 [XRAY][ERROR] [Xray] 2026/12/27 13:18:13.375410 [Error] [1901213895] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
14:18:13.396 [XRAY][ERROR] [Xray] 2026/12/27 13:18:13.379128 [Error] [2508181352] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
14:18:13.402 [XRAY][ERROR] [Xray] 2026/12/27 13:18:13.385700 [Error] [2529866747] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
14:18:14.198 [XRAY][ERROR] [Xray] 2026/12/27 13:18:14.197873 [Error] [1602258210] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
14:18:14.205 [XRAY][ERROR] [Xray] 2026/12/27 13:18:14.200552 [Error] [2529866747] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
14:18:14.215 [XRAY][ERROR] [Xray] 2026/12/27 13:18:14.211910 [Error] [2508181352] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
14:18:14.232 [XRAY][ERROR] [Xray] 2026/12/27 13:18:14.231079 [Error] [1901213895] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
14:18:15.224 [XRAY][ERROR] [Xray] 2026/12/27 13:18:15.222114 [Error] [2508181352] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
14:18:15.233 [XRAY][ERROR] [Xray] 2026/12/27 13:18:15.225747 [Error] [2529866747] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
14:18:15.241 [XRAY][ERROR] [Xray] 2026/12/27 13:18:15.225849 [Error] [1602258210] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
14:18:15.259 [XRAY][ERROR] [Xray] 2026/12/27 13:18:15.258622 [Error] [1901213895] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
14:18:16.026 [XRAY][ERROR] [Xray] 2026/12/27 13:18:16.024485 [Info] [2508181352] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
14:18:16.029 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=1/3 duration_ms=4530 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
14:18:16.043 [XRAY][ERROR] [Xray] 2026/12/27 13:18:16.026974 [Info] [2529866747] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
14:18:16.059 [XRAY][ERROR] [Xray] 2026/12/27 13:18:16.027117 [Info] [1602258210] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
14:18:16.068 [XRAY][ERROR] [Xray] 2026/12/27 13:18:16.060524 [Info] [1901213895] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
14:18:16.620 [XRAY][ERROR] [Xray] 2026/12/27 13:18:16.619364 [Error] [2417081694] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
14:18:16.635 [XRAY][ERROR] [Xray] 2026/12/27 13:18:16.621441 [Error] [57405634] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
14:18:16.805 [XRAY][ERROR] [Xray] 2026/12/27 13:18:16.804321 [Error] [4042279944] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
14:18:17.043 [XRAY][ERROR] [Xray] 2026/12/27 13:18:17.042272 [Error] [57405634] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
14:18:17.049 [XRAY][ERROR] [Xray] 2026/12/27 13:18:17.045271 [Error] [2417081694] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
14:18:17.219 [XRAY][ERROR] [Xray] 2026/12/27 13:18:17.218105 [Error] [4042279944] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
14:18:30.630 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=2/5 duration_ms=14247 localProxy=127.0.0.1:1825 err=java.net.SocketTimeoutException: Read timed out cause=none
14:18:33.214 [XRAY][ERROR] [Xray] 2026/12/27 13:18:33.212478 [Info] [3865809280] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer request payload > websocket: close sent
14:18:45.656 [XRAY][ERROR] [Xray] 2026/12/27 13:18:45.655500 [Info] [4083303047] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > write tcp 127.0.0.1:1825->127.0.0.1:35836: write: broken pipe
```
