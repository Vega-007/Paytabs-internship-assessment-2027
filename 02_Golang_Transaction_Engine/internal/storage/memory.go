package storage

import (
	"sync"

	"paytabs-transaction-engine/internal/card"
	"paytabs-transaction-engine/internal/security"
	"paytabs-transaction-engine/internal/transaction"
)

// MemoryStore provides thread-safe in-memory storage for payment cards and
// transaction history using Go maps protected by a sync.RWMutex.
type MemoryStore struct {
	mu               sync.RWMutex
	cards            map[string]*card.Card
	cardTransactions map[string][]transaction.Record
	allTransactions  []transaction.Record
}

// NewMemoryStore initializes an in-memory store seeded with sample test cards.
// Only SHA-256 PIN hashes are stored; plaintext PINs are never persisted.
func NewMemoryStore() *MemoryStore {
	store := &MemoryStore{
		cards:            make(map[string]*card.Card),
		cardTransactions: make(map[string][]transaction.Record),
		allTransactions:  make([]transaction.Record, 0),
	}

	seedCards := []struct {
		number       string
		holder       string
		pin          string
		balanceMajor int64
		status       card.Status
	}{
		{
			number:       "4123456789012345",
			holder:       "John Doe",
			pin:          "1234",
			balanceMajor: 1000,
			status:       card.StatusActive,
		},
		{
			number:       "4123456789012346",
			holder:       "Alice Smith",
			pin:          "5678",
			balanceMajor: 2000,
			status:       card.StatusActive,
		},
		{
			number:       "4123456789012347",
			holder:       "Bob Johnson",
			pin:          "4321",
			balanceMajor: 500,
			status:       card.StatusBlocked,
		},
		{
			number:       "4123456789012348",
			holder:       "Carol Williams",
			pin:          "9999",
			balanceMajor: 1500,
			status:       card.StatusActive,
		},
	}

	for _, sc := range seedCards {
		store.cards[sc.number] = &card.Card{
			CardNumber:   sc.number,
			CardHolder:   sc.holder,
			PINHash:      security.HashPIN(sc.pin),
			BalanceMinor: sc.balanceMajor * card.MinorUnitsPerMajor,
			Status:       sc.status,
		}
		store.cardTransactions[sc.number] = make([]transaction.Record, 0)
	}

	return store
}

// GetCard returns a value copy of the requested card if present.
func (s *MemoryStore) GetCard(cardNumber string) (card.Card, bool) {
	s.mu.RLock()
	defer s.mu.RUnlock()

	c, ok := s.cards[cardNumber]
	if !ok {
		return card.Card{}, false
	}
	return *c, true
}

// WithCardLock executes fn atomically while holding the store write lock and
// appends the resulting transaction record to the audit log and card history.
func (s *MemoryStore) WithCardLock(cardNumber string, fn func(c *card.Card, exists bool) transaction.Outcome) transaction.Outcome {
	s.mu.Lock()
	defer s.mu.Unlock()

	c, exists := s.cards[cardNumber]
	outcome := fn(c, exists)

	if outcome.Record.TransactionID != "" {
		s.allTransactions = append(s.allTransactions, outcome.Record)
		if exists {
			s.cardTransactions[cardNumber] = append(s.cardTransactions[cardNumber], outcome.Record)
		}
	}

	return outcome
}

// RecordAttempt appends a failed transaction attempt (such as pre-check validation
// failures) safely under the store write lock.
func (s *MemoryStore) RecordAttempt(record transaction.Record) {
	s.mu.Lock()
	defer s.mu.Unlock()

	s.allTransactions = append(s.allTransactions, record)
	if _, exists := s.cards[record.CardNumber]; exists {
		s.cardTransactions[record.CardNumber] = append(s.cardTransactions[record.CardNumber], record)
	}
}

// GetTransactions returns a defensive copy of the transaction history for a known card.
func (s *MemoryStore) GetTransactions(cardNumber string) ([]transaction.Record, bool) {
	s.mu.RLock()
	defer s.mu.RUnlock()

	if _, exists := s.cards[cardNumber]; !exists {
		return nil, false
	}

	records := s.cardTransactions[cardNumber]
	copied := make([]transaction.Record, len(records))
	copy(copied, records)
	return copied, true
}

// AllTransactions returns a defensive copy of every recorded transaction attempt.
func (s *MemoryStore) AllTransactions() []transaction.Record {
	s.mu.RLock()
	defer s.mu.RUnlock()

	copied := make([]transaction.Record, len(s.allTransactions))
	copy(copied, s.allTransactions)
	return copied
}
