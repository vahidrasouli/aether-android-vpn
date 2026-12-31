package core

import (
	"context"

	"github.com/xtls/xray-core/app/commander"
	proxymancommand "github.com/xtls/xray-core/app/proxyman/command"
	"github.com/xtls/xray-core/common/errors"
	"github.com/xtls/xray-core/common/serial"
	"github.com/xtls/xray-core/proxy"
	"github.com/xtls/xray-core/proxy/dokodemo"
	"github.com/xtls/xray-core/proxy/freedom"
	"github.com/xtls/xray-core/proxy/hysteria"
	"github.com/xtls/xray-core/proxy/shadowsocks"
	"github.com/xtls/xray-core/proxy/shadowsocks_2022"
	"github.com/xtls/xray-core/proxy/socks"
	"github.com/xtls/xray-core/proxy/trojan"
	vlessoutbound "github.com/xtls/xray-core/proxy/vless/outbound"
	vmessoutbound "github.com/xtls/xray-core/proxy/vmess/outbound"
	"google.golang.org/protobuf/proto"
)

// Creator pairs a configuration type with its constructor.
type Creator[F any] struct {
	NewConfig func() proto.Message
	Build     F
}

type (
	ProxyInboundCreator   = Creator[func(context.Context, proto.Message) (proxy.Inbound, error)]
	ProxyOutboundCreator  = Creator[func(context.Context, proto.Message) (proxy.Outbound, error)]
	CommandServiceCreator = Creator[func(context.Context, proto.Message) (commander.Service, error)]
)

// ProxyInbounds maps protobuf message names to inbound creators.
// Slimmed for Aether Android VPN: only socks (VPN/worker) and dokodemo-door (tester API).
var ProxyInbounds = map[string]ProxyInboundCreator{
	serial.GetMessageType((*dokodemo.Config)(nil)):    inboundCreator(dokodemo.New),
	serial.GetMessageType((*socks.ServerConfig)(nil)): inboundCreator(socks.NewServer),
}

// ProxyOutbounds maps protobuf message names to outbound creators.
// Slimmed for Aether Android VPN: client protocols emitted by XrayConfigBuilder only.
var ProxyOutbounds = map[string]ProxyOutboundCreator{
	serial.GetMessageType((*freedom.Config)(nil)):                outboundCreator(freedom.New),
	serial.GetMessageType((*hysteria.ClientConfig)(nil)):         outboundCreator(hysteria.NewClient),
	serial.GetMessageType((*shadowsocks.ClientConfig)(nil)):      outboundCreator(shadowsocks.NewClient),
	serial.GetMessageType((*shadowsocks_2022.ClientConfig)(nil)): outboundCreator(shadowsocks_2022.NewClient),
	serial.GetMessageType((*socks.ClientConfig)(nil)):            outboundCreator(socks.NewClient),
	serial.GetMessageType((*trojan.ClientConfig)(nil)):           outboundCreator(trojan.NewClient),
	serial.GetMessageType((*vlessoutbound.Config)(nil)):          outboundCreator(vlessoutbound.New),
	serial.GetMessageType((*vmessoutbound.Config)(nil)):          outboundCreator(vmessoutbound.New),
}

// CommandServices maps protobuf message names to gRPC service creators.
// Slimmed for Aether Android VPN: HandlerService only (used by api-loop and tester ado/rmo).
var CommandServices = map[string]CommandServiceCreator{
	serial.GetMessageType((*proxymancommand.Config)(nil)): commandCreator(proxymancommand.NewService),
}

func inboundCreator[T proxy.Inbound, C any, P interface {
	*C
	proto.Message
}](build func(context.Context, P) (T, error)) ProxyInboundCreator {
	return ProxyInboundCreator{
		NewConfig: func() proto.Message { return P(new(C)) },
		Build: func(ctx context.Context, config proto.Message) (proxy.Inbound, error) {
			return build(ctx, config.(P))
		},
	}
}

func outboundCreator[T proxy.Outbound, C any, P interface {
	*C
	proto.Message
}](build func(context.Context, P) (T, error)) ProxyOutboundCreator {
	return ProxyOutboundCreator{
		NewConfig: func() proto.Message { return P(new(C)) },
		Build: func(ctx context.Context, config proto.Message) (proxy.Outbound, error) {
			return build(ctx, config.(P))
		},
	}
}

func commandCreator[T commander.Service, C any, P interface {
	*C
	proto.Message
}](build func(context.Context, P) (T, error)) CommandServiceCreator {
	return CommandServiceCreator{
		NewConfig: func() proto.Message { return P(new(C)) },
		Build: func(ctx context.Context, config proto.Message) (commander.Service, error) {
			return build(ctx, config.(P))
		},
	}
}

func decodeConfig[F any](message *serial.TypedMessage, creators map[string]Creator[F], kind string) (F, proto.Message, error) {
	var zero F
	if message == nil {
		return zero, nil, errors.New("missing ", kind, " configuration")
	}
	creator, ok := creators[message.Type]
	if !ok {
		return zero, nil, errors.New("unsupported ", kind, " configuration: ", message.Type)
	}
	config := creator.NewConfig()
	if err := proto.Unmarshal(message.Value, config); err != nil {
		return zero, nil, errors.New("failed to decode ", kind, " configuration: ", message.Type).Base(err)
	}
	return creator.Build, config, nil
}

// NewInboundProxy builds the proxy and returns its decoded configuration.
func NewInboundProxy(ctx context.Context, message *serial.TypedMessage) (proxy.Inbound, proto.Message, error) {
	build, config, err := decodeConfig(message, ProxyInbounds, "inbound proxy")
	if err != nil {
		return nil, nil, err
	}
	p, err := build(ctx, config)
	return p, config, err
}

// NewOutboundProxy builds the proxy and returns its decoded configuration.
func NewOutboundProxy(ctx context.Context, message *serial.TypedMessage) (proxy.Outbound, proto.Message, error) {
	build, config, err := decodeConfig(message, ProxyOutbounds, "outbound proxy")
	if err != nil {
		return nil, nil, err
	}
	p, err := build(ctx, config)
	return p, config, err
}
