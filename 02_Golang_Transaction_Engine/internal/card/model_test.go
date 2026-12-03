package card

import (
	"encoding/json"
	"strings"
	"testing"
)

func TestParseAmountMinor(t *testing.T) {
	tests := []struct {
		name    string
		raw     string
		want    int64
		wantErr bool
	}{
		{name: "integer", raw: "200", want: 20000},
		{name: "one decimal", raw: "19.5", want: 1950},
		{name: "two decimals", raw: "19.99", want: 1999},
		{name: "zero", raw: "0", want: 0},
		{name: "negative", raw: "-50.25", want: -5025},
		{name: "three decimals rejected", raw: "10.123", wantErr: true},
		{name: "string rejected", raw: `"200"`, wantErr: true},
		{name: "null rejected", raw: "null", wantErr: true},
		{name: "leading zero rejected", raw: "01", wantErr: true},
		{name: "scientific notation rejected", raw: "1e2", wantErr: true},
		{name: "trailing dot rejected", raw: "10.", wantErr: true},
	}

	for _, tc := range tests {
		t.Run(tc.name, func(t *testing.T) {
			got, err := ParseAmountMinor(json.RawMessage(tc.raw))
			if (err != nil) != tc.wantErr {
				t.Fatalf("ParseAmountMinor(%s) error = %v, wantErr %v", tc.raw, err, tc.wantErr)
			}
			if !tc.wantErr && got != tc.want {
				t.Fatalf("ParseAmountMinor(%s) = %d, want %d", tc.raw, got, tc.want)
			}
		})
	}
}

func TestFormatMinorAsJSON(t *testing.T) {
	tests := []struct {
		minor int64
		want  string
	}{
		{minor: 0, want: "0"},
		{minor: 80000, want: "800"},
		{minor: 80050, want: "800.50"},
		{minor: 1999, want: "19.99"},
		{minor: -250, want: "-2.50"},
	}

	for _, tc := range tests {
		if got := FormatMinorAsJSON(tc.minor).String(); got != tc.want {
			t.Fatalf("FormatMinorAsJSON(%d) = %q, want %q", tc.minor, got, tc.want)
		}
	}
}

func TestCardJSONExcludesSensitiveFields(t *testing.T) {
	c := Card{
		CardNumber:   "4123456789012345",
		CardHolder:   "John Doe",
		PINHash:      "secret-hash-value",
		BalanceMinor: 100000,
		Status:       StatusActive,
	}

	data, err := json.Marshal(c)
	if err != nil {
		t.Fatalf("json.Marshal failed: %v", err)
	}
	encoded := string(data)
	if strings.Contains(encoded, "secret-hash-value") || strings.Contains(encoded, "pinHash") {
		t.Fatalf("serialized Card exposed PINHash: %s", encoded)
	}
}
