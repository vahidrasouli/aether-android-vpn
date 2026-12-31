package main

import (
	"bytes"
	"context"
	"encoding/json"
	"errors"
	"strings"
	"testing"

	"github.com/xtls/xray-core/app/proxyman/command"
	"github.com/xtls/xray-core/core"
	"google.golang.org/grpc"
	"google.golang.org/grpc/codes"
	"google.golang.org/grpc/status"
)

type fakeAPILoopHandler struct {
	added   []string
	removed []string
	failAdd map[string]error
	failRmo map[string]error
}

func (f *fakeAPILoopHandler) AddOutbound(_ context.Context, in *command.AddOutboundRequest, _ ...grpc.CallOption) (*command.AddOutboundResponse, error) {
	tag := ""
	if in != nil && in.Outbound != nil {
		tag = in.Outbound.Tag
	}
	if err := f.failAdd[tag]; err != nil {
		return nil, err
	}
	f.added = append(f.added, tag)
	return &command.AddOutboundResponse{}, nil
}

func (f *fakeAPILoopHandler) RemoveOutbound(_ context.Context, in *command.RemoveOutboundRequest, _ ...grpc.CallOption) (*command.RemoveOutboundResponse, error) {
	if err := f.failRmo[in.Tag]; err != nil {
		return nil, err
	}
	f.removed = append(f.removed, in.Tag)
	return &command.RemoveOutboundResponse{}, nil
}

func TestAPILoopRoundTripIsolationAndQuit(t *testing.T) {
	fake := &fakeAPILoopHandler{
		failAdd: map[string]error{"bad": errors.New("boom")},
		failRmo: map[string]error{
			"missing":      errors.New("not found"),
			apiLoopPingTag: errors.New("handler not found: " + apiLoopPingTag),
		},
	}
	input := strings.Join([]string{
		`{"id":1,"op":"ping"}`,
		`{"id":2,"op":"ado","timeoutSec":4,"outbounds":[{"tag":"w0"},{"tag":"bad"},{"tag":"w1"}]}`,
		`{"id":3,"op":"rmo","timeoutSec":4,"tags":["w0","missing","w1"]}`,
		`{"id":4,"op":"quit"}`,
		`{"id":5,"op":"ping"}`, // must NOT execute after quit
	}, "\n") + "\n"

	var out bytes.Buffer
	err := runAPILoopStream(strings.NewReader(input), &out, fake, func(raw json.RawMessage) (*command.AddOutboundRequest, error) {
		var m struct {
			Tag string `json:"tag"`
		}
		if err := json.Unmarshal(raw, &m); err != nil {
			return nil, err
		}
		return &command.AddOutboundRequest{Outbound: &core.OutboundHandlerConfig{Tag: m.Tag}}, nil
	})
	if err != nil {
		t.Fatalf("unexpected error: %v", err)
	}

	lines := strings.Split(strings.TrimSpace(out.String()), "\n")
	if len(lines) != 4 {
		t.Fatalf("expected 4 responses (stopping on quit), got %d: %v", len(lines), lines)
	}

	var r1, r2, r3, r4 apiLoopResponse
	_ = json.Unmarshal([]byte(lines[0]), &r1)
	_ = json.Unmarshal([]byte(lines[1]), &r2)
	_ = json.Unmarshal([]byte(lines[2]), &r3)
	_ = json.Unmarshal([]byte(lines[3]), &r4)

	if !r1.OK || r1.ID != 1 {
		t.Fatalf("unexpected ping response: %+v", r1)
	}
	if r2.OK || r2.Count != 2 || len(r2.Errors) != 1 || r2.ID != 2 {
		t.Fatalf("expected partial ado failure isolating bad outbound, got %+v", r2)
	}
	if len(r2.Results) != 3 || !r2.Results[0].OK || r2.Results[1].OK || !r2.Results[2].OK {
		t.Fatalf("expected per-index ado results [true, false, true], got %+v", r2.Results)
	}
	if r3.OK || r3.Count != 2 || len(r3.Errors) != 1 || r3.ID != 3 {
		t.Fatalf("expected partial rmo failure isolating missing tag, got %+v", r3)
	}
	if len(r3.Results) != 3 || !r3.Results[0].OK || r3.Results[1].OK || !r3.Results[2].OK {
		t.Fatalf("expected per-index rmo results [true, false, true], got %+v", r3.Results)
	}
	if !r4.OK || r4.ID != 4 {
		t.Fatalf("unexpected quit response: %+v", r4)
	}
}

func TestAPILoopEOFShutdown(t *testing.T) {
	fake := &fakeAPILoopHandler{}
	var out bytes.Buffer
	if err := runAPILoopStream(strings.NewReader(`{"id":1,"op":"ping"}`+"\n"), &out, fake, func(raw json.RawMessage) (*command.AddOutboundRequest, error) {
		return nil, errors.New("unused")
	}); err != nil {
		t.Fatalf("expected clean EOF shutdown, got: %v", err)
	}
	if !strings.Contains(out.String(), `"ok":true`) {
		t.Fatalf("expected ok response before EOF, got: %s", out.String())
	}
}

func TestAPILoopPingFailsWhenHandlerUnreachable(t *testing.T) {
	fake := &fakeAPILoopHandler{
		failRmo: map[string]error{
			apiLoopPingTag: status.Error(codes.Unavailable, "connection refused"),
		},
	}
	var out bytes.Buffer
	err := runAPILoopStream(strings.NewReader(`{"id":1,"op":"ping","timeoutSec":2}`+"\n"), &out, fake, func(raw json.RawMessage) (*command.AddOutboundRequest, error) {
		return nil, errors.New("unused")
	})
	if err != nil {
		t.Fatalf("unexpected stream error: %v", err)
	}
	var resp apiLoopResponse
	if err := json.Unmarshal(bytes.TrimSpace(out.Bytes()), &resp); err != nil {
		t.Fatalf("invalid json response %q: %v", out.String(), err)
	}
	if resp.OK {
		t.Fatalf("expected ping to fail when HandlerService is unavailable, got %+v", resp)
	}
	if !strings.Contains(resp.Error, "HandlerService unreachable") {
		t.Fatalf("expected unreachable reason in ping error, got %q", resp.Error)
	}
}
