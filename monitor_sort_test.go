package main

import (
	"slices"
	"testing"
	"time"
)

func columnIndex(t *testing.T, title string) int {
	t.Helper()
	i := slices.IndexFunc(monitorColumns, func(c monitorColumn) bool { return c.title == title })
	if i < 0 {
		t.Fatalf("no column %q", title)
	}
	return i
}

func names(rows []*Target) []string {
	out := make([]string, len(rows))
	for i, r := range rows {
		out[i] = r.Name
	}
	return out
}

func TestSortByStatusGroupsOfflineFirst(t *testing.T) {
	rows := []*Target{
		{Name: "web", Status: "online"},
		{Name: "nas", Status: "offline"},
		{Name: "new", Status: "unknown"},
		{Name: "dns", Status: "online"},
		{Name: "cam", Status: "offline"},
	}
	status := columnIndex(t, "Status")

	sortTargets(rows, status, false)
	if got, want := names(rows), []string{"cam", "nas", "new", "dns", "web"}; !slices.Equal(got, want) {
		t.Fatalf("ascending = %v, want %v", got, want)
	}
	sortTargets(rows, status, true)
	if got, want := names(rows), []string{"dns", "web", "new", "cam", "nas"}; !slices.Equal(got, want) {
		t.Fatalf("descending = %v, want %v (ties stay in name order)", got, want)
	}
}

func TestSortUsesValuesNotCellText(t *testing.T) {
	now := time.Now()
	rows := []*Target{
		{Name: "a", Host: "10.0.0.10", TotalSent: 100, LastCheck: now},
		{Name: "b", Host: "10.0.0.9", TotalSent: 9, LastCheck: now.Add(-time.Minute)},
		{Name: "c", Host: "example.com", TotalSent: 20, LastCheck: now.Add(time.Minute)},
	}

	sortTargets(rows, columnIndex(t, "Host"), false)
	if got, want := names(rows), []string{"b", "a", "c"}; !slices.Equal(got, want) {
		t.Fatalf("host order = %v, want %v (IPs numerically, then hostnames)", got, want)
	}
	sortTargets(rows, columnIndex(t, "Sent"), false)
	if got, want := names(rows), []string{"b", "c", "a"}; !slices.Equal(got, want) {
		t.Fatalf("sent order = %v, want %v", got, want)
	}
	sortTargets(rows, columnIndex(t, "Last Check"), true)
	if got, want := names(rows), []string{"c", "a", "b"}; !slices.Equal(got, want) {
		t.Fatalf("last check order = %v, want %v", got, want)
	}
}

func TestSortResultPutsRowsWithoutResultLast(t *testing.T) {
	rows := []*Target{
		{Name: "down", Status: "offline", Latency: 0},
		{Name: "slow", Status: "online", Latency: 90},
		{Name: "fast", Status: "online", Latency: 3},
	}
	sortTargets(rows, columnIndex(t, "Result"), false)
	if got, want := names(rows), []string{"fast", "slow", "down"}; !slices.Equal(got, want) {
		t.Fatalf("result order = %v, want %v", got, want)
	}
}

func TestSortNoColumnKeepsOrder(t *testing.T) {
	rows := []*Target{{Name: "z"}, {Name: "a"}}
	sortTargets(rows, -1, false)
	if got := names(rows); !slices.Equal(got, []string{"z", "a"}) {
		t.Fatalf("order changed without a sort column: %v", got)
	}
}

func TestNextSort(t *testing.T) {
	if c, d := nextSort(-1, false, 2); c != 2 || d {
		t.Fatalf("first click = %d,%v", c, d)
	}
	if c, d := nextSort(2, false, 2); c != 2 || !d {
		t.Fatalf("second click = %d,%v", c, d)
	}
	if c, d := nextSort(2, true, 4); c != 4 || d {
		t.Fatalf("other column = %d,%v", c, d)
	}
}
