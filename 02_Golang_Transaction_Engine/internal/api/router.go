package api

import (
	"encoding/json"
	"log"
	"net/http"
	"time"

	"paytabs-transaction-engine/internal/card"
	"paytabs-transaction-engine/internal/storage"
	"paytabs-transaction-engine/internal/transaction"
)

// NewRouter constructs the HTTP router and wires all application layers.
func NewRouter(store *storage.MemoryStore) http.Handler {
	cardSvc := card.NewService(store)
	txSvc := transaction.NewService(store)
	handler := transaction.NewHandler(txSvc, cardSvc)

	mux := http.NewServeMux()
	mux.HandleFunc("POST /api/transaction", handler.ProcessTransaction)
	mux.HandleFunc("GET /api/card/balance/{cardNumber}", handler.GetBalance)
	mux.HandleFunc("GET /api/card/transactions/{cardNumber}", handler.GetTransactions)
	mux.HandleFunc("GET /health", func(w http.ResponseWriter, _ *http.Request) {
		w.Header().Set("Content-Type", "application/json")
		w.WriteHeader(http.StatusOK)
		_ = json.NewEncoder(w).Encode(map[string]string{"status": "UP"})
	})

	return loggingMiddleware(mux)
}

type statusRecorder struct {
	http.ResponseWriter
	status int
}

func (sr *statusRecorder) WriteHeader(code int) {
	sr.status = code
	sr.ResponseWriter.WriteHeader(code)
}

// loggingMiddleware logs request method, path, HTTP status, and duration.
// It intentionally does not read or log request bodies to protect sensitive PINs.
func loggingMiddleware(next http.Handler) http.Handler {
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		start := time.Now()
		rec := &statusRecorder{ResponseWriter: w, status: http.StatusOK}
		next.ServeHTTP(rec, r)
		log.Printf("%s %s -> %d (%s)", r.Method, r.URL.Path, rec.status, time.Since(start).Round(time.Microsecond))
	})
}
