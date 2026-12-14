// forecast-fixtures processes Open-Meteo API fixtures for development and tests.
//
// Usage:
//
//	go run ./tools/forecast-fixtures <command> [args]
//
// Commands:
//
//	validate <file.json>   - check a captured forecast fixture against the schema
//	                        (required keys, parallel array lengths, numeric types)
//	snapshot <file.json> <date> - extract the daily row for <date> as a compact
//	                        snapshot JSON (used to seed Forecast Tracking tests)
//	scenario                - print the spec's Sunday->Thursday tracking scenario
//	                        as fixture JSON for change-detection tests
package main

import (
	"encoding/json"
	"fmt"
	"os"
	"strings"
)

type forecastFixture struct {
	Latitude       float64        `json:"latitude"`
	Longitude      float64        `json:"longitude"`
	Timezone       string         `json:"timezone"`
	UTCOffset      int            `json:"utc_offset_seconds"`
	Current        map[string]any `json:"current"`
	Hourly         map[string]any `json:"hourly"`
	Daily          map[string]any `json:"daily"`
	HourlyUnits    map[string]string `json:"hourly_units"`
	DailyUnits     map[string]string `json:"daily_units"`
}

func main() {
	if len(os.Args) < 2 {
		usage()
		os.Exit(2)
	}
	switch os.Args[1] {
	case "validate":
		if len(os.Args) < 3 {
			usage()
			os.Exit(2)
		}
		if err := validate(os.Args[2]); err != nil {
			fmt.Printf("INVALID: %v\n", err)
			os.Exit(1)
		}
		fmt.Println("VALID")
	case "snapshot":
		if len(os.Args) < 4 {
			usage()
			os.Exit(2)
		}
		if err := snapshot(os.Args[2], os.Args[3]); err != nil {
			fmt.Printf("ERROR: %v\n", err)
			os.Exit(1)
		}
	case "scenario":
		scenario()
	default:
		usage()
		os.Exit(2)
	}
}

func usage() {
	fmt.Fprintln(os.Stderr, `forecast-fixtures - Open-Meteo fixture tooling

commands:
  validate <file.json>       validate fixture structure
  snapshot <file.json> <date> extract one daily row as snapshot JSON (yyyy-mm-dd)
  scenario                    emit the spec tracking scenario as JSON`)
}

func validate(path string) error {
	data, err := os.ReadFile(path)
	if err != nil {
		return err
	}
	var f forecastFixture
	if err := json.Unmarshal(data, &f); err != nil {
		return fmt.Errorf("JSON: %w", err)
	}
	if f.Latitude == 0 && f.Longitude == 0 && f.Timezone == "" {
		return fmt.Errorf("missing top-level latitude/longitude/timezone")
	}
	if len(f.Current) == 0 {
		return fmt.Errorf("missing current block")
	}
	if _, ok := f.Current["time"]; !ok {
		return fmt.Errorf("current.time missing")
	}
	if len(f.Hourly) == 0 {
		return fmt.Errorf("missing hourly block")
	}
	// Parallel-array length consistency: every hourly.* series must match hourly.time.
	hTimes, ok := f.Hourly["time"].([]any)
	if !ok {
		return fmt.Errorf("hourly.time missing")
	}
	for k, v := range f.Hourly {
		if k == "time" {
			continue
		}
		series, ok := v.([]any)
		if !ok {
			return fmt.Errorf("hourly.%s is not an array", k)
		}
		if len(series) != len(hTimes) {
			return fmt.Errorf("hourly.%s length %d != time length %d", k, len(series), len(hTimes))
		}
	}
	if len(f.Daily) != 0 {
		dTimes, ok := f.Daily["time"].([]any)
		if !ok {
			return fmt.Errorf("daily.time missing")
		}
		for k, v := range f.Daily {
			if k == "time" {
				continue
			}
			series, ok := v.([]any)
			if !ok {
				return fmt.Errorf("daily.%s is not an array", k)
			}
			if len(series) != len(dTimes) {
				return fmt.Errorf("daily.%s length %d != time length %d", k, len(series), len(dTimes))
			}
		}
	}
	return nil
}

func snapshot(path, date string) error {
	data, err := os.ReadFile(path)
	if err != nil {
		return err
	}
	var f forecastFixture
	if err := json.Unmarshal(data, &f); err != nil {
		return err
	}
	dates, ok := f.Daily["time"].([]any)
	if !ok {
		return fmt.Errorf("daily.time missing")
	}
	idx := -1
	for i, d := range dates {
		if s, ok := d.(string); ok && strings.HasPrefix(s, date) {
			idx = i
			break
		}
	}
	if idx < 0 {
		return fmt.Errorf("date %s not found in fixture (dates: %v)", date, dates)
	}
	row := map[string]any{}
	for k, v := range f.Daily {
		series, ok := v.([]any)
		if !ok || k == "time" {
			continue
		}
		if idx < len(series) {
			row[k] = series[idx]
		}
	}
	out, _ := json.MarshalIndent(row, "", "  ")
	fmt.Println(string(out))
	return nil
}

// scenario prints the spec's example: Sunday's forecast for Thursday (28/19,
// partly cloudy) and Tuesday's revision (22/18, rain + thunderstorms).
func scenario() {
	sunday := map[string]any{
		"targetDate": "2026-12-17", "retrievedAt": "2026-12-13T09:00",
		"maxTempC": 28.0, "minTempC": 19.0,
		"precipitationProbabilityPct": 10, "precipitationMm": 0.0,
		"weatherCode": 2, "windMaxKmh": 12.0,
	}
	tuesday := map[string]any{
		"targetDate": "2026-12-17", "retrievedAt": "2026-12-15T09:00",
		"maxTempC": 22.0, "minTempC": 18.0,
		"precipitationProbabilityPct": 70, "precipitationMm": 6.0,
		"weatherCode": 95, "windMaxKmh": 30.0,
	}
	out, _ := json.MarshalIndent(map[string]any{
		"scenario": "spec-forecast-tracking",
		"versions": []map[string]any{sunday, tuesday},
	}, "", "  ")
	fmt.Println(string(out))
}
