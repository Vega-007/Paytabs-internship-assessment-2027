package security

import (
	"strings"
	"testing"
)

func TestHashPIN(t *testing.T) {
	// Known SHA-256 digest of "1234".
	const expected1234 = "03ac674216f3e15c761ee1a5e255f067953623c8b388b4459e13f978d7c846f4"

	got := HashPIN("1234")
	if got != expected1234 {
		t.Fatalf("HashPIN(\"1234\") = %q, want %q", got, expected1234)
	}
	if len(got) != 64 {
		t.Fatalf("expected 64-char hex digest, got length %d", len(got))
	}
	if strings.Contains(got, "1234") {
		t.Fatalf("hash must not contain plaintext PIN")
	}
}

func TestVerifyPIN(t *testing.T) {
	stored := HashPIN("1234")

	tests := []struct {
		name       string
		pin        string
		storedHash string
		want       bool
	}{
		{name: "correct PIN", pin: "1234", storedHash: stored, want: true},
		{name: "uppercase stored hash", pin: "1234", storedHash: strings.ToUpper(stored), want: true},
		{name: "incorrect PIN", pin: "9999", storedHash: stored, want: false},
		{name: "empty PIN", pin: "", storedHash: stored, want: false},
		{name: "empty stored hash", pin: "1234", storedHash: "", want: false},
	}

	for _, tc := range tests {
		t.Run(tc.name, func(t *testing.T) {
			if got := VerifyPIN(tc.pin, tc.storedHash); got != tc.want {
				t.Fatalf("VerifyPIN(%q, ...) = %v, want %v", tc.pin, got, tc.want)
			}
		})
	}
}

func TestGenerateTransactionID(t *testing.T) {
	seen := make(map[string]struct{}, 100)
	for i := 0; i < 100; i++ {
		id, err := GenerateTransactionID()
		if err != nil {
			t.Fatalf("GenerateTransactionID() unexpected error: %v", err)
		}
		if !strings.HasPrefix(id, "TXN-") || len(id) != 16 {
			t.Fatalf("unexpected transaction ID format: %q", id)
		}
		if _, dup := seen[id]; dup {
			t.Fatalf("duplicate transaction ID generated: %q", id)
		}
		seen[id] = struct{}{}
	}
}
