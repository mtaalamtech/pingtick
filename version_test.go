package main

import (
	"encoding/json"
	"net/http/httptest"
	"os"
	"regexp"
	"testing"
)

func TestAppVersionMatchesWinres(t *testing.T) {
	data, err := os.ReadFile("winres/winres.json")
	if err != nil {
		t.Fatal(err)
	}
	m := regexp.MustCompile(`"ProductVersion":\s*"([^"]+)"`).FindSubmatch(data)
	if m == nil {
		t.Fatal("ProductVersion not found in winres/winres.json")
	}
	if got := string(m[1]); got != appVersion {
		t.Fatalf("winres ProductVersion is %q but appVersion is %q", got, appVersion)
	}
}

func TestStatusReportsVersion(t *testing.T) {
	rec := httptest.NewRecorder()
	handleStatus(rec, httptest.NewRequest("GET", "/api/status", nil))
	var body map[string]string
	if err := json.Unmarshal(rec.Body.Bytes(), &body); err != nil {
		t.Fatal(err)
	}
	if body["status"] != "ok" || body["version"] != appVersion {
		t.Fatalf("unexpected status body: %v", body)
	}
}
