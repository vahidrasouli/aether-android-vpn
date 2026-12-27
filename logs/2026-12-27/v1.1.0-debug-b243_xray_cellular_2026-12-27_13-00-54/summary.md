# Diagnostic Session Summary

## Active Core & Session
- **Core**: `xray` (v`v26.12.22`)
- **Tunnel Chain**: `TUN (172.19.0.1) -> HEV -> Xray (127.0.0.1:1825) -> vless (ws+tls)`
- **Outbound Protocol / Transport**: `vless (ws+tls)`
- **Profile**: `Decoy222 ID 🇮🇩 | OK`
- **Build**: `v1.1.0-debug-b243` (`1.1.0-debug-b243`)
- **Device**: Android API `28` / ABI `arm64-v8a`
- **Network**: `cellular` | iface=`rmnet0` | MTU=`1400`
- **DPI Evasion Spec**: mode=`Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)` method=`swap` sni=`chatgpt.com` ttl=`10` drop=`auto` dns_redirect=`true`
- **Session Start (UTC)**: `2026-12-27T12:56:40Z`
- **Session End (UTC)**: `2026-12-27T13:00:54Z`
- **Duration**: `4m 14s`

## Aggregated Counters
| Metric | Count |
|---|---|
| `ssl-fail` | 7 |
| `no-answer` | 3 |
| `eof-step` | 0 |
| `eof-reset` | 0 |
| `settle-cap` | 6 |
| `fallback-drop` | 6 |
| `eof_cooldown` | 0 |
| `reached` | 0 |
| `fallback-plain` | 6 |
| `churn` | 0 |
| `redirects_10s (peak)` | 29 |

## Per-Host End-of-Session State
| Host | Drop | eff_ttl | ttl_fails | ipopt_fails |
|---|---|---|---|---|
| `172.64.155.209` | `ttl` | `10` | `-` | `-` |
| `104.18.32.47` | `ttl` | `10` | `2` | `0` |

## Top Repeated Destinations
- `188.114.99.0:443` — 178x
- `104.18.32.47:443` — 27x
- `127.0.0.1:1825` — 18x
- `149.154.167.92:443` — 12x
- `1.1.1.1:443` — 7x

## Updater (Last 5)
```text
13:56:40.159 [APP][UPDATER] [Updater] App updated to v1.1.0-debug-b243; relaunching MainActivity
```

## DPI_EVASION Timeline (140 events)
```text
13:58:29.631 [XRAY][DPI_EVASION] [Xray] Starting xray-core on 127.0.0.1:1825 [dpiEvasion=Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)] [iface=rmnet0 netType=cellular epoch=1]
13:58:30.490 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=loaded-spec epoch=0 iface=rmnet0 loaded mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=auto strict=false dns_redirect=true
13:58:30.598 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=rmnet0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
13:58:30.601 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=rmnet0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
13:58:30.625 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=rmnet0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
13:58:30.647 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=rmnet0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
13:58:30.713 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:58:30.729 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=rmnet0 cid=1 ip=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto
13:58:30.735 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:58:30.741 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=rmnet0 cid=2 ip=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto
13:58:30.746 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:58:30.748 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=rmnet0 cid=3 ip=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto
13:58:30.750 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:58:30.753 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=rmnet0 cid=4 ip=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto
13:58:30.802 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=rmnet0 swap_ms=79 settle_ms=77 settle_capped=false rtt_ms=155 pre_ms=0 post_ms=78 wmem_ms=0
13:58:30.806 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=rmnet0 fired cid=3 tcp=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=2009 swap_ms=79 settle_ms=77
13:58:30.810 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=rmnet0 swap_ms=78 settle_ms=77 settle_capped=false rtt_ms=154 pre_ms=0 post_ms=77 wmem_ms=0
13:58:30.813 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=rmnet0 fired cid=2 tcp=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=1945 swap_ms=78 settle_ms=77
13:58:30.816 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=rmnet0 swap_ms=75 settle_ms=74 settle_capped=false rtt_ms=148 pre_ms=0 post_ms=74 wmem_ms=0
13:58:30.819 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=rmnet0 fired cid=4 tcp=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=1977 swap_ms=75 settle_ms=74
13:58:30.821 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=rmnet0 swap_ms=77 settle_ms=75 settle_capped=false rtt_ms=151 pre_ms=0 post_ms=77 wmem_ms=0
13:58:30.823 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=rmnet0 fired cid=1 tcp=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=1977 swap_ms=77 settle_ms=75
13:58:31.040 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=rmnet0 first_rx_ms=316 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
13:58:31.046 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=rmnet0 first_rx_ms=311 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
13:58:31.058 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=rmnet0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com
13:58:31.060 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=rmnet0 first_rx_ms=318 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
13:58:31.073 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=rmnet0 first_rx_ms=320 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
13:58:31.157 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:58:31.159 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=rmnet0 cid=5 ip=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt cfg_drop=auto
13:58:31.162 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:58:31.167 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:58:31.173 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:58:31.250 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=rmnet0 swap_ms=82 settle_ms=82 settle_capped=false rtt_ms=164 pre_ms=0 post_ms=82 wmem_ms=0
13:58:31.254 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=rmnet0 fired cid=7 tcp=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ipopt path=memfd+ipopt real_bytes=2009 swap_ms=82 settle_ms=82
13:58:31.501 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=rmnet0 first_rx_ms=322 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
13:58:31.805 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:58:31.812 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:58:31.819 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:58:31.824 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:58:32.690 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:58:32.697 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:58:32.702 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:58:32.706 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:58:33.733 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:58:33.743 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:58:33.750 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:58:33.754 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:58:35.055 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:58:35.089 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:58:35.333 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:58:35.494 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:58:35.500 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:58:35.758 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ipopt cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:58:36.073 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=rmnet0 tcp=104.18.32.47:443 sni=chatgpt.com drop=ipopt ttl=10 rx=3341 tx=2039 dur_ms=5324 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=28 reason=short_confirmed_close
13:58:36.079 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=3 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=2039 rx_bytes=3341 duration_ms=5325 stage=confirmed_timeout err=short_confirmed_close
13:58:36.085 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=rmnet0 tcp=104.18.32.47:443 sni=chatgpt.com drop=ipopt ttl=10 rx=3341 tx=2007 dur_ms=5330 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=28 reason=short_confirmed_close
13:58:36.091 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-drop epoch=0 iface=rmnet0 tcp=104.18.32.47:443 sni=chatgpt.com from=ipopt to=frag reason=short_confirmed_close
13:58:36.095 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=1 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=2007 rx_bytes=3341 duration_ms=5330 stage=confirmed_timeout err=short_confirmed_close
13:58:36.101 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=rmnet0 tcp=104.18.32.47:443 sni=chatgpt.com drop=ipopt ttl=10 rx=3341 tx=1975 dur_ms=5331 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=59 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=28 reason=short_confirmed_close
13:58:36.107 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=2 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1975 rx_bytes=3341 duration_ms=5332 stage=confirmed_timeout err=short_confirmed_close
13:58:36.113 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=rmnet0 tcp=104.18.32.47:443 sni=chatgpt.com drop=ipopt ttl=10 rx=3341 tx=2007 dur_ms=5329 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=59 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=28 reason=short_confirmed_close
13:58:36.117 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-drop epoch=0 iface=rmnet0 tcp=104.18.32.47:443 sni=chatgpt.com from=ipopt to=frag reason=short_confirmed_close
13:58:36.121 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=4 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=2007 rx_bytes=3341 duration_ms=5329 stage=confirmed_timeout err=short_confirmed_close
13:58:36.130 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=frag cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:58:36.140 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=frag cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:58:36.145 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-frag epoch=0 iface=rmnet0 cid=27 host=104.18.32.47 sni=chatgpt.com sni_found=true sni_start=1887 sni_end=1904 cuts=[1891 1895 1899] segs=4 delay_ms=6 bytes=1913
13:58:36.150 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-frag epoch=0 iface=rmnet0 cid=28 host=104.18.32.47 sni=chatgpt.com sni_found=true sni_start=328 sni_end=345 cuts=[332 336 340] segs=4 delay_ms=6 bytes=1977
13:58:36.442 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=frag cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
13:58:36.456 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-frag epoch=0 iface=rmnet0 cid=29 host=104.18.32.47 sni=chatgpt.com sni_found=true sni_start=1955 sni_end=1972 cuts=[1959 1963 1967] segs=4 delay_ms=6 bytes=1977
13:58:36.501 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=rmnet0 tcp=104.18.32.47:443 sni=chatgpt.com drop=ipopt ttl=10 rx=3341 tx=1945 dur_ms=5327 rtt_ms=0 plain_rem_s=0 ipopt_cd_s=119 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=29 reason=short_confirmed_close
13:58:36.507 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=8 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1945 rx_bytes=3341 duration_ms=5327 stage=confirmed_timeout err=short_confirmed_close
13:58:36.515 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-drop epoch=0 iface=rmnet0 tcp=104.18.32.47:443 sni=chatgpt.com from=ipopt to=frag reason=short_confirmed_close
13:58:36.520 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=5 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1945 rx_bytes=3341 duration_ms=5345 stage=confirmed_timeout err=short_confirmed_close
13:58:36.529 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=6 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1975 rx_bytes=3341 duration_ms=5346 stage=confirmed_timeout err=short_confirmed_close
13:58:36.533 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-drop epoch=0 iface=rmnet0 tcp=104.18.32.47:443 sni=chatgpt.com from=ipopt to=frag reason=short_confirmed_close
13:58:36.537 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=7 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=2039 rx_bytes=3341 duration_ms=5346 stage=confirmed_timeout err=short_confirmed_close
13:58:37.170 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=11 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=2009 rx_bytes=3341 duration_ms=5354 stage=confirmed_timeout err=short_confirmed_close
13:58:37.176 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-drop epoch=0 iface=rmnet0 tcp=104.18.32.47:443 sni=chatgpt.com from=ipopt to=frag reason=short_confirmed_close
13:58:37.183 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=9 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1977 rx_bytes=3341 duration_ms=5365 stage=confirmed_timeout err=short_confirmed_close
13:58:37.187 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=10 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1977 rx_bytes=3341 duration_ms=5359 stage=confirmed_timeout err=short_confirmed_close
13:58:37.193 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=12 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=2009 rx_bytes=3340 duration_ms=5360 stage=confirmed_timeout err=short_confirmed_close
13:58:38.034 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=13 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=2007 rx_bytes=3340 duration_ms=5343 stage=confirmed_timeout err=short_confirmed_close
13:58:38.047 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=14 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1975 rx_bytes=3340 duration_ms=5340 stage=confirmed_timeout err=short_confirmed_close
13:58:38.058 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=15 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1975 rx_bytes=3341 duration_ms=5337 stage=confirmed_timeout err=short_confirmed_close
13:58:38.064 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=16 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1945 rx_bytes=3342 duration_ms=5350 stage=confirmed_timeout err=short_confirmed_close
13:58:38.609 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=hops-measured epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com cfg_ttl=10 measured=14 ceiling=10 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached prev_ttl=10
13:58:38.619 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=hops-measured epoch=0 iface=rmnet0 hops host=104.18.32.47 measured=14 eff_ttl=10 mark=0
13:58:39.038 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=17 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1975 rx_bytes=3341 duration_ms=5304 stage=confirmed_timeout err=short_confirmed_close
13:58:39.055 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=18 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1977 rx_bytes=3341 duration_ms=5310 stage=confirmed_timeout err=short_confirmed_close
13:58:39.061 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=19 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1977 rx_bytes=3340 duration_ms=5314 stage=confirmed_timeout err=short_confirmed_close
13:58:39.073 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=20 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=2009 rx_bytes=3341 duration_ms=5323 stage=confirmed_timeout err=short_confirmed_close
13:58:40.386 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=21 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=2007 rx_bytes=3342 duration_ms=5330 stage=confirmed_timeout err=short_confirmed_close
13:58:40.399 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=22 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=2039 rx_bytes=3342 duration_ms=5296 stage=confirmed_timeout err=short_confirmed_close
13:58:40.650 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=23 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1913 rx_bytes=3341 duration_ms=5317 stage=confirmed_timeout err=short_confirmed_close
13:58:40.827 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=24 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=2039 rx_bytes=3341 duration_ms=5332 stage=confirmed_timeout err=short_confirmed_close
13:58:40.841 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=25 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=2007 rx_bytes=3341 duration_ms=5337 stage=confirmed_timeout err=short_confirmed_close
13:58:41.135 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=26 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ipopt cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=1913 rx_bytes=3342 duration_ms=5376 stage=confirmed_timeout err=short_confirmed_close
13:58:41.256 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=27 dst_ip=104.18.32.47 real_sni=chatgpt.com drop_mode=frag cfg_ttl=10 eff_ttl=0 measured_hops=14 tx_bytes=2939 rx_bytes=9590 duration_ms=5125 stage=confirmed_timeout err=short_confirmed_close
13:58:41.267 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 iface=rmnet0 net_type=cellular host=104.18.32.47 sni=chatgpt.com ttl_s=90 reason=short_confirmed_close
13:58:41.276 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=28 dst_ip=104.18.32.47 real_sni=chatgpt.com drop_mode=frag cfg_ttl=10 eff_ttl=0 measured_hops=14 tx_bytes=3003 rx_bytes=9587 duration_ms=5127 stage=confirmed_timeout err=short_confirmed_close
13:58:41.570 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=29 dst_ip=104.18.32.47 real_sni=chatgpt.com drop_mode=frag cfg_ttl=10 eff_ttl=0 measured_hops=14 tx_bytes=2867 rx_bytes=4400 duration_ms=5128 stage=confirmed_timeout err=short_confirmed_close
13:58:48.507 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=25 suppressed=24 iface=rmnet0
13:58:48.578 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 iface=rmnet0 comp=fallback-plain host=104.18.32.47 sni=chatgpt.com iface=rmnet0 net_type=cellular reason=short_confirmed_close ttl_s=90
13:58:48.582 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=0 dst_ip=104.18.32.47 real_sni=- drop_mode=plain cfg_ttl=10 eff_ttl=0 measured_hops=0 tx_bytes=0 rx_bytes=0 duration_ms=0 stage=wrap_bypass err=plain_fallback:short_confirmed_close
13:58:59.655 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=6 suppressed=5 iface=rmnet0
13:58:59.745 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 iface=rmnet0 comp=fallback-plain host=104.18.32.47 sni=chatgpt.com iface=rmnet0 net_type=cellular reason=short_confirmed_close ttl_s=90
13:58:59.749 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=0 dst_ip=104.18.32.47 real_sni=- drop_mode=plain cfg_ttl=10 eff_ttl=0 measured_hops=0 tx_bytes=0 rx_bytes=0 duration_ms=0 stage=wrap_bypass err=plain_fallback:short_confirmed_close
13:59:16.326 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=2 suppressed=1 iface=rmnet0
13:59:16.412 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 iface=rmnet0 comp=fallback-plain host=104.18.32.47 sni=chatgpt.com iface=rmnet0 net_type=cellular reason=short_confirmed_close ttl_s=90
13:59:16.419 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=0 dst_ip=104.18.32.47 real_sni=- drop_mode=plain cfg_ttl=10 eff_ttl=0 measured_hops=0 tx_bytes=0 rx_bytes=0 duration_ms=0 stage=wrap_bypass err=plain_fallback:short_confirmed_close
13:59:29.222 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=3 suppressed=2 iface=rmnet0
13:59:29.340 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 iface=rmnet0 comp=fallback-plain host=104.18.32.47 sni=chatgpt.com iface=rmnet0 net_type=cellular reason=short_confirmed_close ttl_s=90
13:59:29.349 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=0 dst_ip=104.18.32.47 real_sni=- drop_mode=plain cfg_ttl=10 eff_ttl=0 measured_hops=0 tx_bytes=0 rx_bytes=0 duration_ms=0 stage=wrap_bypass err=plain_fallback:short_confirmed_close
13:59:40.571 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=7 suppressed=6 iface=rmnet0
13:59:40.636 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-plain epoch=0 iface=rmnet0 comp=fallback-plain host=104.18.32.47 sni=chatgpt.com iface=rmnet0 net_type=cellular reason=short_confirmed_close ttl_s=90
13:59:40.639 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=0 dst_ip=104.18.32.47 real_sni=- drop_mode=plain cfg_ttl=10 eff_ttl=0 measured_hops=0 tx_bytes=0 rx_bytes=0 duration_ms=0 stage=wrap_bypass err=plain_fallback:short_confirmed_close
14:00:27.246 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 dns-redirect target=188.114.99.0:443 resolved=104.18.32.47:443 sni=chatgpt.com count=4 suppressed=3 iface=rmnet0
14:00:27.371 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
14:00:27.374 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 cid=30 ip=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto count=25 suppressed=24 iface=rmnet0
14:00:27.377 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
14:00:27.423 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 swap_ms=46 settle_ms=46 settle_capped=false rtt_ms=185 pre_ms=0 post_ms=46 wmem_ms=0 count=22 suppressed=21 iface=rmnet0
14:00:27.426 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 fired cid=30 tcp=104.18.32.47:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl path=memfd+ttl real_bytes=1977 swap_ms=46 settle_ms=46 count=22 suppressed=21 iface=rmnet0
14:00:27.662 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 first_rx_ms=275 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real count=25 suppressed=24 iface=rmnet0
14:00:27.777 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
14:00:28.373 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=104.18.32.47 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
14:00:30.425 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=no-answer epoch=0 iface=rmnet0 no-answer tcp=104.18.32.47:443 sni=chatgpt.com drop=ttl ttl=10 window=3s
14:00:31.424 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=no-answer epoch=0 iface=rmnet0 no-answer tcp=104.18.32.47:443 sni=chatgpt.com drop=ttl ttl=10 window=3s
14:00:31.428 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=fallback-drop epoch=0 tcp=104.18.32.47:443 sni=chatgpt.com from=ttl to=plain forgiven=false count=9 suppressed=8 iface=rmnet0
14:00:32.663 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 tcp=104.18.32.47:443 sni=chatgpt.com drop=ttl ttl=10 rx=3341 tx=2009 dur_ms=5284 rtt_ms=0 plain_rem_s=598 ipopt_cd_s=188 ttl_fails=2 ipopt_fails=0 eof_fails=0 redirects_10s=4 reason=short_confirmed_close count=25 suppressed=24 iface=rmnet0
14:00:32.674 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=31 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=2009 rx_bytes=3341 duration_ms=5285 stage=confirmed_timeout err=short_confirmed_close
14:00:32.808 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=rmnet0 host=172.64.155.209 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=14 ceiling=12 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
14:00:33.067 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=rmnet0 conn_id=32 dst_ip=104.18.32.47 real_sni=xx.jimobenpao.com drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=14 tx_bytes=2009 rx_bytes=3341 duration_ms=5291 stage=confirmed_timeout err=short_confirmed_close
14:00:35.861 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=no-answer epoch=0 iface=rmnet0 no-answer tcp=172.64.155.209:443 sni=chatgpt.com drop=ttl ttl=10 window=3s
14:00:36.695 [XRAY][DPI_EVASION] [System] lvl=WARN comp=health-stall reason=SSL handshake timed out trigger=[DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 tcp=104.18.32.47:443 sni=chatgpt.com drop=ttl ttl=10 rx=3341 tx=2009 dur_ms=
14:00:37.936 [XRAY][DPI_EVASION] [Xray] Starting xray-core on 127.0.0.1:1825 [dpiEvasion=Decoy SNI (chatgpt.com, swap, TTL 10, DNS redirect)] [iface=rmnet0 netType=cellular epoch=2]
14:00:38.621 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=loaded-spec epoch=0 iface=rmnet0 loaded mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=auto strict=false dns_redirect=true
14:00:38.739 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=rmnet0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
14:00:38.746 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=rmnet0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
14:00:38.762 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=rmnet0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
14:00:38.766 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=dns-redirect epoch=0 iface=rmnet0 dns-redirect target=188.114.99.0:443 resolved=172.64.155.209:443 sni=chatgpt.com
```

## Errors (50)
```text
13:58:29.951 [XRAY][ERROR] [Xray] 2026/12/27 12:58:29.950178 [Warning] common/errors: The feature WebSocket transport (with ALPN http/1.1, etc.) is deprecated, not recommended for using and might be removed. Please migrate to XHTTP H2 & H3 as soon as possible.
13:58:29.956 [XRAY][ERROR] [Xray] 2026/12/27 12:58:29.951108 [Warning] common/errors: This feature "host" in "headers" is deprecated, will be removed soon and being migrated to independent "host". Please update your config(s) according to release note and documentation before removal.
13:58:30.110 [XRAY][ERROR] [Xray] 2026/12/27 12:58:30.109876 from tcp:127.0.0.1:34924 rejected  proxy/socks: failed to read request > EOF
13:58:30.114 [XRAY][ERROR] [Xray] 2026/12/27 12:58:30.109947 [Info] [2261169994] app/proxyman/inbound: connection ends > proxy/socks: failed to read request > proxy/socks: failed to read request > EOF
13:58:31.051 [XRAY][ERROR] [Xray] 2026/12/27 12:58:31.040957 [Error] [3768297471] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:58:31.061 [XRAY][ERROR] [Xray] 2026/12/27 12:58:31.044167 [Error] [97224595] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:58:31.067 [XRAY][ERROR] [Xray] 2026/12/27 12:58:31.045200 [Error] [3038544950] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:58:31.075 [XRAY][ERROR] [Xray] 2026/12/27 12:58:31.050169 [Error] [544942472] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:58:31.509 [XRAY][ERROR] [Xray] 2026/12/27 12:58:31.503287 [Error] [544942472] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:58:31.515 [XRAY][ERROR] [Xray] 2026/12/27 12:58:31.503846 [Error] [97224595] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:58:31.522 [XRAY][ERROR] [Xray] 2026/12/27 12:58:31.504619 [Error] [3768297471] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:58:31.534 [XRAY][ERROR] [Xray] 2026/12/27 12:58:31.505647 [Error] [3038544950] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:58:32.173 [XRAY][ERROR] [Xray] 2026/12/27 12:58:32.171750 [Error] [3768297471] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:58:32.183 [XRAY][ERROR] [Xray] 2026/12/27 12:58:32.177357 [Error] [3038544950] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:58:32.190 [XRAY][ERROR] [Xray] 2026/12/27 12:58:32.177516 [Error] [97224595] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:58:32.204 [XRAY][ERROR] [Xray] 2026/12/27 12:58:32.178939 [Error] [544942472] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:58:33.037 [XRAY][ERROR] [Xray] 2026/12/27 12:58:33.035521 [Error] [3038544950] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:58:33.056 [XRAY][ERROR] [Xray] 2026/12/27 12:58:33.041042 [Error] [97224595] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:58:33.065 [XRAY][ERROR] [Xray] 2026/12/27 12:58:33.046510 [Error] [544942472] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:58:33.073 [XRAY][ERROR] [Xray] 2026/12/27 12:58:33.049156 [Error] [3768297471] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:58:34.044 [XRAY][ERROR] [Xray] 2026/12/27 12:58:34.043319 [Error] [3038544950] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:58:34.056 [XRAY][ERROR] [Xray] 2026/12/27 12:58:34.055805 [Error] [544942472] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:58:34.066 [XRAY][ERROR] [Xray] 2026/12/27 12:58:34.058615 [Error] [97224595] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:58:34.075 [XRAY][ERROR] [Xray] 2026/12/27 12:58:34.074636 [Error] [3768297471] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:58:34.852 [XRAY][ERROR] [Xray] 2026/12/27 12:58:34.844891 [Info] [3038544950] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
13:58:34.864 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=1/3 duration_ms=4454 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
13:58:34.871 [XRAY][ERROR] [Xray] 2026/12/27 12:58:34.857472 [Info] [544942472] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
13:58:34.878 [XRAY][ERROR] [Xray] 2026/12/27 12:58:34.862310 [Info] [97224595] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
13:58:34.886 [XRAY][ERROR] [Xray] 2026/12/27 12:58:34.875688 [Info] [3768297471] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: failed to find an available destination > common/retry: [transport/internet/websocket: failed to dial WebSocket > transport/internet/websocket: failed to dial to (wss://188.114.99.0/):  > local error: tls: bad record MAC] > common/retry: all retry attempts failed
13:58:35.386 [XRAY][ERROR] [Xray] 2026/12/27 12:58:35.385655 [Error] [1981906365] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:58:35.391 [XRAY][ERROR] [Xray] 2026/12/27 12:58:35.385749 [Error] [3095465972] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:58:35.651 [XRAY][ERROR] [Xray] 2026/12/27 12:58:35.650638 [Error] [2764795534] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:58:35.828 [XRAY][ERROR] [Xray] 2026/12/27 12:58:35.827166 [Error] [1981906365] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:58:35.837 [XRAY][ERROR] [Xray] 2026/12/27 12:58:35.836821 [Error] [3095465972] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:58:36.136 [XRAY][ERROR] [Xray] 2026/12/27 12:58:36.135658 [Error] [2764795534] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
13:58:47.247 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=2/5 duration_ms=12026 localProxy=127.0.0.1:1825 err=java.net.SocketTimeoutException: SSL handshake timed out cause=none
13:58:50.822 [XRAY][ERROR] [Xray] 2026/12/27 12:58:50.820695 [Info] [2976843831] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer request payload > websocket: close sent
14:00:27.670 [XRAY][ERROR] [Xray] 2026/12/27 13:00:27.669274 [Error] [3625406821] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
14:00:28.072 [XRAY][ERROR] [Xray] 2026/12/27 13:00:28.070824 [Error] [3625406821] transport/internet/websocket: failed to dial to 188.114.99.0:443 > local error: tls: bad record MAC
14:00:36.693 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=1/1 duration_ms=4019 localProxy=127.0.0.1:1825 err=java.net.SocketTimeoutException: SSL handshake timed out cause=none
14:00:38.164 [XRAY][ERROR] [Xray] 2026/12/27 13:00:38.164241 [Warning] common/errors: The feature WebSocket transport (with ALPN http/1.1, etc.) is deprecated, not recommended for using and might be removed. Please migrate to XHTTP H2 & H3 as soon as possible.
14:00:38.166 [XRAY][ERROR] [Xray] 2026/12/27 13:00:38.165114 [Warning] common/errors: This feature "host" in "headers" is deprecated, will be removed soon and being migrated to independent "host". Please update your config(s) according to release note and documentation before removal.
14:00:38.261 [XRAY][ERROR] [Xray] 2026/12/27 13:00:38.260809 from tcp:127.0.0.1:35252 rejected  proxy/socks: failed to read request > EOF
14:00:38.263 [XRAY][ERROR] [Xray] 2026/12/27 13:00:38.260883 [Info] [2961940959] app/proxyman/inbound: connection ends > proxy/socks: failed to read request > proxy/socks: failed to read request > EOF
14:00:38.858 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=1/3 duration_ms=296 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
14:00:39.242 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=2/5 duration_ms=6 localProxy=127.0.0.1:1825 err=java.net.ConnectException: failed to connect to 127.0.0.1/127.0.0.1 (port 1825) from /127.0.0.1 (port 35306) after 12000ms: isConnected failed: ECONNREFUSED (Connection refused) cause=ErrnoException: isConnected failed: ECONNREFUSED (Connection refused)
14:00:40.451 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=3/5 duration_ms=5 localProxy=127.0.0.1:1825 err=java.net.ConnectException: failed to connect to 127.0.0.1/127.0.0.1 (port 1825) from /127.0.0.1 (port 35322) after 12000ms: isConnected failed: ECONNREFUSED (Connection refused) cause=ErrnoException: isConnected failed: ECONNREFUSED (Connection refused)
14:00:42.261 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=4/5 duration_ms=5 localProxy=127.0.0.1:1825 err=java.net.ConnectException: failed to connect to 127.0.0.1/127.0.0.1 (port 1825) from /127.0.0.1 (port 35330) after 12000ms: isConnected failed: ECONNREFUSED (Connection refused) cause=ErrnoException: isConnected failed: ECONNREFUSED (Connection refused)
14:00:44.677 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=5/5 duration_ms=10 localProxy=127.0.0.1:1825 err=java.net.ConnectException: failed to connect to 127.0.0.1/127.0.0.1 (port 1825) from /127.0.0.1 (port 35332) after 12000ms: isConnected failed: ECONNREFUSED (Connection refused) cause=ErrnoException: isConnected failed: ECONNREFUSED (Connection refused)
14:00:44.698 [APP][ERROR] [System] Error: SSLHandshakeException: Connection closed by peer (NativeCrypto.java:-2)
```
