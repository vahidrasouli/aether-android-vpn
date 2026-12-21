use std::env;
use std::fs;
use std::net::{Ipv4Addr, Ipv6Addr};
use std::process::exit;
use std::sync::Arc;
use std::time::Duration;

use base64::Engine;
use base64::engine::general_purpose::{STANDARD, STANDARD_NO_PAD, URL_SAFE, URL_SAFE_NO_PAD};
use ed25519_dalek::VerifyingKey;
use serde::Deserialize;
use soar::client::{Client, ClientConfig, Discovery, TcpMode};
use tokio::io::{AsyncReadExt, AsyncWriteExt};
use tokio::net::{TcpListener, TcpStream};
use tokio::signal::unix::{SignalKind, signal};
use tokio::time::{interval, timeout};

#[derive(Debug, Default, Deserialize)]
#[serde(default)]
struct ConfigFile {
    domain: String,
    public_key: String,
    resolvers: Vec<String>,
    transport: String,
    discovery: bool,
    country: String,
    #[serde(rename = "discoveryWant")]
    discovery_want: usize,
    #[serde(rename = "discoveryConcurrency")]
    discovery_concurrency: usize,
    #[serde(rename = "discoveryPaceMs")]
    discovery_pace_ms: u64,
    #[serde(rename = "safeQName")]
    safe_qname: usize,
    #[serde(rename = "maxQName")]
    max_qname: usize,
    #[serde(rename = "maxAnswer")]
    max_answer: usize,
    #[serde(rename = "holdMs")]
    hold_ms: u64,
    #[serde(rename = "maxInflight")]
    max_inflight: usize,
    #[serde(rename = "maxPathWindow")]
    max_path_window: usize,
    #[serde(rename = "maxStreams")]
    max_streams: usize,
    #[serde(rename = "streamWindowKiB")]
    stream_window_kib: u64,
    #[serde(rename = "sendBufferKiB")]
    send_buffer_kib: usize,
    #[serde(rename = "sessionIdleSeconds")]
    session_idle_seconds: u64,
    #[serde(rename = "dialTimeoutSeconds")]
    dial_timeout_seconds: u64,
}

#[tokio::main(flavor = "multi_thread", worker_threads = 2)]
async fn main() {
    let mut config_path = String::new();
    let mut listen_addr = String::from("127.0.0.1:1829");

    let mut args = env::args().skip(1);
    while let Some(arg) = args.next() {
        let stripped = arg.trim_start_matches('-');
        if stripped.len() == arg.len() {
            eprintln!("soar-rs-wrapper: unexpected argument '{arg}'");
            exit(2);
        }
        let (key, inline) = match stripped.split_once('=') {
            Some((k, v)) => (k, Some(v.to_owned())),
            None => (stripped, None),
        };
        let mut next_val = || {
            inline
                .clone()
                .or_else(|| args.next())
                .unwrap_or_else(|| {
                    eprintln!("soar-rs-wrapper: --{key} requires a value");
                    exit(2);
                })
        };
        match key {
            "config" => config_path = next_val(),
            "listen" => listen_addr = next_val(),
            "h" | "help" => {
                println!("usage: libsoar.so --config <path> [--listen 127.0.0.1:1829]");
                return;
            }
            _ => {
                eprintln!("soar-rs-wrapper: unknown flag '--{key}'");
                exit(2);
            }
        }
    }

    if config_path.trim().is_empty() {
        eprintln!("soar-rs-wrapper: --config is required");
        exit(2);
    }

    let raw = match fs::read_to_string(&config_path) {
        Ok(s) => s,
        Err(err) => {
            eprintln!("soar-rs-wrapper: read config: {err}");
            exit(1);
        }
    };

    let cfg_file: ConfigFile = match serde_json::from_str(&raw) {
        Ok(c) => c,
        Err(err) => {
            eprintln!("soar-rs-wrapper: parse config: {err}");
            exit(1);
        }
    };

    let pub_key = match decode_public_key(&cfg_file.public_key) {
        Ok(k) => k,
        Err(msg) => {
            eprintln!("soar-rs-wrapper: invalid public_key: {msg}");
            exit(1);
        }
    };

    let resolvers: Vec<String> = cfg_file
        .resolvers
        .iter()
        .map(|s| s.trim())
        .filter(|s| !s.is_empty())
        .map(normalize_resolver)
        .collect();
    let resolver_refs: Vec<&str> = resolvers.iter().map(String::as_str).collect();
    let resolver_count = resolvers.len();

    let zone = cfg_file.domain.trim();
    if zone.is_empty() {
        eprintln!("soar-rs-wrapper: domain is required");
        exit(1);
    }

    let mut cfg = ClientConfig::new(zone, pub_key, &resolver_refs);
    cfg.tcp = map_transport_to_tcp(&cfg_file.transport);
    cfg.discovery = Discovery {
        enabled: cfg_file.discovery,
        country: cfg_file.country.trim().to_owned(),
        want: if cfg_file.discovery_want > 0 {
            cfg_file.discovery_want
        } else {
            cfg.discovery.want
        },
        concurrency: if cfg_file.discovery_concurrency > 0 {
            cfg_file.discovery_concurrency
        } else {
            cfg.discovery.concurrency
        },
        pace: if cfg_file.discovery_pace_ms > 0 {
            Duration::from_millis(cfg_file.discovery_pace_ms)
        } else {
            cfg.discovery.pace
        },
        ..Discovery::default()
    };

    if cfg_file.safe_qname > 0 {
        cfg.safe_qname = cfg_file.safe_qname;
    }
    if cfg_file.max_qname > 0 {
        cfg.max_qname = cfg_file.max_qname;
    }
    if cfg_file.max_answer > 0 {
        cfg.max_answer = cfg_file.max_answer;
    }
    if cfg_file.hold_ms > 0 {
        cfg.hold = Duration::from_millis(cfg_file.hold_ms);
    }
    if cfg_file.max_inflight > 0 {
        cfg.max_inflight = cfg_file.max_inflight;
    }
    if cfg_file.max_path_window > 0 {
        cfg.max_path_window = cfg_file.max_path_window;
    }
    if cfg_file.max_streams > 0 {
        cfg.max_streams = cfg_file.max_streams;
    }
    if cfg_file.stream_window_kib > 0 {
        cfg.stream_window = cfg_file.stream_window_kib << 10;
    }
    if cfg_file.send_buffer_kib > 0 {
        cfg.send_buffer = cfg_file.send_buffer_kib << 10;
    }
    if cfg_file.session_idle_seconds > 0 {
        cfg.session_idle = Duration::from_secs(cfg_file.session_idle_seconds);
    }

    let dial_timeout = Duration::from_secs(if cfg_file.dial_timeout_seconds > 0 {
        cfg_file.dial_timeout_seconds
    } else {
        15
    });

    let client = match Client::new(cfg).await {
        Ok(c) => Arc::new(c),
        Err(err) => {
            eprintln!("soar-rs-wrapper: Client::new failed: {err}");
            exit(1);
        }
    };

    let listener = match TcpListener::bind(&listen_addr).await {
        Ok(l) => l,
        Err(err) => {
            eprintln!("soar-rs-wrapper: bind {listen_addr} failed: {err}");
            exit(1);
        }
    };

    let bound_addr = listener
        .local_addr()
        .map(|a| a.to_string())
        .unwrap_or(listen_addr);
    println!(
        "SOCKS5 listening on {bound_addr} (engine=soar-rs, transport={}, discovery={}, country={}, resolvers={resolver_count})",
        cfg_file.transport, cfg_file.discovery, cfg_file.country
    );

    let stats_client = Arc::clone(&client);
    let stats_task = tokio::spawn(async move {
        let mut tick = interval(Duration::from_secs(5));
        let mut last_line = String::new();
        loop {
            tick.tick().await;
            let stats = stats_client.path_stats();
            let mut verified = 0usize;
            let mut active = 0usize;
            let mut discovered = 0usize;
            for st in &stats {
                if st.verified {
                    verified += 1;
                }
                if st.verified && !st.suspended {
                    active += 1;
                }
                if st.candidate {
                    discovered += 1;
                }
            }
            let line = format!(
                "Resolvers: active={active} verified={verified} discovered={discovered} total={} established={}",
                stats.len(),
                stats_client.established()
            );
            if line != last_line {
                println!("{line}");
                last_line = line;
            }
        }
    });

    let mut sigterm = signal(SignalKind::terminate()).ok();

    loop {
        tokio::select! {
            accepted = listener.accept() => {
                match accepted {
                    Ok((stream, _)) => {
                        let _ = stream.set_nodelay(true);
                        let c = Arc::clone(&client);
                        tokio::spawn(async move {
                            let _ = handle_socks5(stream, c, dial_timeout).await;
                        });
                    }
                    Err(_) => continue,
                }
            }
            _ = tokio::signal::ctrl_c() => break,
            _ = async {
                if let Some(ref mut s) = sigterm {
                    s.recv().await;
                } else {
                    std::future::pending::<()>().await;
                }
            } => break,
        }
    }

    stats_task.abort();
    if let Ok(owned) = Arc::try_unwrap(client) {
        owned.close().await;
    }
}

fn decode_public_key(raw: &str) -> Result<VerifyingKey, &'static str> {
    let s = raw.trim();
    if s.is_empty() {
        return Err("empty public key");
    }
    if s.len() == 64 && s.bytes().all(|b| b.is_ascii_hexdigit()) {
        let mut out = [0u8; 32];
        let bytes = s.as_bytes();
        for i in 0..32 {
            let hi = hex_nibble(bytes[i * 2]).ok_or("invalid hex")?;
            let lo = hex_nibble(bytes[i * 2 + 1]).ok_or("invalid hex")?;
            out[i] = (hi << 4) | lo;
        }
        return VerifyingKey::from_bytes(&out).map_err(|_| "invalid Ed25519 key bytes");
    }
    for engine in [&STANDARD, &STANDARD_NO_PAD, &URL_SAFE, &URL_SAFE_NO_PAD] {
        if let Ok(decoded) = engine.decode(s)
            && decoded.len() == 32
        {
            let arr: [u8; 32] = decoded.try_into().map_err(|_| "invalid key length")?;
            return VerifyingKey::from_bytes(&arr).map_err(|_| "invalid Ed25519 key bytes");
        }
    }
    Err("expected 32-byte Ed25519 key (base64 or hex)")
}

fn hex_nibble(b: u8) -> Option<u8> {
    match b {
        b'0'..=b'9' => Some(b - b'0'),
        b'a'..=b'f' => Some(b - b'a' + 10),
        b'A'..=b'F' => Some(b - b'A' + 10),
        _ => None,
    }
}

fn normalize_resolver(item: &str) -> String {
    if item.parse::<std::net::SocketAddr>().is_ok() {
        return item.to_owned();
    }
    if item.contains(':') && !item.starts_with('[') {
        format!("[{item}]:53")
    } else {
        format!("{item}:53")
    }
}

fn map_transport_to_tcp(transport: &str) -> TcpMode {
    match transport.trim().to_ascii_lowercase().as_str() {
        "udp" | "off" => TcpMode::Off,
        "tcp" | "only" => TcpMode::Only,
        "on" => TcpMode::On,
        _ => TcpMode::Auto,
    }
}

async fn handle_socks5(
    mut stream: TcpStream,
    client: Arc<Client>,
    dial_timeout: Duration,
) -> std::io::Result<()> {
    // 1. Greeting: VER(1) | NMETHODS(1) | METHODS(1..255)
    let mut hdr = [0u8; 2];
    timeout(Duration::from_secs(30), stream.read_exact(&mut hdr)).await??;
    if hdr[0] != 0x05 {
        return Ok(());
    }
    let mut methods = vec![0u8; hdr[1] as usize];
    timeout(Duration::from_secs(30), stream.read_exact(&mut methods)).await??;
    stream.write_all(&[0x05, 0x00]).await?;

    // 2. Request: VER(1) | CMD(1) | RSV(1) | ATYP(1) | DST.ADDR | DST.PORT(2)
    let mut req = [0u8; 4];
    timeout(Duration::from_secs(30), stream.read_exact(&mut req)).await??;
    if req[0] != 0x05 {
        return Ok(());
    }
    if req[1] != 0x01 {
        let _ = stream
            .write_all(&[0x05, 0x07, 0x00, 0x01, 0, 0, 0, 0, 0, 0])
            .await;
        return Ok(());
    }

    let host = match req[3] {
        0x01 => {
            let mut ip = [0u8; 4];
            timeout(Duration::from_secs(30), stream.read_exact(&mut ip)).await??;
            Ipv4Addr::from(ip).to_string()
        }
        0x03 => {
            let mut len_buf = [0u8; 1];
            timeout(Duration::from_secs(30), stream.read_exact(&mut len_buf)).await??;
            let mut dom = vec![0u8; len_buf[0] as usize];
            timeout(Duration::from_secs(30), stream.read_exact(&mut dom)).await??;
            String::from_utf8_lossy(&dom).into_owned()
        }
        0x04 => {
            let mut ip = [0u8; 16];
            timeout(Duration::from_secs(30), stream.read_exact(&mut ip)).await??;
            format!("[{}]", Ipv6Addr::from(ip))
        }
        _ => {
            let _ = stream
                .write_all(&[0x05, 0x08, 0x00, 0x01, 0, 0, 0, 0, 0, 0])
                .await;
            return Ok(());
        }
    };

    let mut port_buf = [0u8; 2];
    timeout(Duration::from_secs(30), stream.read_exact(&mut port_buf)).await??;
    let port = u16::from_be_bytes(port_buf);
    let target = format!("{host}:{port}");

    let mut tunnel = match timeout(dial_timeout, client.connect(&target)).await {
        Ok(Ok(conn)) => conn,
        _ => {
            let _ = stream
                .write_all(&[0x05, 0x05, 0x00, 0x01, 0, 0, 0, 0, 0, 0])
                .await;
            return Ok(());
        }
    };

    stream
        .write_all(&[0x05, 0x00, 0x00, 0x01, 0, 0, 0, 0, 0, 0])
        .await?;

    let _ = tokio::io::copy_bidirectional(&mut stream, &mut tunnel).await;
    Ok(())
}
