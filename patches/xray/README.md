# Xray-core `dpiEvasion` Overlay (`package internet`)

Linux-only (`//go:build linux`) Go overlay copied into `transport/internet/` by `scripts/build-xray.sh` for pinned `XTLS/Xray-core v26.12.22`.

**Rule: read only the file for your task.**

## File Map

| File | Scope | Tests |
|---|---|---|
| `dpi_evasion.go` | Constants, globals, expvar, spec/config parsing, log levels/throttle/diag, net context, settle helpers, conn unwrapping | `dpi_evasion_test.go` |
| `dpi_dns.go` | DNS-redirect, sticky/pinned IP, rotation coalescing, storm detector, resolver/cache/singleflight/SWR, IP stats/pick, foreign-target check | `dpi_dns_test.go` |
| `dpi_ttl.go` | Hop measurement, `ttlCache`, persisted profile, pick/reached/worked/failed/EOF/forgive, network-change observation, churn, SSL error class | `dpi_ttl_test.go` |
| `dpi_conn.go` | `prewarmConnPool`, `dialDpiEvasionTCP`, `wrapDpiEvasion`, `stepDesyncConn`, `decoySniConn` Read/Write/spoof/verdict/Close | `dpi_conn_test.go` |
| `dpi_swap.go` | `sendDecoyAndSwap`/`Ctx`, `sharedDecoyBuffer`/memfd pool, sockopt/`TCP_INFO` helpers, drain/settle waits, `readWmemAlloc` | `dpi_swap_test.go` |
| `dpi_tls.go` | Decoy plans (`swap`/`hello`/`get`/`post`/`hex`), fake-SNI head, TLS record split, SNI frag/TCP seg, hello templates, SNI/session-ID parsing | `dpi_tls_test.go` |

## Hook Entry Points (`apply-hook.patch`)

- `resolveDpiEvasionTarget` (`dpi_dns.go`) — optional `dns.` redirect target resolution before dial.
- `wrapDpiEvasion` (`dpi_conn.go`) — wraps dialed TCP connections when `sockopt.dpiEvasion` is active.

## Quick Lookup

- **Spec / parsing / env vars**: `dpi_evasion.go`
- **Log levels / throttling / diag**: `dpi_evasion.go`
- **TTL / drop ladder / network switch / profile**: `dpi_ttl.go`
- **DNS redirect / sticky IP / SWR / storm**: `dpi_dns.go`
- **Prewarm / Read / Write / verdict / Close**: `dpi_conn.go`
- **memfd / sendfile / sockopt / TCP_INFO / drain**: `dpi_swap.go`
- **Decoy builders / SNI frag / TCP seg / TLS parse**: `dpi_tls.go`
