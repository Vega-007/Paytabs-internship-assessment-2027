package storage

import (
	"testing"

	"paytabs-transaction-engine/internal/card"
	"paytabs-transaction-engine/internal/security"
)

func TestNewMemoryStoreSeedData(t *testing.T) {
	store := NewMemoryStore()

	expected := []struct {
		number       string
		holder       string
		pin          string
		balanceMinor int64
		status       card.Status
	}{
		{"4123456789012345", "John Doe", "1234", 100000, card.StatusActive},
		{"4123456789012346", "Alice Smith", "5678", 200000, card.StatusActive},
		{"4123456789012347", "Bob Johnson", "4321", 50000, card.StatusBlocked},
		{"4123456789012348", "Carol Williams", "9999", 150000, card.StatusActive},
	}

	for _, exp := range expected {
		c, ok := store.GetCard(exp.number)
		if !ok {
			t.Fatalf("expected seeded card %s to exist", exp.number)
		}
		if c.CardHolder != exp.holder {
			t.Fatalf("card %s holder = %q, want %q", exp.number, c.CardHolder, exp.holder)
		}
		if c.BalanceMinor != exp.balanceMinor {
			t.Fatalf("card %s balance = %d, want %d", exp.number, c.BalanceMinor, exp.balanceMinor)
		}
		if c.Status != exp.status {
			t.Fatalf("card %s status = %q, want %q", exp.number, c.Status, exp.status)
		}
		if c.PINHash == exp.pin {
			t.Fatalf("card %s stored plaintext PIN instead of hash", exp.number)
		}
		if !security.VerifyPIN(exp.pin, c.PINHash) {
			t.Fatalf("card %s PIN hash failed verification for expected PIN", exp.number)
		}
	}
}
