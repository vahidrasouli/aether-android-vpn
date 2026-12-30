package main

import (
	"bufio"
	"context"
	"encoding/json"
	"errors"
	"fmt"
	"io"
	"os"
	"strings"
	"time"

	"github.com/xtls/xray-core/app/proxyman/command"
	"github.com/xtls/xray-core/infra/conf"
	"google.golang.org/grpc"
	"google.golang.org/grpc/codes"
	"google.golang.org/grpc/credentials/insecure"
	"google.golang.org/grpc/status"
)

type apiLoopRequest struct {
	ID         int64             `json:"id"`
	Op         string            `json:"op"`
	TimeoutSec int               `json:"timeoutSec,omitempty"`
	Outbounds  []json.RawMessage `json:"outbounds,omitempty"`
	Tags       []string          `json:"tags,omitempty"`
}

type apiLoopResponse struct {
	ID     int64    `json:"id"`
	OK     bool     `json:"ok"`
	Count  int      `json:"count,omitempty"`
	Error  string   `json:"error,omitempty"`
	Errors []string `json:"errors,omitempty"`
}

type apiLoopHandler interface {
	AddOutbound(ctx context.Context, in *command.AddOutboundRequest, opts ...grpc.CallOption) (*command.AddOutboundResponse, error)
	RemoveOutbound(ctx context.Context, in *command.RemoveOutboundRequest, opts ...grpc.CallOption) (*command.RemoveOutboundResponse, error)
}

func init() {
	if len(os.Args) >= 3 && os.Args[1] == "api-loop" {
		os.Exit(runAPILoopCLI(os.Args[2], os.Stdin, os.Stdout))
	}
}

func runAPILoopCLI(serverAddr string, in io.Reader, out io.Writer) int {
	addr := strings.TrimSpace(serverAddr)
	if addr == "" {
		return 2
	}
	conn, err := grpc.NewClient(addr, grpc.WithTransportCredentials(insecure.NewCredentials()))
	if err != nil {
		resp := apiLoopResponse{ID: 0, OK: false, Error: fmt.Sprintf("dial failed: %v", err)}
		_ = json.NewEncoder(out).Encode(resp)
		return 1
	}
	defer conn.Close()

	client := command.NewHandlerServiceClient(conn)
	if err := runAPILoopStream(in, out, client, func(raw json.RawMessage) (*command.AddOutboundRequest, error) {
		var obConf conf.OutboundDetourConfig
		if err := json.Unmarshal(raw, &obConf); err != nil {
			return nil, fmt.Errorf("invalid outbound json: %w", err)
		}
		ob, err := obConf.Build()
		if err != nil {
			return nil, fmt.Errorf("build outbound failed: %w", err)
		}
		return &command.AddOutboundRequest{Outbound: ob}, nil
	}); err != nil {
		return 1
	}
	return 0
}

func runAPILoopStream(
	in io.Reader,
	out io.Writer,
	client apiLoopHandler,
	buildOutbound func(json.RawMessage) (*command.AddOutboundRequest, error),
) error {
	scanner := bufio.NewScanner(in)
	scanner.Buffer(make([]byte, 64*1024), 4*1024*1024)
	enc := json.NewEncoder(out)

	for scanner.Scan() {
		line := strings.TrimSpace(scanner.Text())
		if line == "" {
			continue
		}
		var req apiLoopRequest
		if err := json.Unmarshal([]byte(line), &req); err != nil {
			_ = enc.Encode(apiLoopResponse{ID: 0, OK: false, Error: "invalid request json: " + err.Error()})
			continue
		}
		resp, shouldQuit := handleAPILoopRequest(req, client, buildOutbound)
		if err := enc.Encode(resp); err != nil {
			return err
		}
		if shouldQuit {
			return nil
		}
	}
	if err := scanner.Err(); err != nil && !errors.Is(err, io.EOF) {
		return err
	}
	return nil
}

func clampAPILoopTimeout(sec int) time.Duration {
	if sec <= 0 {
		sec = 4
	}
	if sec > 30 {
		sec = 30
	}
	return time.Duration(sec) * time.Second
}

const apiLoopPingTag = "__aether_api_ping__"

func isHandlerReachableError(err error) bool {
	if err == nil {
		return true
	}
	if st, ok := status.FromError(err); ok {
		switch st.Code() {
		case codes.NotFound, codes.InvalidArgument:
			return true
		case codes.Unavailable, codes.DeadlineExceeded, codes.Canceled, codes.Unimplemented, codes.Internal:
			return false
		}
	}
	lower := strings.ToLower(err.Error())
	return strings.Contains(lower, "not found") || strings.Contains(lower, "does not exist")
}

func handleAPILoopRequest(
	req apiLoopRequest,
	client apiLoopHandler,
	buildOutbound func(json.RawMessage) (*command.AddOutboundRequest, error),
) (apiLoopResponse, bool) {
	timeout := clampAPILoopTimeout(req.TimeoutSec)
	switch strings.ToLower(strings.TrimSpace(req.Op)) {
	case "ping":
		ctx, cancel := context.WithTimeout(context.Background(), timeout)
		_, err := client.RemoveOutbound(ctx, &command.RemoveOutboundRequest{Tag: apiLoopPingTag})
		cancel()
		if !isHandlerReachableError(err) {
			return apiLoopResponse{ID: req.ID, OK: false, Error: "HandlerService unreachable: " + err.Error()}, false
		}
		return apiLoopResponse{ID: req.ID, OK: true}, false
	case "quit":
		return apiLoopResponse{ID: req.ID, OK: true}, true
	case "ado":
		if len(req.Outbounds) == 0 {
			return apiLoopResponse{ID: req.ID, OK: true, Count: 0}, false
		}
		var errs []string
		okCount := 0
		for i, raw := range req.Outbounds {
			addReq, err := buildOutbound(raw)
			if err != nil {
				errs = append(errs, fmt.Sprintf("[%d] %v", i, err))
				continue
			}
			ctx, cancel := context.WithTimeout(context.Background(), timeout)
			_, err = client.AddOutbound(ctx, addReq)
			cancel()
			if err != nil {
				errs = append(errs, fmt.Sprintf("[%d] %v", i, err))
				continue
			}
			okCount++
		}
		resp := apiLoopResponse{ID: req.ID, OK: len(errs) == 0, Count: okCount}
		if len(errs) > 0 {
			resp.Error = errs[0]
			resp.Errors = errs
		}
		return resp, false
	case "rmo":
		if len(req.Tags) == 0 {
			return apiLoopResponse{ID: req.ID, OK: true, Count: 0}, false
		}
		var errs []string
		okCount := 0
		for _, tag := range req.Tags {
			t := strings.TrimSpace(tag)
			if t == "" {
				continue
			}
			ctx, cancel := context.WithTimeout(context.Background(), timeout)
			_, err := client.RemoveOutbound(ctx, &command.RemoveOutboundRequest{Tag: t})
			cancel()
			if err != nil {
				errs = append(errs, fmt.Sprintf("%s: %v", t, err))
				continue
			}
			okCount++
		}
		resp := apiLoopResponse{ID: req.ID, OK: len(errs) == 0, Count: okCount}
		if len(errs) > 0 {
			resp.Error = errs[0]
			resp.Errors = errs
		}
		return resp, false
	default:
		return apiLoopResponse{ID: req.ID, OK: false, Error: "unknown op: " + req.Op}, false
	}
}
