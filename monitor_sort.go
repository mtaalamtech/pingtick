package main

import (
	"cmp"
	"net/netip"
	"slices"
	"strings"
)

// statusRank puts the rows that need attention first when sorting by Status.
func statusRank(status string) int {
	switch status {
	case "offline":
		return 0
	case "unknown":
		return 1
	case "online":
		return 2
	}
	return 3
}

// compareAddresses orders IP addresses numerically (10.0.0.2 before 10.0.0.10)
// and falls back to text for hostnames.
func compareAddresses(a, b string) int {
	ipA, errA := netip.ParseAddr(a)
	ipB, errB := netip.ParseAddr(b)
	switch {
	case errA == nil && errB == nil:
		return ipA.Compare(ipB)
	case errA == nil:
		return -1
	case errB == nil:
		return 1
	}
	return strings.Compare(strings.ToLower(a), strings.ToLower(b))
}

func failedRatio(t *Target) float64 {
	if t.TotalSent == 0 {
		return -1
	}
	return float64(t.FailedCount) / float64(t.TotalSent)
}

// compareByColumn compares two targets on one monitor column, using the
// underlying values rather than the text shown in the cell.
func compareByColumn(column int, a, b *Target) int {
	switch monitorColumns[column].title {
	case "Status":
		return cmp.Compare(statusRank(a.Status), statusRank(b.Status))
	case "Host":
		return compareAddresses(a.Host, b.Host)
	case "Reply IP":
		return compareAddresses(a.ReplyIP, b.ReplyIP)
	case "Result":
		// Rows without a result ("-") go after the ones that have one.
		hasResult := func(t *Target) int {
			if t.Status == "online" {
				return 0
			}
			return 1
		}
		if c := cmp.Compare(hasResult(a), hasResult(b)); c != 0 {
			return c
		}
		return cmp.Compare(a.Latency, b.Latency)
	case "Min":
		return cmp.Compare(a.MinLatency, b.MinLatency)
	case "Max":
		return cmp.Compare(a.MaxLatency, b.MaxLatency)
	case "Sent":
		return cmp.Compare(a.TotalSent, b.TotalSent)
	case "Failed":
		return cmp.Compare(a.FailedCount, b.FailedCount)
	case "% Failed":
		return cmp.Compare(failedRatio(a), failedRatio(b))
	case "TTL":
		return cmp.Compare(a.TTL, b.TTL)
	case "Last Check":
		return a.LastCheck.Compare(b.LastCheck)
	}
	value := monitorColumns[column].value
	return strings.Compare(strings.ToLower(value(a)), strings.ToLower(value(b)))
}

// sortTargets sorts rows in place by a monitor column. Rows that compare equal
// stay in name order, so they don't jump around between refreshes. A column
// of -1 keeps the order the rows came in.
func sortTargets(rows []*Target, column int, descending bool) {
	if column < 0 || column >= len(monitorColumns) {
		return
	}
	slices.SortStableFunc(rows, func(a, b *Target) int {
		c := compareByColumn(column, a, b)
		if descending {
			c = -c
		}
		if c == 0 {
			c = strings.Compare(strings.ToLower(a.Name), strings.ToLower(b.Name))
		}
		return c
	})
}

// nextSort returns the sort after a click on a column header: a new column
// sorts ascending, and clicking the same column again reverses it.
func nextSort(current int, descending bool, clicked int) (int, bool) {
	if clicked == current {
		return current, !descending
	}
	return clicked, false
}
