# PayTabs Transaction Processing Engine (Go)

This is my Go implementation for the **PayTabs Internship Assessment – Golang 2027**. It is a standalone REST API built using only the Go standard library and in-memory maps (no database or web framework).

## What It Does
- Stores sample cards in memory using a Go `map` protected by `sync.RWMutex`.
- Hashes card PINs with SHA-256 (`crypto/sha256` + `encoding/hex`) and never logs or returns plaintext PINs.
- Processes `withdraw` and `topup` requests at `POST /api/transaction` using integer minor units (`int64`) internally to avoid float rounding issues.
- Keeps an in-memory history of both successful and failed transaction attempts with unique `TXN-` IDs (`crypto/rand`).
- Exposes balance (`GET /api/card/balance/{cardNumber}`) and transaction history (`GET /api/card/transactions/{cardNumber}`) endpoints.

## Project Structure

```text
02_Golang_Transaction_Engine/
├── cmd/server/main.go            # Starts HTTP server on :8082 with graceful shutdown
├── internal/
│   ├── api/router.go             # Routes + safe request logging (no bodies/PINs logged)
│   ├── card/                     # Card struct, minor-unit money parsing, balance service
│   ├── security/pin.go           # HashPIN, VerifyPIN, GenerateTransactionID
│   ├── storage/memory.go         # Thread-safe in-memory map store (sync.RWMutex)
│   └── transaction/              # Request validation, business logic, HTTP handlers
├── tests/integration_test.go     # End-to-end API, validation, and concurrency tests
├── go.mod
├── .gitignore
└── README.md
```

## Prerequisites
- Go 1.22 or newer (tested on Go 1.27.4)
- `curl` for manual testing

## How to Run

```bash
cd 02_Golang_Transaction_Engine
go run ./cmd/server
```

You should see:
```text
Transaction Processing Engine Started
Server listening on :8082
```

Press `Ctrl+C` to stop the server cleanly.

## Seeded Test Cards

| Card Number | Holder | PIN | Initial Balance | Status |
| :--- | :--- | :--- | :--- | :--- |
| `4123456789012345` | John Doe | `1234` | `1000` | `ACTIVE` |
| `4123456789012346` | Alice Smith | `5678` | `2000` | `ACTIVE` |
| `4123456789012347` | Bob Johnson | `4321` | `500` | `BLOCKED` |
| `4123456789012348` | Carol Williams | `9999` | `1500` | `ACTIVE` |

## API Endpoints & Example `curl` Commands

### 1. Withdraw (`POST /api/transaction`)
```bash
curl -i -X POST http://localhost:8082/api/transaction \
  -H "Content-Type: application/json" \
  -d '{"cardNumber":"4123456789012345","pin":"1234","type":"withdraw","amount":200}'
```
Response (`200 OK`):
```json
{"status":"SUCCESS","respCode":"00","balance":800,"message":"Transaction successful"}
```

### 2. Top-Up (`POST /api/transaction`)
```bash
curl -i -X POST http://localhost:8082/api/transaction \
  -H "Content-Type: application/json" \
  -d '{"cardNumber":"4123456789012345","pin":"1234","type":"topup","amount":150}'
```

### 3. Error Cases
```bash
# Invalid PIN (401)
curl -i -X POST http://localhost:8082/api/transaction \
  -H "Content-Type: application/json" \
  -d '{"cardNumber":"4123456789012345","pin":"9999","type":"withdraw","amount":50}'

# Unknown Card (404)
curl -i -X POST http://localhost:8082/api/transaction \
  -H "Content-Type: application/json" \
  -d '{"cardNumber":"4999999999999999","pin":"1234","type":"withdraw","amount":50}'

# Blocked Card (403)
curl -i -X POST http://localhost:8082/api/transaction \
  -H "Content-Type: application/json" \
  -d '{"cardNumber":"4123456789012347","pin":"4321","type":"withdraw","amount":50}'

# Insufficient Balance (422)
curl -i -X POST http://localhost:8082/api/transaction \
  -H "Content-Type: application/json" \
  -d '{"cardNumber":"4123456789012345","pin":"1234","type":"withdraw","amount":50000}'
```

### 4. Balance & Transaction History
```bash
# Get Balance
curl -i http://localhost:8082/api/card/balance/4123456789012345

# Get Transaction History
curl -i http://localhost:8082/api/card/transactions/4123456789012345
```

## Running Tests & Race Detector

```bash
# Run all unit and integration tests
go test -v ./...

# Run with Go's race detector (tests concurrent withdrawals)
go test -v -race ./...

# Format & static checks
gofmt -l .
go vet ./...
```

## Notes & Limitations
- **In-memory storage**: Data resets whenever the server restarts.
- **SHA-256 PIN hashing**: Used here because the assessment requires SHA-256. In real production systems, unsalted SHA-256 is too fast for 4-digit PINs, so something like `bcrypt`, `Argon2id`, or an HSM would be used instead.
- **Single-process locking**: `sync.RWMutex` keeps concurrent requests safe in one instance; multiple instances would need a database.
- **Plain HTTP**: Runs on HTTP (`:8082`) for local testing without TLS.
