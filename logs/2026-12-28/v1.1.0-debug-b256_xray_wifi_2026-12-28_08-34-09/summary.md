# Diagnostic Session Summary

## Active Core & Session
- **Core**: `xray` (v`v26.12.22`)
- **Tunnel Chain**: `TUN (172.19.0.1) -> HEV -> Xray (127.0.0.1:1825) -> vless (tcp+tls)`
- **Outbound Protocol / Transport**: `vless (tcp+tls)`
- **Profile**: `F&F US 🇺🇸 | @Raydikalx | 92B1A9 | 5dbcc3`
- **Build**: `v1.1.0-debug-b256` (`1.1.0-debug-b256`)
- **Device**: Android API `28` / ABI `arm64-v8a`
- **Network**: `wifi` | iface=`wlan0` | MTU=`1500`
- **DPI Evasion Spec**: mode=`Decoy SNI (chatgpt.com, swap, TTL 10)` method=`swap` sni=`chatgpt.com` ttl=`10` drop=`auto` dns_redirect=`false`
- **Session Start (UTC)**: `2026-12-28T08:32:13Z`
- **Session End (UTC)**: `2026-12-28T08:34:09Z`
- **Duration**: `1m 56s`

## Aggregated Counters
| Metric | Count |
|---|---|
| `ssl-fail` | 3 |
| `no-answer` | 3 |
| `eof-step` | 0 |
| `eof-reset` | 0 |
| `settle-cap` | 7 |
| `fallback-drop` | 0 |
| `eof_cooldown` | 0 |
| `reached` | 0 |
| `fallback-plain` | 0 |
| `churn` | 0 |
| `redirects_10s (peak)` | 0 |

## Per-Host End-of-Session State
| Host | Drop | eff_ttl | ttl_fails | ipopt_fails |
|---|---|---|---|---|
| `188.114.99.0` | `ttl` | `10` | `0` | `0` |

## Top Repeated Destinations
- `188.114.99.0:443` — 60x
- `149.154.167.92:443` — 15x
- `149.154.167.91:443` — 9x
- `127.0.0.1:1825` — 7x
- `149.154.165.136:443` — 6x

## Updater (Last 5)
_No UPDATER lines recorded._

## DPI_EVASION Timeline (49 events)
```text
09:32:13.263 [XRAY][DPI_EVASION] [Xray] Starting xray-core on 127.0.0.1:1825 [dpiEvasion=Decoy SNI (chatgpt.com, swap, TTL 10)] [iface=wlan0 netType=wifi epoch=1]
09:32:14.163 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=loaded-spec epoch=0 iface=wlan0 loaded mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=auto strict=false dns_redirect=false
09:32:17.100 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
09:32:17.103 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=1 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto
09:32:17.179 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
09:32:17.184 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=2 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto
09:32:17.189 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=55 settle_ms=50 settle_capped=true rtt_ms=4392 pre_ms=2 post_ms=53 wmem_ms=0
09:32:17.193 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=1 tcp=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl path=memfd+ttl real_bytes=1596 swap_ms=55 settle_ms=50
09:32:17.234 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=51 settle_ms=50 settle_capped=true rtt_ms=4350 pre_ms=0 post_ms=50 wmem_ms=0
09:32:17.237 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=2 tcp=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl path=memfd+ttl real_bytes=1596 swap_ms=51 settle_ms=50
09:32:17.735 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=13 ceiling=11 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=cached
09:32:17.740 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=3 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto
09:32:17.793 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=51 settle_ms=50 settle_capped=true rtt_ms=4686 pre_ms=0 post_ms=51 wmem_ms=0
09:32:17.797 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=3 tcp=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl path=memfd+ttl real_bytes=1596 swap_ms=51 settle_ms=50
09:32:20.187 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=settle-cap epoch=0 iface=wlan0 transient no-answer ignored tcp=188.114.99.0:443 sni=chatgpt.com drop=ttl ttl=10 settle_capped=true grace=true suppressed=1/2
09:32:20.236 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=settle-cap epoch=0 iface=wlan0 transient no-answer ignored tcp=188.114.99.0:443 sni=chatgpt.com drop=ttl ttl=10 settle_capped=true grace=true suppressed=2/2
09:32:20.794 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=no-answer epoch=0 iface=wlan0 no-answer tcp=188.114.99.0:443 sni=chatgpt.com drop=ttl ttl=10 window=3s
09:32:22.083 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=4898 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
09:32:22.890 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=hops-measured epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com cfg_ttl=10 measured=25 ceiling=10 cached_ttl=0 eof_fails=0 final_eff_ttl=10 src=init prev_ttl=10
09:32:22.897 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=INFO comp=hops-measured epoch=0 iface=wlan0 hops host=188.114.99.0 measured=25 eff_ttl=10 mark=0
09:32:24.912 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
09:32:24.918 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=25 ceiling=23 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=measured
09:32:24.925 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=4 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto
09:32:24.931 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=warm host=188.114.99.0 net=wlan0|wifi warmed=1 pool=1
09:32:24.972 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=7841 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=neither
09:32:24.978 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=drain reason=ssl_fail host=188.114.99.0 net=wlan0|wifi closed=1 discard_ttl=0 discard_net=0 discard_state=0 discard_ssl_fail=1 discard_mismatch=0
09:32:24.985 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=4 dst_ip=188.114.99.0 real_sni=- drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=25 tx_bytes=0 rx_bytes=0 duration_ms=59 stage=no_attempt_close err=clean_close
09:32:24.998 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=ssl-fail epoch=0 iface=wlan0 net_type=wifi conn_id=1 dst_ip=188.114.99.0 real_sni=proxy.csctvawtfagent.com decoy_sni=chatgpt.com path=memfd+ttl eff_ttl=10 hops=13 swap_ms=55 settle_ms=50 rx_bytes=1440 rst=false match=neither err_class=eof rtt_ms=3833 plain_rem_s=0 ipopt_cd_s=0 ttl_fails=0 ipopt_fails=0 eof_fails=0 redirects_10s=0 reason=eof
09:32:25.010 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=1 dst_ip=188.114.99.0 real_sni=proxy.csctvawtfagent.com drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=1603 rx_bytes=1440 duration_ms=7871 stage=unverified_handshake_close err=io.EOF
09:32:25.212 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
09:32:25.214 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=25 ceiling=23 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=measured
09:32:25.217 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 iface=wlan0 cid=5 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto
09:32:25.267 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=50 settle_ms=50 settle_capped=true rtt_ms=301 pre_ms=0 post_ms=50 wmem_ms=0
09:32:25.271 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=5 tcp=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl path=memfd+ttl real_bytes=1596 swap_ms=50 settle_ms=50
09:32:25.939 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=721 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
09:32:25.980 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=8236 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
09:32:27.729 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=WARN comp=unrelated-target epoch=0 iface=wlan0 warning target=188.114.99.0 looks unrelated to decoy sni=chatgpt.com (dns_redirect=off)
09:32:27.735 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=25 ceiling=23 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=measured
09:32:27.744 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=warm host=188.114.99.0 net=wlan0|wifi warmed=2 pool=1
09:32:52.084 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=6 dst_ip=188.114.99.0 real_sni=- drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=25 tx_bytes=0 rx_bytes=0 duration_ms=24333 stage=no_attempt_close err=clean_close
09:32:52.090 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=discard host=188.114.99.0 net=wlan0|wifi closed=1 discard_ttl=1 discard_net=0 discard_state=0 discard_ssl_fail=1 discard_mismatch=0
09:32:52.283 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=25 ceiling=23 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=measured
09:32:52.286 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=wrap-decoy epoch=0 cid=7 ip=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl cfg_drop=auto count=2 suppressed=1 iface=wlan0
09:32:52.339 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=swap-timing epoch=0 iface=wlan0 swap_ms=51 settle_ms=50 settle_capped=true rtt_ms=324 pre_ms=0 post_ms=51 wmem_ms=0
09:32:52.342 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=fire-decoy epoch=0 iface=wlan0 fired cid=7 tcp=188.114.99.0:443 mode=decoy_sni method=swap sni=chatgpt.com ttl=10 drop=ttl path=memfd+ttl real_bytes=1596 swap_ms=51 settle_ms=50
09:32:52.594 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=sh-classify epoch=0 iface=wlan0 first_rx_ms=306 srv_sid_len=32 decoy_sid_len=32 real_sid_len=32 match=real
09:32:54.148 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=ttl-pick epoch=0 iface=wlan0 host=188.114.99.0 sni=chatgpt.com drop=ttl cfg_ttl=10 measured=25 ceiling=23 cached_ttl=10 eof_fails=0 final_eff_ttl=10 src=measured
09:32:54.152 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=prewarm-pool epoch=0 iface=wlan0 event=warm host=188.114.99.0 net=wlan0|wifi warmed=3 pool=1
09:33:31.904 [XRAY][DPI_EVASION] [Xray] [DpiEvasion] lvl=DEBUG comp=conn-trace epoch=0 iface=wlan0 conn_id=3 dst_ip=188.114.99.0 real_sni=proxy.csctvawtfagent.com drop_mode=ttl cfg_ttl=10 eff_ttl=10 measured_hops=13 tx_bytes=37016 rx_bytes=18326 duration_ms=74169 stage=confirmed_close err=clean_close
```

## Errors (27)
```text
09:32:13.744 [XRAY][ERROR] [Xray] 2026/12/28 08:32:13.738574 [Info] [3620967075] app/proxyman/inbound: connection ends > proxy/socks: failed to read request > proxy/socks: failed to read request > EOF
09:32:13.747 [XRAY][ERROR] [Xray] 2026/12/28 08:32:13.738746 from tcp:127.0.0.1:35606 rejected  proxy/socks: failed to read request > EOF
09:32:24.978 [APP][ERROR] [TunnelValidator] probe_fail target=cloudflare.com:443 (1.1.1.1) attempt=1/3 duration_ms=10865 localProxy=127.0.0.1:1825 err=javax.net.ssl.SSLHandshakeException: Connection closed by peer cause=none
09:32:25.024 [XRAY][ERROR] [Xray] 2026/12/28 08:32:24.973012 [Info] [815008363] transport/internet/splithttp: failed to GET https://proxy.csctvawtfagent.com/vless-sv/ > Get "https://proxy.csctvawtfagent.com/vless-sv/ad49f050-9886-4372-b004-495885358661": tls: server did not echo the legacy session ID
09:32:25.030 [XRAY][ERROR] [Xray] 2026/12/28 08:32:24.973148 [Info] [2290695883] transport/internet/splithttp: failed to GET https://proxy.csctvawtfagent.com/vless-sv/ > Get "https://proxy.csctvawtfagent.com/vless-sv/1e8f43a4-b5ae-43da-b1e3-7e9dc1e9afa4": tls: server did not echo the legacy session ID
09:32:25.034 [XRAY][ERROR] [Xray] 2026/12/28 08:32:24.973212 [Info] [2259524203] transport/internet/splithttp: failed to GET https://proxy.csctvawtfagent.com/vless-sv/ > Get "https://proxy.csctvawtfagent.com/vless-sv/fb150c80-766b-4584-bf9c-d6fe00687d16": tls: server did not echo the legacy session ID
09:32:40.071 [XRAY][ERROR] [Xray] 2026/12/28 08:32:40.065860 [Info] [478755466] transport/internet/splithttp: failed to GET https://proxy.csctvawtfagent.com/vless-sv/ > Get "https://proxy.csctvawtfagent.com/vless-sv/8158121a-c450-4cd4-8707-0986408df132": context canceled
09:32:47.420 [XRAY][ERROR] [Xray] 2026/12/28 08:32:47.418240 [Info] [3988730170] transport/internet/splithttp: failed to GET https://proxy.csctvawtfagent.com/vless-sv/ > Get "https://proxy.csctvawtfagent.com/vless-sv/954a4003-9fdf-461d-bcbc-16ba8a2c6b6f": context canceled
09:32:49.024 [XRAY][ERROR] [Xray] 2026/12/28 08:32:49.020439 [Info] [3083093918] transport/internet/splithttp: failed to GET https://proxy.csctvawtfagent.com/vless-sv/ > Get "https://proxy.csctvawtfagent.com/vless-sv/56e16238-7bac-4ae6-86ab-93817db47e76": context canceled
09:33:02.993 [XRAY][ERROR] [Xray] 2026/12/28 08:33:02.990796 [Info] [1995912902] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > write tcp 127.0.0.1:1825->127.0.0.1:35710: write: broken pipe
09:33:31.908 [XRAY][ERROR] [Xray] 2026/12/28 08:33:31.902811 [Info] [3083093918] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/56e16238-7bac-4ae6-86ab-93817db47e76/2": http2: client connection lost
09:33:31.911 [XRAY][ERROR] [Xray] 2026/12/28 08:33:31.902941 [Info] [3083093918] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/56e16238-7bac-4ae6-86ab-93817db47e76/8": http2: client connection lost
09:33:31.914 [XRAY][ERROR] [Xray] 2026/12/28 08:33:31.903303 [Info] [3083093918] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/56e16238-7bac-4ae6-86ab-93817db47e76/3": http2: client connection lost
09:33:31.917 [XRAY][ERROR] [Xray] 2026/12/28 08:33:31.906004 [Info] [478755466] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/8158121a-c450-4cd4-8707-0986408df132/2": http2: client connection lost
09:33:31.920 [XRAY][ERROR] [Xray] 2026/12/28 08:33:31.906639 [Info] [478755466] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/8158121a-c450-4cd4-8707-0986408df132/3": http2: client connection lost
09:33:31.922 [XRAY][ERROR] [Xray] 2026/12/28 08:33:31.906763 [Info] [3083093918] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/56e16238-7bac-4ae6-86ab-93817db47e76/1": http2: client connection lost
09:33:31.925 [XRAY][ERROR] [Xray] 2026/12/28 08:33:31.906906 [Info] [478755466] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/8158121a-c450-4cd4-8707-0986408df132/0": http2: client connection lost
09:33:31.928 [XRAY][ERROR] [Xray] 2026/12/28 08:33:31.907018 [Info] [3083093918] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/56e16238-7bac-4ae6-86ab-93817db47e76/7": http2: client connection lost
09:33:31.930 [XRAY][ERROR] [Xray] 2026/12/28 08:33:31.907085 [Info] [478755466] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/8158121a-c450-4cd4-8707-0986408df132/4": http2: client connection lost
09:33:31.933 [XRAY][ERROR] [Xray] 2026/12/28 08:33:31.907274 [Info] [3988730170] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/954a4003-9fdf-461d-bcbc-16ba8a2c6b6f/0": http2: client connection lost
09:33:31.936 [XRAY][ERROR] [Xray] 2026/12/28 08:33:31.907531 [Info] [1470378645] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > http2: client connection lost
09:33:31.939 [XRAY][ERROR] [Xray] 2026/12/28 08:33:31.907630 [Info] [3083093918] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/56e16238-7bac-4ae6-86ab-93817db47e76/6": http2: client connection lost
09:33:31.942 [XRAY][ERROR] [Xray] 2026/12/28 08:33:31.907755 [Info] [3083093918] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/56e16238-7bac-4ae6-86ab-93817db47e76/4": http2: client connection lost
09:33:31.945 [XRAY][ERROR] [Xray] 2026/12/28 08:33:31.908012 [Info] [3083093918] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/56e16238-7bac-4ae6-86ab-93817db47e76/5": http2: client connection lost
09:33:31.948 [XRAY][ERROR] [Xray] 2026/12/28 08:33:31.908192 [Info] [478755466] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/8158121a-c450-4cd4-8707-0986408df132/1": http2: client connection lost
09:33:31.951 [XRAY][ERROR] [Xray] 2026/12/28 08:33:31.908272 [Info] [177395779] app/proxyman/outbound: app/proxyman/outbound: failed to process outbound traffic > proxy/vless/outbound: connection ends > proxy/vless/outbound: failed to transfer response payload > http2: client connection lost
09:33:31.954 [XRAY][ERROR] [Xray] 2026/12/28 08:33:31.908513 [Info] [3083093918] transport/internet/splithttp: failed to send upload > Post "https://proxy.csctvawtfagent.com/vless-sv/56e16238-7bac-4ae6-86ab-93817db47e76/0": http2: client connection lost
```
