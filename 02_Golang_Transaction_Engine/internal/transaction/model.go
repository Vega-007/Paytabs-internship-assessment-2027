package transaction

import "encoding/json"

const (
	TypeWithdraw = "withdraw"
	TypeTopup    = "topup"

	StatusSuccess = "SUCCESS"
	StatusFailed  = "FAILED"

	RespCodeSuccess             = "00"
	RespCodeInvalidCard         = "05"
	RespCodeInvalidPIN          = "06"
	RespCodeInsufficientBalance = "99"
	RespCodeCardBlocked         = "CARD_BLOCKED"
	RespCodeInvalidAmount       = "INVALID_AMOUNT"
	RespCodeInvalidType         = "INVALID_TYPE"
	RespCodeMissingFields       = "MISSING_FIELDS"
	RespCodeInvalidRequest      = "INVALID_REQUEST"
	RespCodeInternalError       = "INTERNAL_ERROR"
)

// Request represents the raw incoming JSON request for POST /api/transaction.
// Pointer fields allow distinguishing omitted fields from zero values.
type Request struct {
	CardNumber *string          `json:"cardNumber"`
	PIN        *string          `json:"pin"`
	Type       *string          `json:"type"`
	Amount     *json.RawMessage `json:"amount"`
}

// Response represents the standardized JSON response for transaction requests
// and error responses.
type Response struct {
	Status   string       `json:"status"`
	RespCode string       `json:"respCode"`
	Balance  *json.Number `json:"balance,omitempty"`
	Message  string       `json:"message"`
}

// Record represents a single audited transaction attempt stored in memory.
// It never contains plaintext PINs or PIN hashes.
type Record struct {
	TransactionID string      `json:"transactionId"`
	CardNumber    string      `json:"cardNumber"`
	Type          string      `json:"type"`
	Amount        json.Number `json:"amount"`
	Status        string      `json:"status"`
	ResponseCode  string      `json:"responseCode,omitempty"`
	Message       string      `json:"message,omitempty"`
	Timestamp     string      `json:"timestamp"`
}

// HistoryResponse represents the response for GET /api/card/transactions/{cardNumber}.
type HistoryResponse struct {
	CardNumber   string   `json:"cardNumber"`
	Transactions []Record `json:"transactions"`
}

// Outcome pairs the HTTP status code, client response payload, and audit record
// produced during an atomic transaction execution.
type Outcome struct {
	HTTPStatus int
	Response   Response
	Record     Record
}
