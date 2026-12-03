package transaction

import (
	"encoding/json"
	"errors"
	"log"
	"math"
	"net/http"
	"strings"
	"time"

	"paytabs-transaction-engine/internal/card"
	"paytabs-transaction-engine/internal/security"
)

// Store defines the thread-safe persistence operations required by the transaction service.
type Store interface {
	WithCardLock(cardNumber string, fn func(c *card.Card, exists bool) Outcome) Outcome
	GetTransactions(cardNumber string) ([]Record, bool)
	RecordAttempt(record Record)
}

// Service implements payment transaction validation, execution, and history retrieval.
type Service struct {
	store Store
	now   func() time.Time
}

// NewService creates a new transaction Service backed by the provided Store.
func NewService(store Store) *Service {
	return &Service{
		store: store,
		now:   func() time.Time { return time.Now().UTC() },
	}
}

// Process validates the transaction request, performs atomic balance updates under lock,
// records both successful and failed attempts, and returns the HTTP status and response.
func (s *Service) Process(req Request) (int, Response) {
	if req.CardNumber == nil || req.PIN == nil || req.Type == nil || req.Amount == nil {
		return http.StatusBadRequest, Response{
			Status:   StatusFailed,
			RespCode: RespCodeMissingFields,
			Message:  "Missing required fields",
		}
	}

	cardNumber := strings.TrimSpace(*req.CardNumber)
	pin := *req.PIN
	txType := strings.TrimSpace(*req.Type)

	amountMinor, err := card.ParseAmountMinor(*req.Amount)
	if err != nil {
		if errors.Is(err, card.ErrInvalidAmountPrecision) || errors.Is(err, card.ErrAmountOverflow) {
			return s.recordPrecheckFailure(cardNumber, txType, json.Number("0"), http.StatusBadRequest, RespCodeInvalidAmount, "Amount must be greater than zero")
		}
		return http.StatusBadRequest, Response{
			Status:   StatusFailed,
			RespCode: RespCodeInvalidRequest,
			Message:  "Invalid JSON request body",
		}
	}

	formattedAmount := card.FormatMinorAsJSON(amountMinor)

	if !card.IsValidCardNumberFormat(cardNumber) {
		return s.recordPrecheckFailure(cardNumber, txType, formattedAmount, http.StatusBadRequest, RespCodeInvalidCard, "Invalid card")
	}

	if txType != TypeWithdraw && txType != TypeTopup {
		return s.recordPrecheckFailure(cardNumber, txType, formattedAmount, http.StatusBadRequest, RespCodeInvalidType, "Unsupported transaction type")
	}

	if amountMinor <= 0 {
		return s.recordPrecheckFailure(cardNumber, txType, formattedAmount, http.StatusBadRequest, RespCodeInvalidAmount, "Amount must be greater than zero")
	}

	txID, err := security.GenerateTransactionID()
	if err != nil {
		log.Printf("transaction error: failed to generate transaction ID: %v", err)
		return http.StatusInternalServerError, Response{
			Status:   StatusFailed,
			RespCode: RespCodeInternalError,
			Message:  "Unable to process transaction",
		}
	}
	timestamp := s.now().UTC().Format(time.RFC3339)

	outcome := s.store.WithCardLock(cardNumber, func(c *card.Card, exists bool) Outcome {
		if !exists {
			return buildFailureOutcome(txID, cardNumber, txType, formattedAmount, timestamp, http.StatusNotFound, RespCodeInvalidCard, "Invalid card")
		}

		if c.Status == card.StatusBlocked {
			return buildFailureOutcome(txID, cardNumber, txType, formattedAmount, timestamp, http.StatusForbidden, RespCodeCardBlocked, "Card is blocked")
		}

		if !security.VerifyPIN(pin, c.PINHash) {
			return buildFailureOutcome(txID, cardNumber, txType, formattedAmount, timestamp, http.StatusUnauthorized, RespCodeInvalidPIN, "Invalid PIN")
		}

		switch txType {
		case TypeWithdraw:
			if c.BalanceMinor < amountMinor {
				return buildFailureOutcome(txID, cardNumber, txType, formattedAmount, timestamp, http.StatusUnprocessableEntity, RespCodeInsufficientBalance, "Insufficient balance")
			}
			c.BalanceMinor -= amountMinor
		case TypeTopup:
			if math.MaxInt64-c.BalanceMinor < amountMinor {
				return buildFailureOutcome(txID, cardNumber, txType, formattedAmount, timestamp, http.StatusBadRequest, RespCodeInvalidAmount, "Amount exceeds maximum supported balance")
			}
			c.BalanceMinor += amountMinor
		}

		updatedBalance := card.FormatMinorAsJSON(c.BalanceMinor)
		return Outcome{
			HTTPStatus: http.StatusOK,
			Response: Response{
				Status:   StatusSuccess,
				RespCode: RespCodeSuccess,
				Balance:  &updatedBalance,
				Message:  "Transaction successful",
			},
			Record: Record{
				TransactionID: txID,
				CardNumber:    cardNumber,
				Type:          txType,
				Amount:        formattedAmount,
				Status:        StatusSuccess,
				ResponseCode:  RespCodeSuccess,
				Message:       "Transaction successful",
				Timestamp:     timestamp,
			},
		}
	})

	// Safe application log: never logs PINs or PIN hashes.
	log.Printf("transaction processed: id=%s card=%s type=%s amount=%s status=%s respCode=%s",
		outcome.Record.TransactionID,
		maskCardNumber(cardNumber),
		txType,
		formattedAmount.String(),
		outcome.Response.Status,
		outcome.Response.RespCode,
	)

	return outcome.HTTPStatus, outcome.Response
}

// GetHistory validates the card number and returns all recorded transactions for that card.
func (s *Service) GetHistory(cardNumber string) (HistoryResponse, error) {
	if !card.IsValidCardNumberFormat(cardNumber) {
		return HistoryResponse{}, card.ErrInvalidCard
	}

	records, ok := s.store.GetTransactions(cardNumber)
	if !ok {
		return HistoryResponse{}, card.ErrInvalidCard
	}

	return HistoryResponse{
		CardNumber:   cardNumber,
		Transactions: records,
	}, nil
}

func (s *Service) recordPrecheckFailure(cardNumber, txType string, amount json.Number, httpStatus int, respCode, msg string) (int, Response) {
	txID, err := security.GenerateTransactionID()
	if err != nil {
		log.Printf("transaction error: failed to generate transaction ID: %v", err)
		return http.StatusInternalServerError, Response{
			Status:   StatusFailed,
			RespCode: RespCodeInternalError,
			Message:  "Unable to process transaction",
		}
	}

	timestamp := s.now().UTC().Format(time.RFC3339)
	outcome := buildFailureOutcome(txID, cardNumber, txType, amount, timestamp, httpStatus, respCode, msg)
	s.store.RecordAttempt(outcome.Record)

	log.Printf("transaction rejected: id=%s card=%s type=%s amount=%s status=%s respCode=%s",
		txID,
		maskCardNumber(cardNumber),
		txType,
		amount.String(),
		StatusFailed,
		respCode,
	)

	return outcome.HTTPStatus, outcome.Response
}

func buildFailureOutcome(txID, cardNumber, txType string, amount json.Number, timestamp string, httpStatus int, respCode, msg string) Outcome {
	return Outcome{
		HTTPStatus: httpStatus,
		Response: Response{
			Status:   StatusFailed,
			RespCode: respCode,
			Message:  msg,
		},
		Record: Record{
			TransactionID: txID,
			CardNumber:    cardNumber,
			Type:          txType,
			Amount:        amount,
			Status:        StatusFailed,
			ResponseCode:  respCode,
			Message:       msg,
			Timestamp:     timestamp,
		},
	}
}

func maskCardNumber(cardNumber string) string {
	if len(cardNumber) <= 4 {
		return "****"
	}
	return strings.Repeat("*", len(cardNumber)-4) + cardNumber[len(cardNumber)-4:]
}
