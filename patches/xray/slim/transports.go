package core

import (
	"github.com/xtls/xray-core/transport/internet"
	"github.com/xtls/xray-core/transport/internet/grpc"
	"github.com/xtls/xray-core/transport/internet/httpupgrade"
	"github.com/xtls/xray-core/transport/internet/hysteria"
	"github.com/xtls/xray-core/transport/internet/raw"
	"github.com/xtls/xray-core/transport/internet/splithttp"
	"github.com/xtls/xray-core/transport/internet/websocket"
)

// Transports provides the built-in transport table shared with internet.Transports.
// Slimmed for Aether Android VPN: drops kcp, masque, and xdrive transports.
var Transports = map[string]internet.Transport{
	"raw":         {NewConfig: func() interface{} { return new(raw.Config) }, NewDialer: internet.DialerFromFunc(raw.Dial), Listen: raw.ListenTCP},
	"websocket":   {NewConfig: func() interface{} { return new(websocket.Config) }, NewDialer: internet.DialerFromFunc(websocket.Dial), Listen: websocket.ListenWS},
	"httpupgrade": {NewConfig: func() interface{} { return new(httpupgrade.Config) }, NewDialer: internet.DialerFromFunc(httpupgrade.Dial), Listen: httpupgrade.ListenHTTPUpgrade},
	"xhttp":       {NewConfig: func() interface{} { return new(splithttp.Config) }, NewDialer: splithttp.NewDialer, Listen: splithttp.ListenXH},
	"grpc":        {NewConfig: func() interface{} { return new(grpc.Config) }, NewDialer: grpc.NewDialer, Listen: grpc.Listen},
	"hysteria":    {NewConfig: hysteria.NewConfig, NewDialer: hysteria.NewDialer, Listen: hysteria.Listen},
}

func init() {
	internet.Transports = Transports
}
