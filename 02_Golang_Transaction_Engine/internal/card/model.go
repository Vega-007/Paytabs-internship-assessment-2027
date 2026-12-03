package card

import (
	"bytes"
	"encoding/json"
	"errors"
	"fmt"
	"math"
	"strconv"
)

// Status represents the operational state of a payment card.
type Status string

const (
	StatusActive  Status = "ACTIVE"
	StatusBlocked Status = "BLOCKED"
)

// MinorUnitsPerMajor defines the internal fixed-point scale (100 minor units = 1 major unit).
const MinorUnitsPerMajor int64 = 100

var (
	// ErrInvalidAmountType indicates a non-numeric or malformed JSON amount token.
	ErrInvalidAmountType = errors.New("invalid amount type")
	// ErrInvalidAmountPrecision indicates more than 2 decimal places in amount.
	ErrInvalidAmountPrecision = errors.New("amount exceeds supported decimal precision")
	// ErrAmountOverflow indicates the amount exceeds int64 minor-unit capacity.
	ErrAmountOverflow = errors.New("amount exceeds maximum supported value")
	// ErrInvalidCard indicates an invalid or unknown card number.
	ErrInvalidCard = errors.New("invalid card")
)

// Card represents a payment card record in the in-memory store.
// PINHash and BalanceMinor are excluded from JSON serialization to prevent
// sensitive data leaks and guarantee consistent formatted balance output.
type Card struct {
	CardNumber   string `json:"cardNumber"`
	CardHolder   string `json:"cardHolder"`
	PINHash      string `json:"-"`
	BalanceMinor int64  `json:"-"`
	Status       Status `json:"status"`
}

// BalanceResponse represents the public card balance response payload.
type BalanceResponse struct {
	CardNumber string      `json:"cardNumber"`
	Balance    json.Number `json:"balance"`
	Status     Status      `json:"status"`
}

// IsValidCardNumberFormat validates that a card number is 13 to 19 ASCII digits.
func IsValidCardNumberFormat(cardNumber string) bool {
	if len(cardNumber) < 13 || len(cardNumber) > 19 {
		return false
	}
	for i := 0; i < len(cardNumber); i++ {
		if cardNumber[i] < '0' || cardNumber[i] > '9' {
			return false
		}
	}
	return true
}

// ParseAmountMinor parses a raw JSON number token into integer minor units
// without using IEEE-754 floating-point arithmetic.
func ParseAmountMinor(raw json.RawMessage) (int64, error) {
	trimmed := bytes.TrimSpace(raw)
	if len(trimmed) == 0 || bytes.Equal(trimmed, []byte("null")) {
		return 0, ErrInvalidAmountType
	}

	s := string(trimmed)
	negative := false
	idx := 0

	if s[idx] == '-' {
		negative = true
		idx++
		if idx >= len(s) {
			return 0, ErrInvalidAmountType
		}
	}

	// Validate integer part (JSON forbids leading zeroes like "01").
	intStart := idx
	if s[idx] == '0' {
		idx++
		if idx < len(s) && s[idx] >= '0' && s[idx] <= '9' {
			return 0, ErrInvalidAmountType
		}
	} else if s[idx] >= '1' && s[idx] <= '9' {
		for idx < len(s) && s[idx] >= '0' && s[idx] <= '9' {
			idx++
		}
	} else {
		return 0, ErrInvalidAmountType
	}
	intPartStr := s[intStart:idx]

	var fracMinor int64
	if idx < len(s) {
		if s[idx] != '.' {
			return 0, ErrInvalidAmountType
		}
		idx++
		fracStart := idx
		for idx < len(s) && s[idx] >= '0' && s[idx] <= '9' {
			idx++
		}
		if idx != len(s) || idx == fracStart {
			return 0, ErrInvalidAmountType
		}
		fracStr := s[fracStart:idx]
		if len(fracStr) > 2 {
			return 0, ErrInvalidAmountPrecision
		}
		if len(fracStr) == 1 {
			fracMinor = int64(fracStr[0]-'0') * 10
		} else {
			fracMinor = int64(fracStr[0]-'0')*10 + int64(fracStr[1]-'0')
		}
	}

	whole, err := strconv.ParseInt(intPartStr, 10, 64)
	if err != nil {
		return 0, ErrAmountOverflow
	}
	if whole > (math.MaxInt64-fracMinor)/MinorUnitsPerMajor {
		return 0, ErrAmountOverflow
	}

	total := whole*MinorUnitsPerMajor + fracMinor
	if negative {
		return -total, nil
	}
	return total, nil
}

// FormatMinorAsJSON formats integer minor units as an exact JSON number.
// Whole-unit amounts omit trailing decimals (e.g., 80000 -> 800), while
// fractional amounts render two decimal places (e.g., 80050 -> 800.50).
func FormatMinorAsJSON(minor int64) json.Number {
	sign := ""
	abs := minor
	if minor < 0 {
		sign = "-"
		if minor == math.MinInt64 {
			return json.Number("-92233720368547758.08")
		}
		abs = -minor
	}

	whole := abs / MinorUnitsPerMajor
	frac := abs % MinorUnitsPerMajor
	if frac == 0 {
		return json.Number(sign + strconv.FormatInt(whole, 10))
	}
	return json.Number(fmt.Sprintf("%s%d.%02d", sign, whole, frac))
}
