package tests

import (
	"bytes"
	"encoding/json"
	"io"
	"log"
	"net/http"
	"net/http/httptest"
	"strings"
	"sync"
	"sync/atomic"
	"testing"

	"paytabs-transaction-engine/internal/api"
	"paytabs-transaction-engine/internal/card"
	"paytabs-transaction-engine/internal/security"
	"paytabs-transaction-engine/internal/storage"
	"paytabs-transaction-engine/internal/transaction"
)

type routerRoundTripper struct {
	handler http.Handler
}

func (rt routerRoundTripper) RoundTrip(req *http.Request) (*http.Response, error) {
	rec := httptest.NewRecorder()
	rt.handler.ServeHTTP(rec, req)
	return rec.Result(), nil
}

type testEnv struct {
	client *http.Client
	URL    string
	store  *storage.MemoryStore
}

func setupTestServer(t *testing.T) (*testEnv, *storage.MemoryStore) {
	t.Helper()
	store := storage.NewMemoryStore()
	router := api.NewRouter(store)
	env := &testEnv{
		client: &http.Client{Transport: routerRoundTripper{handler: router}},
		URL:    "http://localhost:8082",
		store:  store,
	}
	return env, store
}

func (e *testEnv) Client() *http.Client {
	return e.client
}

func postRawTransaction(t *testing.T, client *http.Client, baseURL string, body string) (int, string, transaction.Response) {
	t.Helper()
	resp, err := client.Post(baseURL+"/api/transaction", "application/json", strings.NewReader(body))
	if err != nil {
		t.Fatalf("POST /api/transaction failed: %v", err)
	}
	defer resp.Body.Close()

	rawBytes, err := io.ReadAll(resp.Body)
	if err != nil {
		t.Fatalf("read response body: %v", err)
	}

	var decoded transaction.Response
	if err := json.Unmarshal(rawBytes, &decoded); err != nil {
		t.Fatalf("unmarshal response (%s): %v", string(rawBytes), err)
	}
	return resp.StatusCode, string(rawBytes), decoded
}

func getBalance(t *testing.T, client *http.Client, baseURL, cardNumber string) (int, card.BalanceResponse, transaction.Response) {
	t.Helper()
	resp, err := client.Get(baseURL + "/api/card/balance/" + cardNumber)
	if err != nil {
		t.Fatalf("GET /api/card/balance failed: %v", err)
	}
	defer resp.Body.Close()

	rawBytes, err := io.ReadAll(resp.Body)
	if err != nil {
		t.Fatalf("read balance body: %v", err)
	}

	if resp.StatusCode == http.StatusOK {
		var bal card.BalanceResponse
		if err := json.Unmarshal(rawBytes, &bal); err != nil {
			t.Fatalf("unmarshal balance response (%s): %v", string(rawBytes), err)
		}
		return resp.StatusCode, bal, transaction.Response{}
	}

	var errResp transaction.Response
	if err := json.Unmarshal(rawBytes, &errResp); err != nil {
		t.Fatalf("unmarshal balance error (%s): %v", string(rawBytes), err)
	}
	return resp.StatusCode, card.BalanceResponse{}, errResp
}

func getHistory(t *testing.T, client *http.Client, baseURL, cardNumber string) (int, transaction.HistoryResponse, transaction.Response) {
	t.Helper()
	resp, err := client.Get(baseURL + "/api/card/transactions/" + cardNumber)
	if err != nil {
		t.Fatalf("GET /api/card/transactions failed: %v", err)
	}
	defer resp.Body.Close()

	rawBytes, err := io.ReadAll(resp.Body)
	if err != nil {
		t.Fatalf("read history body: %v", err)
	}

	if resp.StatusCode == http.StatusOK {
		var hist transaction.HistoryResponse
		if err := json.Unmarshal(rawBytes, &hist); err != nil {
			t.Fatalf("unmarshal history response (%s): %v", string(rawBytes), err)
		}
		return resp.StatusCode, hist, transaction.Response{}
	}

	var errResp transaction.Response
	if err := json.Unmarshal(rawBytes, &errResp); err != nil {
		t.Fatalf("unmarshal history error (%s): %v", string(rawBytes), err)
	}
	return resp.StatusCode, transaction.HistoryResponse{}, errResp
}

func TestSuccessWithdrawAndTopup(t *testing.T) {
	srv, _ := setupTestServer(t)
	client := srv.Client()

	// 1. Successful withdrawal: 1000 - 200 = 800
	code, _, txResp := postRawTransaction(t, client, srv.URL, `{
		"cardNumber": "4123456789012345",
		"pin": "1234",
		"type": "withdraw",
		"amount": 200
	}`)
	if code != http.StatusOK {
		t.Fatalf("withdraw status = %d, want 200", code)
	}
	if txResp.Status != "SUCCESS" || txResp.RespCode != "00" || txResp.Balance == nil || txResp.Balance.String() != "800" {
		t.Fatalf("unexpected withdraw response: %+v", txResp)
	}

	// Verify balance via GET /api/card/balance
	balCode, balResp, _ := getBalance(t, client, srv.URL, "4123456789012345")
	if balCode != http.StatusOK || balResp.Balance.String() != "800" || balResp.Status != card.StatusActive {
		t.Fatalf("unexpected balance after withdraw: code=%d resp=%+v", balCode, balResp)
	}

	// 2. Successful top-up: 800 + 150.75 = 950.75 (verifies fixed-point decimal accuracy)
	code, _, txResp = postRawTransaction(t, client, srv.URL, `{
		"cardNumber": "4123456789012345",
		"pin": "1234",
		"type": "topup",
		"amount": 150.75
	}`)
	if code != http.StatusOK {
		t.Fatalf("topup status = %d, want 200", code)
	}
	if txResp.Status != "SUCCESS" || txResp.RespCode != "00" || txResp.Balance == nil || txResp.Balance.String() != "950.75" {
		t.Fatalf("unexpected topup response: %+v", txResp)
	}

	// 3. Withdraw exact remaining balance to confirm zero balance is explicitly serialized
	code, rawBody, txResp := postRawTransaction(t, client, srv.URL, `{
		"cardNumber": "4123456789012345",
		"pin": "1234",
		"type": "withdraw",
		"amount": 950.75
	}`)
	if code != http.StatusOK {
		t.Fatalf("full withdraw status = %d, want 200", code)
	}
	if txResp.Balance == nil || txResp.Balance.String() != "0" || !strings.Contains(rawBody, `"balance":0`) {
		t.Fatalf("expected explicit zero balance in JSON, got: %s", rawBody)
	}
}

func TestCardValidation(t *testing.T) {
	srv, _ := setupTestServer(t)
	client := srv.Client()

	tests := []struct {
		name         string
		body         string
		wantCode     int
		wantRespCode string
		wantMessage  string
	}{
		{
			name:         "invalid card number format",
			body:         `{"cardNumber":"1234","pin":"1234","type":"withdraw","amount":100}`,
			wantCode:     http.StatusBadRequest,
			wantRespCode: "05",
			wantMessage:  "Invalid card",
		},
		{
			name:         "empty card number",
			body:         `{"cardNumber":"","pin":"1234","type":"withdraw","amount":100}`,
			wantCode:     http.StatusBadRequest,
			wantRespCode: "05",
			wantMessage:  "Invalid card",
		},
		{
			name:         "unknown card",
			body:         `{"cardNumber":"4999999999999999","pin":"1234","type":"withdraw","amount":100}`,
			wantCode:     http.StatusNotFound,
			wantRespCode: "05",
			wantMessage:  "Invalid card",
		},
		{
			name:         "blocked card",
			body:         `{"cardNumber":"4123456789012347","pin":"4321","type":"withdraw","amount":100}`,
			wantCode:     http.StatusForbidden,
			wantRespCode: "CARD_BLOCKED",
			wantMessage:  "Card is blocked",
		},
	}

	for _, tc := range tests {
		t.Run(tc.name, func(t *testing.T) {
			code, _, resp := postRawTransaction(t, client, srv.URL, tc.body)
			if code != tc.wantCode || resp.Status != "FAILED" || resp.RespCode != tc.wantRespCode || resp.Message != tc.wantMessage {
				t.Fatalf("got code=%d resp=%+v, want code=%d respCode=%s msg=%s", code, resp, tc.wantCode, tc.wantRespCode, tc.wantMessage)
			}
		})
	}
}

func TestPINValidationAndNoLeakage(t *testing.T) {
	var logBuf bytes.Buffer
	origOut := log.Writer()
	log.SetOutput(&logBuf)
	defer log.SetOutput(origOut)

	srv, _ := setupTestServer(t)
	client := srv.Client()

	const targetPIN = "5678"
	targetHash := security.HashPIN(targetPIN)

	// Incorrect PIN
	code, rawWrong, resp := postRawTransaction(t, client, srv.URL, `{
		"cardNumber": "4123456789012346",
		"pin": "0000",
		"type": "withdraw",
		"amount": 100
	}`)
	if code != http.StatusUnauthorized || resp.RespCode != "06" || resp.Message != "Invalid PIN" {
		t.Fatalf("incorrect PIN got code=%d resp=%+v", code, resp)
	}

	// Empty PIN
	code, rawEmpty, resp := postRawTransaction(t, client, srv.URL, `{
		"cardNumber": "4123456789012346",
		"pin": "",
		"type": "withdraw",
		"amount": 100
	}`)
	if code != http.StatusUnauthorized || resp.RespCode != "06" || resp.Message != "Invalid PIN" {
		t.Fatalf("empty PIN got code=%d resp=%+v", code, resp)
	}

	// Correct PIN
	code, rawCorrect, resp := postRawTransaction(t, client, srv.URL, `{
		"cardNumber": "4123456789012346",
		"pin": "5678",
		"type": "withdraw",
		"amount": 100
	}`)
	if code != http.StatusOK || resp.RespCode != "00" {
		t.Fatalf("correct PIN got code=%d resp=%+v", code, resp)
	}

	// Verify neither plaintext PIN nor PIN hash leaked in responses or logs
	for _, sample := range []string{rawWrong, rawEmpty, rawCorrect, logBuf.String()} {
		if strings.Contains(sample, targetPIN) || strings.Contains(sample, "0000") || strings.Contains(sample, targetHash) {
			t.Fatalf("sensitive PIN data leaked in output/logs: %s", sample)
		}
	}
}

func TestTransactionInputValidation(t *testing.T) {
	srv, _ := setupTestServer(t)
	client := srv.Client()

	tests := []struct {
		name         string
		body         string
		wantRespCode string
	}{
		{
			name:         "zero amount",
			body:         `{"cardNumber":"4123456789012345","pin":"1234","type":"withdraw","amount":0}`,
			wantRespCode: "INVALID_AMOUNT",
		},
		{
			name:         "negative amount",
			body:         `{"cardNumber":"4123456789012345","pin":"1234","type":"withdraw","amount":-50}`,
			wantRespCode: "INVALID_AMOUNT",
		},
		{
			name:         "excessive decimal precision",
			body:         `{"cardNumber":"4123456789012345","pin":"1234","type":"withdraw","amount":10.123}`,
			wantRespCode: "INVALID_AMOUNT",
		},
		{
			name:         "invalid transaction type",
			body:         `{"cardNumber":"4123456789012345","pin":"1234","type":"transfer","amount":100}`,
			wantRespCode: "INVALID_TYPE",
		},
		{
			name:         "missing amount field",
			body:         `{"cardNumber":"4123456789012345","pin":"1234","type":"withdraw"}`,
			wantRespCode: "MISSING_FIELDS",
		},
		{
			name:         "missing pin field",
			body:         `{"cardNumber":"4123456789012345","type":"withdraw","amount":100}`,
			wantRespCode: "MISSING_FIELDS",
		},
		{
			name:         "empty json object",
			body:         `{}`,
			wantRespCode: "MISSING_FIELDS",
		},
		{
			name:         "invalid json syntax",
			body:         `{"cardNumber":"4123456789012345",`,
			wantRespCode: "INVALID_REQUEST",
		},
		{
			name:         "trailing json payload",
			body:         `{"cardNumber":"4123456789012345","pin":"1234","type":"withdraw","amount":10}{"extra":1}`,
			wantRespCode: "INVALID_REQUEST",
		},
		{
			name:         "unknown json field rejected",
			body:         `{"cardNumber":"4123456789012345","pin":"1234","type":"withdraw","amount":10,"extra":"field"}`,
			wantRespCode: "INVALID_REQUEST",
		},
		{
			name:         "empty body",
			body:         ``,
			wantRespCode: "INVALID_REQUEST",
		},
	}

	for _, tc := range tests {
		t.Run(tc.name, func(t *testing.T) {
			code, _, resp := postRawTransaction(t, client, srv.URL, tc.body)
			if code != http.StatusBadRequest || resp.Status != "FAILED" || resp.RespCode != tc.wantRespCode {
				t.Fatalf("got code=%d resp=%+v, want code=400 respCode=%s", code, resp, tc.wantRespCode)
			}
		})
	}
}

func TestInsufficientBalanceDoesNotModifyBalance(t *testing.T) {
	srv, _ := setupTestServer(t)
	client := srv.Client()

	code, _, resp := postRawTransaction(t, client, srv.URL, `{
		"cardNumber": "4123456789012345",
		"pin": "1234",
		"type": "withdraw",
		"amount": 5000
	}`)
	if code != http.StatusUnprocessableEntity || resp.Status != "FAILED" || resp.RespCode != "99" || resp.Message != "Insufficient balance" {
		t.Fatalf("unexpected insufficient balance response: code=%d resp=%+v", code, resp)
	}

	balCode, balResp, _ := getBalance(t, client, srv.URL, "4123456789012345")
	if balCode != http.StatusOK || balResp.Balance.String() != "1000" {
		t.Fatalf("balance modified after failed withdrawal: code=%d resp=%+v", balCode, balResp)
	}
}

func TestTransactionHistoryAndUnknownCardEndpoints(t *testing.T) {
	srv, _ := setupTestServer(t)
	client := srv.Client()

	// Perform 1 successful and 2 failed transactions for 4123456789012348 (initial balance 1500)
	_, _, _ = postRawTransaction(t, client, srv.URL, `{"cardNumber":"4123456789012348","pin":"9999","type":"withdraw","amount":300}`)
	_, _, _ = postRawTransaction(t, client, srv.URL, `{"cardNumber":"4123456789012348","pin":"0000","type":"withdraw","amount":100}`)
	_, _, _ = postRawTransaction(t, client, srv.URL, `{"cardNumber":"4123456789012348","pin":"9999","type":"withdraw","amount":5000}`)

	histCode, histResp, _ := getHistory(t, client, srv.URL, "4123456789012348")
	if histCode != http.StatusOK {
		t.Fatalf("history status = %d, want 200", histCode)
	}
	if histResp.CardNumber != "4123456789012348" || len(histResp.Transactions) != 3 {
		t.Fatalf("unexpected history response: %+v", histResp)
	}

	wantStatuses := []string{"SUCCESS", "FAILED", "FAILED"}
	for i, rec := range histResp.Transactions {
		if rec.TransactionID == "" || rec.Timestamp == "" || rec.CardNumber != "4123456789012348" {
			t.Fatalf("record %d missing required fields: %+v", i, rec)
		}
		if rec.Status != wantStatuses[i] {
			t.Fatalf("record %d status = %s, want %s", i, rec.Status, wantStatuses[i])
		}
	}

	// Unknown card balance and history requests
	balCode, _, balErr := getBalance(t, client, srv.URL, "4999999999999999")
	if balCode != http.StatusNotFound || balErr.RespCode != "05" {
		t.Fatalf("unknown card balance got code=%d err=%+v", balCode, balErr)
	}

	histCode, _, histErr := getHistory(t, client, srv.URL, "4999999999999999")
	if histCode != http.StatusNotFound || histErr.RespCode != "05" {
		t.Fatalf("unknown card history got code=%d err=%+v", histCode, histErr)
	}
}

func TestConcurrentWithdrawals(t *testing.T) {
	srv, _ := setupTestServer(t)
	client := srv.Client()

	// Card 4123456789012345 starts with balance 1000.
	// Launch 40 simultaneous withdrawals of 100 each (total requested = 4000).
	const workers = 40
	const withdrawAmount = 100

	var successCount atomic.Int64
	var insufficientCount atomic.Int64
	var wg sync.WaitGroup
	startGate := make(chan struct{})

	for i := 0; i < workers; i++ {
		wg.Add(1)
		go func() {
			defer wg.Done()
			<-startGate

			code, _, resp := postRawTransaction(t, client, srv.URL, `{
				"cardNumber": "4123456789012345",
				"pin": "1234",
				"type": "withdraw",
				"amount": 100
			}`)
			switch {
			case code == http.StatusOK && resp.Status == "SUCCESS":
				successCount.Add(1)
			case code == http.StatusUnprocessableEntity && resp.RespCode == "99":
				insufficientCount.Add(1)
			default:
				t.Errorf("unexpected concurrent response: code=%d resp=%+v", code, resp)
			}
		}()
	}

	close(startGate)
	wg.Wait()

	if successCount.Load() != 10 {
		t.Fatalf("expected exactly 10 successful withdrawals, got %d", successCount.Load())
	}
	if insufficientCount.Load() != 30 {
		t.Fatalf("expected exactly 30 insufficient balance rejections, got %d", insufficientCount.Load())
	}
	if totalWithdrawn := successCount.Load() * withdrawAmount; totalWithdrawn > 1000 {
		t.Fatalf("over-withdrawal occurred: %d > 1000", totalWithdrawn)
	}

	// Verify final balance is exactly 0 and never negative.
	balCode, balResp, _ := getBalance(t, client, srv.URL, "4123456789012345")
	if balCode != http.StatusOK || balResp.Balance.String() != "0" {
		t.Fatalf("expected final balance 0, got code=%d resp=%+v", balCode, balResp)
	}

	// Verify all 40 attempts were safely recorded with unique transaction IDs.
	histCode, histResp, _ := getHistory(t, client, srv.URL, "4123456789012345")
	if histCode != http.StatusOK || len(histResp.Transactions) != workers {
		t.Fatalf("expected %d recorded transactions, got code=%d count=%d", workers, histCode, len(histResp.Transactions))
	}

	seenIDs := make(map[string]struct{}, workers)
	for _, rec := range histResp.Transactions {
		if _, dup := seenIDs[rec.TransactionID]; dup {
			t.Fatalf("duplicate transaction ID under concurrency: %s", rec.TransactionID)
		}
		seenIDs[rec.TransactionID] = struct{}{}
	}
}

func TestConcurrentMixedOperations(t *testing.T) {
	srv, _ := setupTestServer(t)
	client := srv.Client()

	// Concurrent top-ups, withdrawals, balance reads, and history reads on 4123456789012346 (balance 2000).
	const pairs = 20
	var wg sync.WaitGroup
	startGate := make(chan struct{})

	for i := 0; i < pairs; i++ {
		wg.Add(4)
		go func() {
			defer wg.Done()
			<-startGate
			code, _, _ := postRawTransaction(t, client, srv.URL, `{"cardNumber":"4123456789012346","pin":"5678","type":"topup","amount":50}`)
			if code != http.StatusOK {
				t.Errorf("concurrent topup failed with code %d", code)
			}
		}()
		go func() {
			defer wg.Done()
			<-startGate
			code, _, _ := postRawTransaction(t, client, srv.URL, `{"cardNumber":"4123456789012346","pin":"5678","type":"withdraw","amount":25}`)
			if code != http.StatusOK {
				t.Errorf("concurrent withdraw failed with code %d", code)
			}
		}()
		go func() {
			defer wg.Done()
			<-startGate
			code, _, _ := getBalance(t, client, srv.URL, "4123456789012346")
			if code != http.StatusOK {
				t.Errorf("concurrent balance check failed with code %d", code)
			}
		}()
		go func() {
			defer wg.Done()
			<-startGate
			code, _, _ := getHistory(t, client, srv.URL, "4123456789012346")
			if code != http.StatusOK {
				t.Errorf("concurrent history check failed with code %d", code)
			}
		}()
	}

	close(startGate)
	wg.Wait()

	// Net balance change: +20*50 - 20*25 = +500 -> final balance must be 2500.
	balCode, balResp, _ := getBalance(t, client, srv.URL, "4123456789012346")
	if balCode != http.StatusOK || balResp.Balance.String() != "2500" {
		t.Fatalf("expected final balance 2500, got code=%d resp=%+v", balCode, balResp)
	}
}
