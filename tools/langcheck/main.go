// langcheck validates Pilas Weather XML language packs.
//
// Usage:
//
//	go run ./tools/langcheck <pack.xml> [base.xml]
//	go run ./tools/langcheck languages/*.xml
//
// It mirrors the in-app validator (core:localization LanguagePackParser):
//
//   - well-formed XML (encoding/xml rejects DOCTYPE/ENTITY by default),
//   - required <language> attributes and schemaVersion support,
//   - duplicate string ids within a section,
//   - missing translations vs. the base pack (en-US),
//   - unknown ids not present in the base pack,
//   - %1$s-style placeholder compatibility with the base string.
//
// Exit codes: 0 = clean (warnings allowed), 1 = errors, 2 = usage/IO failure.
package main

import (
	"encoding/xml"
	"fmt"
	"os"
	"path/filepath"
	"regexp"
	"sort"
	"strings"
)

const currentSchemaVersion = 1

type language struct {
	SchemaVersion int    `xml:"schemaVersion,attr"`
	Code          string `xml:"code,attr"`
	Name          string `xml:"name,attr"`
	NativeName    string `xml:"nativeName,attr"`
	BaseLanguage  string `xml:"baseLanguage,attr"`
	BaseVersion   string `xml:"baseVersion,attr"`
	Direction     string `xml:"direction,attr"`
	Sections      []section `xml:"section"`
}

type section struct {
	Name    string   `xml:"name,attr"`
	Strings []strEntry `xml:"string"`
}

type strEntry struct {
	ID   string `xml:"id,attr"`
	Body string `xml:",chardata"`
}

type issue struct {
	severity string // "ERROR" | "WARN"
	kind     string
	section  string
	id       string
	detail   string
}

var placeholderRe = regexp.MustCompile(`%(\d+\$)?[sd]`)

func placeholders(s string) []string {
	m := placeholderRe.FindAllString(s, -1)
	sort.Strings(m)
	return m
}

func parsePack(path string) (*language, []issue, error) {
	data, err := os.ReadFile(path)
	if err != nil {
		return nil, nil, err
	}
	// encoding/xml's decoder does NOT resolve external entities and fails on
	// undefined ones: XXE attempts are rejected at decode time. Additionally
	// reject DOCTYPE outright so a malicious pack never even parses.
	if idx := strings.Index(strings.ToLower(string(data)), "<!doctype"); idx >= 0 {
		return nil, []issue{{"ERROR", "malformed", "", "", "DOCTYPE declarations are rejected (XXE protection)"}}, nil
	}

	var lang language
	if err := xml.Unmarshal(data, &lang); err != nil {
		return nil, []issue{{"ERROR", "malformed", "", "", fmt.Sprintf("XML error: %v", err)}}, nil
	}

	var issues []issue
	if lang.Code == "" || lang.Name == "" || lang.NativeName == "" {
		issues = append(issues, issue{"ERROR", "malformed", "", "", "missing required attributes (code, name, nativeName)"})
	}
	if lang.SchemaVersion != currentSchemaVersion {
		issues = append(issues, issue{"ERROR", "incompatible_schema", "", "",
			fmt.Sprintf("schemaVersion %d, want %d", lang.SchemaVersion, currentSchemaVersion)})
	}
	if lang.Direction != "ltr" && lang.Direction != "rtl" {
		issues = append(issues, issue{"ERROR", "malformed", "", "",
			fmt.Sprintf("direction %q must be ltr or rtl", lang.Direction)})
	}

	// Duplicate ids + empty strings within the pack.
	seen := map[string]bool{}
	for _, sec := range lang.Sections {
		if sec.Name == "" {
			issues = append(issues, issue{"ERROR", "malformed", "", "", "section without name attribute"})
			continue
		}
		for _, s := range sec.Strings {
			if s.ID == "" {
				issues = append(issues, issue{"ERROR", "malformed", sec.Name, "", "string without id attribute"})
				continue
			}
			key := sec.Name + "/" + s.ID
			if seen[key] {
				issues = append(issues, issue{"ERROR", "duplicate_id", sec.Name, s.ID, ""})
			}
			seen[key] = true
			if strings.TrimSpace(s.Body) == "" {
				issues = append(issues, issue{"ERROR", "empty_string", sec.Name, s.ID, ""})
			}
		}
	}
	return &lang, issues, nil
}

// crossPack compares candidate against base: missing translations, unknown ids,
// placeholder mismatches.
func crossPack(candidate, base *language) []issue {
	var issues []issue
	if base == nil {
		return issues // no base pack available: intra-pack checks only
	}
	baseStrings := map[string]strEntry{}
	for _, sec := range base.Sections {
		for _, s := range sec.Strings {
			baseStrings[sec.Name+"/"+s.ID] = s
		}
	}
	for _, sec := range candidate.Sections {
		for _, s := range sec.Strings {
			key := sec.Name + "/" + s.ID
			if _, ok := baseStrings[key]; !ok {
				issues = append(issues, issue{"WARN", "unknown_id", sec.Name, s.ID, "not present in base pack"})
			}
		}
	}
	candidateStrings := map[string]strEntry{}
	for _, sec := range candidate.Sections {
		for _, s := range sec.Strings {
			candidateStrings[sec.Name+"/"+s.ID] = s
		}
	}
	for key, baseStr := range baseStrings {
		candStr, ok := candidateStrings[key]
		if !ok {
			parts := strings.SplitN(key, "/", 2)
			issues = append(issues, issue{"WARN", "missing_translation", parts[0], parts[1], ""})
			continue
		}
		bp := strings.Join(placeholders(baseStr.Body), ",")
		cp := strings.Join(placeholders(candStr.Body), ",")
		if bp != cp {
			issues = append(issues, issue{"ERROR", "placeholder_mismatch",
				strings.SplitN(key, "/", 2)[0], strings.SplitN(key, "/", 2)[1],
				fmt.Sprintf("base [%s] vs pack [%s]", bp, cp)})
		}
	}
	return issues
}

func main() {
	args := os.Args[1:]
	if len(args) == 0 {
		fmt.Fprintln(os.Stderr, "usage: langcheck <pack.xml>... [base.xml]")
		fmt.Fprintln(os.Stderr, "  The last en-US pack found (or languages/en-US.xml) is used as base when comparing.")
		os.Exit(2)
	}

	basePath := "languages/en-US.xml"
	if _, err := os.Stat(basePath); err != nil {
		basePath = ""
	}
	// Allow explicit base as last arg if it parses.
	if len(args) >= 2 {
		if lang, _, err := parsePack(args[len(args)-1]); err == nil && lang != nil && lang.Code == "en-US" && len(args) > 1 {
			basePath = args[len(args)-1]
			args = args[:len(args)-1]
		}
	}

	var base *language
	if basePath != "" {
		lang, _, err := parsePack(basePath)
		if err == nil {
			base = lang
		}
	}

	totalErrors := 0
	for _, path := range args {
		if path == basePath {
			continue
		}
		fmt.Printf("== %s\n", filepath.Base(path))
		pack, issues, err := parsePack(path)
		if err != nil {
			fmt.Printf("  ERROR malformed: %v\n", err)
			totalErrors++
			continue
		}
		issues = append(issues, crossPack(pack, base)...)
		for _, iss := range issues {
			if iss.severity == "ERROR" {
				fmt.Printf("  ERROR %-20s %s/%s %s\n", iss.kind, iss.section, iss.id, iss.detail)
				totalErrors++
			} else {
				fmt.Printf("  WARN  %-20s %s/%s %s\n", iss.kind, iss.section, iss.id, iss.detail)
			}
		}
		if len(issues) == 0 {
			fmt.Printf("  OK: %d strings validated\n", countStrings(pack))
		}
	}
	if totalErrors > 0 {
		fmt.Printf("\nFAILED with %d error(s)\n", totalErrors)
		os.Exit(1)
	}
	fmt.Println("\nAll packs valid.")
}

func countStrings(lang *language) int {
	n := 0
	for _, sec := range lang.Sections {
		n += len(sec.Strings)
	}
	return n
}
