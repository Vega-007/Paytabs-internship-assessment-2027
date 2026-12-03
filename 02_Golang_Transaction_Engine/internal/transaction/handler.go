package transaction

import (
	"encoding/json"
	"errors"
	"io"
	"net/http"

	"paytabs-transaction-engine/internal/card"
)

const maxRequestBodyBytes = 1 << 20 // 1 MiB

// Handler exposes HTTP endpoints for transaction processing and card inquiries.
type Handler struct {
	txService   *Service
	cardService *card.Service
}

// NewHandler creates a new Handler wired with transaction and card services.
func NewHandler(txService *Service, cardService *card.Service) *Handler {
	return &Handler{
		txService:   txService,
		cardService: cardService,
	}
}

// ProcessTransaction handles POST /api/transaction requests.
func (h *Handler) ProcessTransaction(w http.ResponseWriter, r *http.Request) {
	r.Body = http.MaxBytesReader(w, r.Body, maxRequestBodyBytes)
	defer r.Body.Close()

	var req Request
	dec := json.NewDecoder(r.Body)
	dec.DisallowUnknownFields()
	if err := dec.Decode(&req); err != nil {
		writeJSON(w, http.StatusBadRequest, Response{
			Status:   StatusFailed,
			RespCode: RespCodeInvalidRequest,
			Message:  "Invalid JSON request body",
		})
		return
	}

	// Reject trailing tokens after the primary JSON object.
	var trailing any
	if err := dec.Decode(&trailing); !errors.Is(err, io.EOF) {
		writeJSON(w, http.StatusBadRequest, Response{
			Status:   StatusFailed,
			RespCode: RespCodeInvalidRequest,
			Message:  "Invalid JSON request body",
		})
		return
	}

	status, resp := h.txService.Process(req)
	writeJSON(w, status, resp)
}

// GetBalance handles GET /api/card/balance/{cardNumber} requests.
func (h *Handler) GetBalance(w http.ResponseWriter, r *http.Request) {
	cardNumber := r.PathValue("cardNumber")
	resp, err := h.cardService.GetBalance(cardNumber)
	if err != nil {
		writeCardLookupError(w, cardNumber)
		return
	}

	writeJSON(w, http.StatusOK, resp)
}

// GetTransactions handles GET /api/card/transactions/{cardNumber} requests.
func (h *Handler) GetTransactions(w http.ResponseWriter, r *http.Request) {
	cardNumber := r.PathValue("cardNumber")
	resp, err := h.txService.GetHistory(cardNumber)
	if err != nil {
		writeCardLookupError(w, cardNumber)
		return
	}

	writeJSON(w, http.StatusOK, resp)
}

func writeCardLookupError(w http.ResponseWriter, cardNumber string) {
	status := http.StatusNotFound
	if !card.IsValidCardNumberFormat(cardNumber) {
		status = http.StatusBadRequest
	}
	writeJSON(w, status, Response{
		Status:   StatusFailed,
		RespCode: RespCodeInvalidCard,
		Message:  "Invalid card",
	})
}

func writeJSON(w http.ResponseWriter, status int, payload any) {
	w.Header().Set("Content-Type", "application/json")
	w.WriteHeader(status)
	_ = json.NewEncoder(w).Encode(payload)
}
