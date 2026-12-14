package main

import (
	"os"
	"os/exec"
	"path/filepath"
	"strings"
	"testing"
)

const validPack = `<?xml version="1.0" encoding="UTF-8"?>
<language schemaVersion="1" code="de-DE" name="German" nativeName="Deutsch" baseLanguage="en-US" baseVersion="1.0.0" direction="ltr">
  <section name="general">
    <string id="app_name">Pilas Weather</string>
    <string id="loading">Lädt…</string>
    <string id="source_and_time">Quelle: %1$s um %2$s</string>
  </section>
</language>`

const basePack = `<?xml version="1.0" encoding="UTF-8"?>
<language schemaVersion="1" code="en-US" name="English" nativeName="English" baseLanguage="en-US" baseVersion="1.0.0" direction="ltr">
  <section name="general">
    <string id="app_name">Pilas Weather</string>
    <string id="loading">Loading…</string>
    <string id="source_and_time">Source: %1$s at %2$s</string>
  </section>
</language>`

func writeFixture(t *testing.T, name, content string) string {
	t.Helper()
	path := filepath.Join(t.TempDir(), name)
	if err := os.WriteFile(path, []byte(content), 0o644); err != nil {
		t.Fatal(err)
	}
	return path
}

func runCLI(t *testing.T, args ...string) (string, error) {
	t.Helper()
	binary, err := exec.LookPath("go")
	if err != nil {
		t.Skip("go toolchain unavailable")
	}
	out, err := exec.Command(binary, append([]string{"run", ".", "run-is-not-used"}, args...)...).Output()
	return string(out), err
}

func TestParsePackValid(t *testing.T) {
	path := writeFixture(t, "de-DE.xml", validPack)
	pack, issues, err := parsePack(path)
	if err != nil {
		t.Fatalf("unexpected error: %v", err)
	}
	if pack.Code != "de-DE" {
		t.Errorf("code = %q, want de-DE", pack.Code)
	}
	for _, iss := range issues {
		if iss.severity == "ERROR" {
			t.Errorf("unexpected ERROR: %+v", iss)
		}
	}
}

func TestParsePackRejectsDOCTYPE(t *testing.T) {
	evil := `<?xml version="1.0"?><!DOCTYPE language [<!ENTITY xxe SYSTEM "file:///etc/passwd">]>
<language schemaVersion="1" code="xx" name="X" nativeName="X" direction="ltr">
  <section name="general"><string id="app_name">&xxe;</string></section>
</language>`
	path := writeFixture(t, "evil.xml", evil)
	_, issues, _ := parsePack(path)
	found := false
	for _, iss := range issues {
		if iss.severity == "ERROR" {
			found = true
		}
	}
	if !found {
		t.Error("DOCTYPE must be rejected as ERROR")
	}
}

func TestDuplicateIds(t *testing.T) {
	dup := strings.Replace(validPack, `<string id="loading">Lädt…</string>`,
		`<string id="loading">Lädt…</string>`+"\n"+`<string id="loading">Warte…</string>`, 1)
	path := writeFixture(t, "dup.xml", dup)
	_, issues, _ := parsePack(path)
	found := false
	for _, iss := range issues {
		if iss.kind == "duplicate_id" {
			found = true
		}
	}
	if !found {
		t.Error("duplicate_id must be detected")
	}
}

func TestCrossPackDetectsMissingAndPlaceholderMismatch(t *testing.T) {
	base, _, _ := parsePack(writeFixture(t, "en-US.xml", basePack))

	// Candidate missing "loading" and with bad placeholders.
	cand := `<?xml version="1.0" encoding="UTF-8"?>
<language schemaVersion="1" code="fr-FR" name="French" nativeName="Français" direction="ltr">
  <section name="general">
    <string id="app_name">Pilas Weather</string>
    <string id="source_and_time">Source : %1$s à</string>
    <string id="extra_unknown">Bonus</string>
  </section>
</language>`
	pack, _, _ := parsePack(writeFixture(t, "fr-FR.xml", cand))
	issues := crossPack(pack, base)

	var missing, mismatch, unknown bool
	for _, iss := range issues {
		switch iss.kind {
		case "missing_translation":
			missing = true
		case "placeholder_mismatch":
			mismatch = true
		case "unknown_id":
			unknown = true
		}
	}
	if !missing {
		t.Error("missing_translation not detected")
	}
	if !mismatch {
		t.Error("placeholder_mismatch not detected (candidate lost %2$s)")
	}
	if !unknown {
		t.Error("unknown_id not detected")
	}
}

func TestValidateAllLanguagePacks(t *testing.T) {
	// The real packs shipped with the app must be error-free.
	packs, err := filepath.Glob("../../languages/*.xml")
	if err != nil || len(packs) == 0 {
		t.Fatalf("no language packs found: %v", err)
	}
	basePath := ""
	for _, p := range packs {
		if strings.HasSuffix(p, "en-US.xml") {
			basePath = p
		}
	}
	base, _, err := parsePack(basePath)
	if err != nil {
		t.Fatalf("base pack unreadable: %v", err)
	}
	for _, p := range packs {
		if p == basePath {
			continue
		}
		pack, issues, err := parsePack(p)
		if err != nil {
			t.Errorf("%s: %v", p, err)
			continue
		}
		issues = append(issues, crossPack(pack, base)...)
		for _, iss := range issues {
			if iss.severity == "ERROR" {
				t.Errorf("%s: ERROR %s %s/%s %s", filepath.Base(p), iss.kind, iss.section, iss.id, iss.detail)
			}
		}
	}
}
