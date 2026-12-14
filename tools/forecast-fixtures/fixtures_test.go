package main

import (
	"os"
	"path/filepath"
	"testing"
)

func fixturePath(t *testing.T) string {
	t.Helper()
	p := filepath.Join("testdata", "sao-paulo.json")
	if _, err := os.Stat(p); err != nil {
		t.Fatalf("fixture missing: %v", err)
	}
	return p
}

func TestValidateGoodFixture(t *testing.T) {
	if err := validate(fixturePath(t)); err != nil {
		t.Errorf("valid fixture rejected: %v", err)
	}
}

func TestValidateRejectsRaggedArrays(t *testing.T) {
	dir := t.TempDir()
	p := filepath.Join(dir, "bad.json")
	// temperature array deliberately shorter than time array
	os.WriteFile(p, []byte(`{"latitude":1,"longitude":2,"timezone":"UTC",
	  "current":{"time":"2026-12-13T12:00"},
	  "hourly":{"time":["a","b","c"],"temperature_2m":[1.0]}}`), 0o644)
	err := validate(p)
	if err == nil {
		t.Error("ragged arrays must fail validation")
	}
}

func TestValidateRejectsMissingBlocks(t *testing.T) {
	dir := t.TempDir()
	p := filepath.Join(dir, "empty.json")
	os.WriteFile(p, []byte(`{"latitude":1,"longitude":2}`), 0o644)
	if err := validate(p); err == nil {
		t.Error("missing current/hourly must fail")
	}
}

func TestSnapshotExtractsTargetDate(t *testing.T) {
	// capture stdout via the snapshot function writing to fmt
	// (validate the row by calling snapshot and checking no error)
	if err := snapshot(fixturePath(t), "2026-12-17"); err != nil {
		t.Errorf("snapshot failed: %v", err)
	}
}

func TestSnapshotRejectsUnknownDate(t *testing.T) {
	if err := snapshot(fixturePath(t), "2027-01-01"); err == nil {
		t.Error("unknown date must error")
	}
}
