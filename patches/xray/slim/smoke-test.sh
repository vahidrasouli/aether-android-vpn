#!/usr/bin/env bash
set -euo pipefail

# Config-acceptance smoke test for slimmed Xray-core binary.
# Expects a host-native xray binary as $1.
XRAY_BIN="${1:?usage: smoke-test.sh <path-to-host-xray-binary>}"
WORK_DIR="$(mktemp -d)"
XRAY_PID=""
cleanup() {
  if [ -n "${XRAY_PID}" ]; then
    kill "${XRAY_PID}" 2>/dev/null || true
    wait "${XRAY_PID}" 2>/dev/null || true
  fi
  rm -rf "${WORK_DIR}"
}
trap cleanup EXIT

run_check() {
  local name="$1"
  local cfg="$2"
  local file="${WORK_DIR}/${name}.json"
  printf '%s\n' "$cfg" > "$file"
  if ! "${XRAY_BIN}" run -test -c "$file" >"${WORK_DIR}/${name}.log" 2>&1; then
    echo "[!] SMOKE FAIL: ${name}" >&2
    cat "${WORK_DIR}/${name}.log" >&2
    exit 1
  fi
  echo "  [OK] ${name}"
}

echo "[*] Running slim Xray-core config-acceptance smoke tests..."

# 1. VLESS TCP + TLS
run_check "vless_tcp_tls" '{
  "log": {"loglevel": "warning"},
  "inbounds": [{"tag": "socks-in", "listen": "127.0.0.1", "port": 18191, "protocol": "socks", "settings": {"udp": true}}],
  "outbounds": [
    {"tag": "proxy", "protocol": "vless", "settings": {"address": "example.com", "port": 443, "id": "11111111-1111-1111-1111-111111111111", "encryption": "none"},
     "streamSettings": {"network": "tcp", "security": "tls", "tlsSettings": {"serverName": "example.com"}}}
  ]
}'

# 2. VLESS TCP + REALITY
run_check "vless_tcp_reality" '{
  "log": {"loglevel": "warning"},
  "inbounds": [{"tag": "socks-in", "listen": "127.0.0.1", "port": 18192, "protocol": "socks", "settings": {"udp": true}}],
  "outbounds": [
    {"tag": "proxy", "protocol": "vless", "settings": {"address": "example.com", "port": 443, "id": "11111111-1111-1111-1111-111111111111", "encryption": "none", "flow": "xtls-rprx-vision"},
     "streamSettings": {"network": "tcp", "security": "reality", "realitySettings": {"serverName": "www.example.com", "fingerprint": "chrome", "publicKey": "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA", "shortId": "01234567"}}}
  ]
}'

# 3. VLESS WS + TLS
run_check "vless_ws_tls" '{
  "log": {"loglevel": "warning"},
  "inbounds": [{"tag": "socks-in", "listen": "127.0.0.1", "port": 18193, "protocol": "socks", "settings": {"udp": true}}],
  "outbounds": [
    {"tag": "proxy", "protocol": "vless", "settings": {"address": "example.com", "port": 443, "id": "11111111-1111-1111-1111-111111111111", "encryption": "none"},
     "streamSettings": {"network": "ws", "security": "tls", "tlsSettings": {"serverName": "example.com"}, "wsSettings": {"path": "/ws", "host": "example.com"}}}
  ]
}'

# 4. VLESS gRPC + TLS
run_check "vless_grpc_tls" '{
  "log": {"loglevel": "warning"},
  "inbounds": [{"tag": "socks-in", "listen": "127.0.0.1", "port": 18194, "protocol": "socks", "settings": {"udp": true}}],
  "outbounds": [
    {"tag": "proxy", "protocol": "vless", "settings": {"address": "example.com", "port": 443, "id": "11111111-1111-1111-1111-111111111111", "encryption": "none"},
     "streamSettings": {"network": "grpc", "security": "tls", "tlsSettings": {"serverName": "example.com"}, "grpcSettings": {"serviceName": "grpc"}}}
  ]
}'

# 5. VLESS XHTTP (packet-up) + TLS + dpiEvasion
run_check "vless_xhttp_tls" '{
  "log": {"loglevel": "warning"},
  "inbounds": [{"tag": "socks-in", "listen": "127.0.0.1", "port": 18195, "protocol": "socks", "settings": {"udp": true}}],
  "outbounds": [
    {"tag": "proxy", "protocol": "vless", "settings": {"address": "example.com", "port": 443, "id": "11111111-1111-1111-1111-111111111111", "encryption": "none"},
     "streamSettings": {"network": "xhttp", "security": "tls", "tlsSettings": {"serverName": "example.com"}, "xhttpSettings": {"mode": "packet-up", "path": "/xhttp", "host": "example.com"}, "sockopt": {"dpiEvasion": "auto.example.com"}}}
  ]
}'

# 6. VLESS HTTPUpgrade + TLS
run_check "vless_httpupgrade_tls" '{
  "log": {"loglevel": "warning"},
  "inbounds": [{"tag": "socks-in", "listen": "127.0.0.1", "port": 18196, "protocol": "socks", "settings": {"udp": true}}],
  "outbounds": [
    {"tag": "proxy", "protocol": "vless", "settings": {"address": "example.com", "port": 443, "id": "11111111-1111-1111-1111-111111111111", "encryption": "none"},
     "streamSettings": {"network": "httpupgrade", "security": "tls", "tlsSettings": {"serverName": "example.com"}, "httpupgradeSettings": {"path": "/hu", "host": "example.com"}}}
  ]
}'

# 7. VMess WS + TLS
run_check "vmess_ws_tls" '{
  "log": {"loglevel": "warning"},
  "inbounds": [{"tag": "socks-in", "listen": "127.0.0.1", "port": 18197, "protocol": "socks", "settings": {"udp": true}}],
  "outbounds": [
    {"tag": "proxy", "protocol": "vmess", "settings": {"address": "example.com", "port": 443, "id": "11111111-1111-1111-1111-111111111111", "security": "auto"},
     "streamSettings": {"network": "ws", "security": "tls", "tlsSettings": {"serverName": "example.com"}, "wsSettings": {"path": "/vm", "host": "example.com"}}}
  ]
}'

# 8. Trojan TCP + TLS
run_check "trojan_tcp_tls" '{
  "log": {"loglevel": "warning"},
  "inbounds": [{"tag": "socks-in", "listen": "127.0.0.1", "port": 18198, "protocol": "socks", "settings": {"udp": true}}],
  "outbounds": [
    {"tag": "proxy", "protocol": "trojan", "settings": {"address": "example.com", "port": 443, "password": "test-password"},
     "streamSettings": {"network": "tcp", "security": "tls", "tlsSettings": {"serverName": "example.com"}}}
  ]
}'

# 9. Shadowsocks (AEAD)
run_check "shadowsocks_aead" '{
  "log": {"loglevel": "warning"},
  "inbounds": [{"tag": "socks-in", "listen": "127.0.0.1", "port": 18199, "protocol": "socks", "settings": {"udp": true}}],
  "outbounds": [
    {"tag": "proxy", "protocol": "shadowsocks", "settings": {"address": "example.com", "port": 8388, "method": "aes-256-gcm", "password": "test-password"}}
  ]
}'

# 10. Hysteria2 (method: hysteria)
run_check "hysteria2" '{
  "log": {"loglevel": "warning"},
  "inbounds": [{"tag": "socks-in", "listen": "127.0.0.1", "port": 18200, "protocol": "socks", "settings": {"udp": true}}],
  "outbounds": [
    {"tag": "proxy", "protocol": "hysteria", "settings": {"version": 2, "address": "example.com", "port": 443},
     "streamSettings": {"method": "hysteria", "security": "tls", "tlsSettings": {"serverName": "example.com"}, "hysteriaSettings": {"version": 2, "auth": "test-auth"}}}
  ]
}'

# 11. Chain SOCKS outbound + freedom direct
run_check "chain_socks" '{
  "log": {"loglevel": "warning"},
  "inbounds": [{"tag": "socks-in", "listen": "127.0.0.1", "port": 18201, "protocol": "socks", "settings": {"udp": true}}],
  "outbounds": [
    {"tag": "proxy", "protocol": "vless", "settings": {"address": "example.com", "port": 443, "id": "11111111-1111-1111-1111-111111111111", "encryption": "none"},
     "streamSettings": {"network": "tcp", "security": "tls", "tlsSettings": {"serverName": "example.com"}, "sockopt": {"dialerProxy": "upstream-chain"}}},
    {"tag": "upstream-chain", "protocol": "socks", "settings": {"address": "127.0.0.1", "port": 1080}},
    {"tag": "direct", "protocol": "freedom"}
  ]
}'

# 12. Modern Phase 8 Xray settings (dns, routing domainStrategy, packetEncoding xudp, fp chrome, xmux, ws mux)
run_check "phase8_vless_xhttp_dns_routing" '{
  "log": {"loglevel": "warning"},
  "dns": {"queryStrategy": "UseIP", "disableCache": false, "serveStale": true},
  "inbounds": [{"tag": "socks-in", "listen": "127.0.0.1", "port": 18203, "protocol": "socks", "settings": {"udp": true}}],
  "outbounds": [
    {"tag": "proxy", "protocol": "vless", "settings": {"address": "example.com", "port": 443, "id": "11111111-1111-1111-1111-111111111111", "encryption": "none", "packetEncoding": "xudp"},
     "streamSettings": {"network": "xhttp", "security": "tls", "tlsSettings": {"serverName": "example.com", "fingerprint": "chrome"}, "xhttpSettings": {"mode": "packet-up", "path": "/xhttp", "host": "example.com", "xmux": {"maxConcurrency": 8, "cMaxReuseTimes": 32, "hMaxRequestTimes": "600-900", "hMaxReusableSecs": "1800-3000", "hKeepAlivePeriod": 30}}}},
    {"tag": "direct", "protocol": "freedom"},
    {"tag": "block", "protocol": "freedom", "settings": {"firewall": [{"action": "block"}]}}
  ],
  "routing": {
    "domainStrategy": "IPIfNonMatch",
    "rules": [
      {"type": "field", "ip": ["10.10.34.36/32"], "outboundTag": "block"},
      {"type": "field", "ip": ["192.168.0.0/16", "10.0.0.0/8", "172.16.0.0/12", "127.0.0.0/8"], "outboundTag": "direct"},
      {"type": "field", "network": "udp", "port": "443", "domain": ["domain:google.com"], "outboundTag": "proxy"},
      {"type": "field", "network": "udp", "port": "443", "outboundTag": "block"}
    ]
  }
}'

run_check "phase8_vmess_ws_xudp_mux" '{
  "log": {"loglevel": "warning"},
  "dns": {"queryStrategy": "UseIP", "disableCache": false, "serveStale": true},
  "inbounds": [{"tag": "socks-in", "listen": "127.0.0.1", "port": 18204, "protocol": "socks", "settings": {"udp": true}}],
  "outbounds": [
    {"tag": "proxy", "protocol": "vmess", "settings": {"address": "example.com", "port": 443, "id": "11111111-1111-1111-1111-111111111111", "security": "auto", "packetEncoding": "xudp"},
     "mux": {"enabled": true, "concurrency": 8},
     "streamSettings": {"network": "ws", "security": "tls", "tlsSettings": {"serverName": "example.com", "fingerprint": "chrome"}, "wsSettings": {"path": "/vm", "host": "example.com"}}}
  ]
}'

# 13. Tester config (dokodemo-door API + HandlerService + api-loop ping/ado/rmo/quit)
API_PORT=18299
TESTER_CFG="${WORK_DIR}/tester.json"
cat > "$TESTER_CFG" <<EOF
{
  "log": {"loglevel": "warning"},
  "api": {"tag": "api", "services": ["HandlerService"]},
  "inbounds": [
    {"tag": "api", "listen": "127.0.0.1", "port": ${API_PORT}, "protocol": "dokodemo-door", "settings": {"address": "127.0.0.1"}},
    {"tag": "w0", "listen": "127.0.0.1", "port": 18202, "protocol": "socks", "settings": {"udp": false}}
  ],
  "outbounds": [
    {"tag": "direct", "protocol": "freedom"}
  ],
  "routing": {
    "rules": [
      {"type": "field", "inboundTag": ["api"], "outboundTag": "api"}
    ]
  }
}
EOF
"${XRAY_BIN}" run -test -c "$TESTER_CFG" >"${WORK_DIR}/tester_check.log" 2>&1
echo "  [OK] tester_config_check"

"${XRAY_BIN}" run -c "$TESTER_CFG" >"${WORK_DIR}/tester_run.log" 2>&1 &
XRAY_PID=$!
sleep 1

API_OUT="$(printf '%s\n' \
  '{"id":1,"op":"ping","timeoutSec":4}' \
  '{"id":2,"op":"ado","timeoutSec":4,"outbounds":[{"tag":"smoke_ob_1","protocol":"vless","settings":{"address":"example.com","port":443,"id":"11111111-1111-1111-1111-111111111111","encryption":"none"},"streamSettings":{"network":"tcp","security":"tls","tlsSettings":{"serverName":"example.com"}}}]}' \
  '{"id":3,"op":"rmo","timeoutSec":4,"tags":["smoke_ob_1"]}' \
  '{"id":4,"op":"quit"}' \
  | "${XRAY_BIN}" api-loop "127.0.0.1:${API_PORT}")"

printf '%s\n' "$API_OUT"
OK_COUNT="$(printf '%s\n' "$API_OUT" | grep -c '"ok":true' || true)"
if [ "$OK_COUNT" -ne 4 ]; then
  echo "[!] SMOKE FAIL: expected 4 ok:true responses from api-loop, got ${OK_COUNT}" >&2
  cat "${WORK_DIR}/tester_run.log" >&2
  exit 1
fi
echo "  [OK] tester_api_loop_ping_ado_rmo_quit"
echo "[+] All slim Xray-core config-acceptance smoke tests passed."
