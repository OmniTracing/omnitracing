package process

import (
	"bytes"
	"crypto/rand"
	"strings"
	"testing"

	"github.com/go-kratos/kratos/v2/log"
	"go.opentelemetry.io/collector/pdata/pcommon"
)

func TestDeserialize(t *testing.T) {
	tid1 := generateRandomTraceID()
	tid2 := generateRandomTraceID()
	traceIds := [][]byte{tid1[:], tid2[:]}
	res, err := Serialize(traceIds)
	if err != nil {
		t.Fatalf("Serialize failed: %v", err)
	}
	desRes, err := Deserialize(res)
	if err != nil {
		t.Fatalf("Deserialize failed: %v", err)
	}
	if len(traceIds) != len(desRes) {
		t.Fatalf("Length mismatch: original %d, deserialized %d", len(traceIds), len(desRes))
	}
	for i := range traceIds {
		if !bytes.Equal(traceIds[i], desRes[i]) {
			t.Fatalf("Data mismatch at index %d", i)
		}
	}
}

func TestEncodeDecodeFrameRoundTrip(t *testing.T) {
	tid1 := generateRandomTraceID()
	tid2 := generateRandomTraceID()
	in := [][]byte{tid1[:], tid2[:]}
	frame, err := EncodeFrame("coordinator-pod-0", in)
	if err != nil {
		t.Fatalf("EncodeFrame failed: %v", err)
	}
	sender, out, err := DecodeFrame(frame)
	if err != nil {
		t.Fatalf("DecodeFrame failed: %v", err)
	}
	if sender != "coordinator-pod-0" {
		t.Fatalf("expected sender coordinator-pod-0, got %q", sender)
	}
	if len(out) != 2 || !bytes.Equal(out[0], tid1[:]) || !bytes.Equal(out[1], tid2[:]) {
		t.Fatalf("decoded traceIds mismatch")
	}
}

func TestDecodeFrameRejectsInvalidInputs(t *testing.T) {
	if _, _, err := DecodeFrame([]byte{0x00}); err == nil {
		t.Fatal("expected error for short frame")
	}
	if _, _, err := DecodeFrame([]byte{0x00, 0x05, 'a', 'b'}); err == nil {
		t.Fatal("expected error for truncated podName")
	}
	if _, _, err := DecodeFrame([]byte{0x00, 0x01, 'a', 0x01, 0x02}); err == nil {
		t.Fatal("expected error for non-multiple-of-16 trace payload")
	}
}

func TestEncodeDecodeFrameBoundaries(t *testing.T) {
	maxName := strings.Repeat("p", 65535)
	frame, err := EncodeFrame(maxName, nil)
	if err != nil {
		t.Fatalf("expected 65535-byte podName to succeed, got %v", err)
	}
	if sender, ids, err := DecodeFrame(frame); err != nil || sender != maxName || len(ids) != 0 {
		t.Fatalf("round-trip failed for 65535-byte podName: senderLen=%d ids=%d err=%v", len(sender), len(ids), err)
	}
	if _, err := EncodeFrame(strings.Repeat("p", 65536), nil); err == nil {
		t.Fatal("expected error for 65536-byte podName")
	}
	if sender, ids, err := DecodeFrame([]byte{0x00, 0x00}); err != nil || sender != "" || len(ids) != 0 {
		t.Fatalf("expected empty 2-byte frame to decode cleanly: sender=%q ids=%d err=%v", sender, len(ids), err)
	}
	if sender, ids, err := DecodeFrame([]byte{0x00, 0x01, 'a'}); err != nil || sender != "a" || len(ids) != 0 {
		t.Fatalf("expected exact podName frame with 0 ids to decode cleanly: sender=%q ids=%d err=%v", sender, len(ids), err)
	}
}

func TestResolveTraceChannel(t *testing.T) {
	t.Setenv(traceChannelEnvKey, "")
	if got := resolveTraceChannel(); got != DefaultTraceChannel {
		t.Fatalf("expected default channel %q, got %q", DefaultTraceChannel, got)
	}
	t.Setenv(traceChannelEnvKey, " custom:channel ")
	if got := resolveTraceChannel(); got != "custom:channel" {
		t.Fatalf("expected trimmed custom channel, got %q", got)
	}
}

func generateRandomTraceID() pcommon.TraceID {
	var traceId pcommon.TraceID
	if _, err := rand.Read(traceId[:]); err != nil {
		log.Fatalf("Failed to generate TraceID: %v", err)
	}
	return traceId
}
