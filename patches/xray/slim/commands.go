package all

import (
	"github.com/xtls/xray-core/main/commands/all/api"
	"github.com/xtls/xray-core/main/commands/base"
)

// Commands contains the additional top-level Xray commands.
// Slimmed for Aether Android VPN: keeps api (CLI fallback for ado/rmo); drops cert/uuid/x25519/wg/convert/base64/mldsa65/mlkem768/vlessenc.
var Commands = []*base.Command{
	api.CmdAPI,
}
