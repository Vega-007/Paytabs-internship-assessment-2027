# PayTabs Simplified Banking System — Full-Stack POC

A complete, modular Simplified Banking System Proof of Concept (POC) built for the **PayTabs Internship Java Assessment 2027**. It demonstrates two independent, HTTP-interconnected Spring Boot 3 microservices, SHA-256 PIN verification, thread-safe in-memory ledger processing, Spring Security JWT role-based access control, and a React + TypeScript fintech dashboard.

---

## 1. Project Overview

This POC models a real-world card payment routing and processing split:
- **System 1 (`transaction-router`, Port `8080`)**: Public API gateway, authentication/RBAC layer, initial request validator, BIN range router (supporting Visa `'4...'` cards), and HTTP client to System 2.
- **System 2 (`card-processor`, Port `8081`)**: Independent card validation, SHA-256 PIN verification, per-card synchronized balance processor, and in-memory transaction ledger.
- **Frontend (`frontend`, Port `5173`)**: React + TypeScript + Vite + Tailwind CSS banking portal connected directly to live REST endpoints.

---

## 2. Features

- **Two Independent Backend Services**: Communicate strictly over HTTP (`RestClient`) with graceful `503 Service Unavailable` handling when System 2 is unreachable.
- **Card Range Routing**: Cards starting with `'4'` route to System 2; non-`'4'` cards are declined at System 1 with `CARD_RANGE_UNSUPPORTED` (`"Card range not supported"`).
- **Thread-Safe Transaction Processing**: Per-card locking prevents double spending and race conditions under concurrent withdrawals.
- **SHA-256 PIN Hashing**: PINs are hashed with `MessageDigest` (`SHA-256`) and compared in constant time; plaintext PINs and hashes are never logged or exposed in API responses.
- **Complete Transaction Audit Trail**: Both `SUCCESS` and `FAILED` transactions (invalid card, invalid PIN, insufficient balance, blocked card, unsupported card range) are recorded in memory.
- **Role-Based Access Control (RBAC)**:
  - **Super Admin**: System-wide transaction monitoring dashboard, totals, success rates, search by card number, filter by status/type, and transaction detail inspection.
  - **Customer**: Own masked card balance, own transaction history, profile view, and two-step confirmed Top-Up flow routed through System 1 -> System 2. Strictly prevented from accessing other customers' data or admin APIs.

---

## 3. Technology Stack

| Layer | Technologies |
|---|---|
| **Backend** | Java 21, Spring Boot 3.4.3, Spring Web, Spring Security, Spring Validation, JJWT 0.12.6, Maven, JUnit 5, Mockito |
| **Frontend** | React 19, Vite 6, TypeScript 5, Tailwind CSS 3, Axios, Lucide React, React Router |
| **Storage** | In-memory Java collections (`ConcurrentHashMap`, `ConcurrentLinkedDeque`) — no external database |

---

## 4. Architecture Explanation

See [docs/architecture.md](docs/architecture.md) for full architecture diagrams and request lifecycle flows.

```text
React Frontend (5173) ──[HTTP + JWT]──▶ System 1: Transaction Router (8080) ──[HTTP RestClient]──▶ System 2: Card Processor (8081)
```

---

## 5. System 1 & System 2 Responsibilities

### System 1 — Transaction Router (`backend/transaction-router`, Port `8080`)
- Exposes `POST /transaction` (supports `cardNumber` / `card_number`, `pin`, `type`, `amount`).
- Validates non-empty fields, `amount > 0`, `type` in `{"withdraw", "topup"}`, and 16-digit numeric card format.
- Declines non-`'4'` cards with `CARD_RANGE_UNSUPPORTED` without invoking `/process`, and records the declined attempt in System 2's ledger (without PIN).
- Forwards valid requests over HTTP (`java.net.http.HttpClient` via Spring `RestClient`) to `http://localhost:8081/process`.
- Hosts `/api/auth/*`, `/api/admin/*`, and `/api/customer/*` with JWT authentication and server-side token revocation.

### System 2 — Card Processor (`backend/card-processor`, Port `8081`)
- Exposes `POST /process` and internal service-key-protected `/internal/**` endpoints.
- Maintains seed cards and transaction history in thread-safe in-memory repositories.
- Synchronizes per-card operations, checks `ACTIVE` vs `BLOCKED` status, verifies `SHA-256` PIN hashes, validates balance for `withdraw`, updates balances safely, and logs every `SUCCESS` and `FAILED` transaction.

---

## 6. Prerequisites

- **Java Development Kit**: Java 21 (`openjdk@21`)
- **Build Tool**: Apache Maven 3.9+
- **Node.js & npm**: Node.js 20+ (tested on Node v22.13.0, npm 11.1.0)

Verify tools:
```bash
java -version
mvn -version
node -v
npm -v
```

---

## 7. Installation Instructions

```bash
git clone <your-repository-url>
cd Paytabs_Project-1_Banking_System
```

---

## 8. Backend Setup

Build and verify both independent Maven services:

```bash
# Terminal 1: Verify System 2 (Card Processor)
cd backend/card-processor
mvn clean test-compile

# Terminal 2: Verify System 1 (Transaction Router)
cd backend/transaction-router
mvn clean test-compile
```

---

## 9. Frontend Setup

```bash
cd frontend
npm install
```

Optional environment variable (defaults to `http://localhost:8080`):
```bash
export VITE_API_BASE_URL=http://localhost:8080
```

---

## 10. How to Run All Three Applications

Start each application in its own terminal (start System 2 first, then System 1, then the Frontend):

**Terminal 1 — System 2: Card Processor (`http://localhost:8081`)**
```bash
cd backend/card-processor
mvn spring-boot:run
```

**Terminal 2 — System 1: Transaction Router (`http://localhost:8080`)**
```bash
cd backend/transaction-router
mvn spring-boot:run
```

**Terminal 3 — React Frontend (`http://localhost:5173`)**
```bash
cd frontend
npm run dev
```

Open **http://localhost:5173** in your browser.

---

## 11. Sample Login Credentials & Seed Cards

### Application Login Accounts (Demo Only)

| Role | Email / Username | Password | Linked Card | Initial Balance | Card Status | Card PIN |
|---|---|---|---|---|---|---|
| **SUPER_ADMIN** | `admin@paytabs.com` | `Admin@123` | N/A | N/A | N/A | N/A |
| **CUSTOMER** | `john.doe@paytabs.com` | `Customer@123` | `4123456789012345` | `$1,000.00` | `ACTIVE` | `1234` |
| **CUSTOMER** | `jane.smith@paytabs.com` | `Customer@123` | `4987654321098765` | `$2,500.00` | `ACTIVE` | `5678` |
| **CUSTOMER** | `robert.brown@paytabs.com` | `Customer@123` | `4000123456789012` | `$500.00` | `BLOCKED` | `4321` |

### Additional Seed Card for Router Testing
- **Card Number**: `5123456789012345` (`Mastercard Test`, PIN `9999`, `$750.00`, `ACTIVE`) — declined at System 1 because it does not start with `'4'`.

---

## 12. API Documentation

Full endpoint specifications and response schemas are available in [docs/api-documentation.md](docs/api-documentation.md).

---

## 13. cURL Examples

### Successful Withdrawal (System 1 -> System 2)
```bash
curl -X POST http://localhost:8080/transaction \
  -H "Content-Type: application/json" \
  -d '{"cardNumber":"4123456789012345","pin":"1234","type":"withdraw","amount":200}'
```
Response (`200 OK`):
```json
{
  "status": "SUCCESS",
  "respCode": "00",
  "balance": 800.00,
  "message": "Transaction successful",
  "transactionId": "TXN-..."
}
```

### Successful Top-Up
```bash
curl -X POST http://localhost:8080/transaction \
  -H "Content-Type: application/json" \
  -d '{"cardNumber":"4123456789012345","pin":"1234","type":"topup","amount":150}'
```

### Unsupported Card Range (Declined by System 1)
```bash
curl -X POST http://localhost:8080/transaction \
  -H "Content-Type: application/json" \
  -d '{"cardNumber":"5123456789012345","pin":"9999","type":"withdraw","amount":50}'
```
Response (`400 Bad Request`):
```json
{
  "status": "FAILED",
  "respCode": "CARD_RANGE_UNSUPPORTED",
  "message": "Card range not supported",
  "transactionId": "TXN-..."
}
```

### Invalid PIN (`06`)
```bash
curl -X POST http://localhost:8080/transaction \
  -H "Content-Type: application/json" \
  -d '{"cardNumber":"4123456789012345","pin":"9999","type":"withdraw","amount":50}'
```

### Insufficient Balance (`99`)
```bash
curl -X POST http://localhost:8080/transaction \
  -H "Content-Type: application/json" \
  -d '{"cardNumber":"4123456789012345","pin":"1234","type":"withdraw","amount":5000}'
```

### Blocked Card (`CARD_BLOCKED`)
```bash
curl -X POST http://localhost:8080/transaction \
  -H "Content-Type: application/json" \
  -d '{"cardNumber":"4000123456789012","pin":"4321","type":"withdraw","amount":50}'
```

### Customer Login + Authenticated Top-Up
```bash
TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"john.doe@paytabs.com","password":"Customer@123"}' | python3 -c "import sys,json; print(json.load(sys.stdin)['token'])")

curl -X GET http://localhost:8080/api/customer/balance \
  -H "Authorization: Bearer $TOKEN"

curl -X POST http://localhost:8080/api/customer/topup \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"amount":100,"pin":"1234"}'
```

### Super Admin Dashboard Query
```bash
ADMIN_TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"admin@paytabs.com","password":"Admin@123"}' | python3 -c "import sys,json; print(json.load(sys.stdin)['token'])")

curl -X GET "http://localhost:8080/api/admin/transactions?status=FAILED" \
  -H "Authorization: Bearer $ADMIN_TOKEN"
```

---

## 14. Test Execution Commands

```bash
# Run System 2 unit, concurrency, and controller tests
cd backend/card-processor && mvn test

# Run System 1 unit, HTTP integration, and RBAC security tests
cd backend/transaction-router && mvn test

# Build and type-check Frontend
cd frontend && npm run build
```

Saved test outputs are stored in `test-results/`.

---

## 15. Sample Transaction Scenarios

| Scenario | Card Number | PIN | Type | Amount | Expected `respCode` | Expected `status` |
|---|---|---|---|---|---|---|
| Valid Withdrawal | `4123456789012345` | `1234` | `withdraw` | `200.00` | `00` | `SUCCESS` |
| Valid Top-Up | `4123456789012345` | `1234` | `topup` | `100.00` | `00` | `SUCCESS` |
| Invalid Card | `4999999999999999` | `1234` | `withdraw` | `50.00` | `05` | `FAILED` |
| Invalid PIN | `4123456789012345` | `9999` | `withdraw` | `50.00` | `06` | `FAILED` |
| Insufficient Balance | `4123456789012345` | `1234` | `withdraw` | `5000.00` | `99` | `FAILED` |
| Blocked Card | `4000123456789012` | `4321` | `withdraw` | `50.00` | `CARD_BLOCKED` | `FAILED` |
| Unsupported Range | `5123456789012345` | `9999` | `withdraw` | `50.00` | `CARD_RANGE_UNSUPPORTED` | `FAILED` |

---

## 16. Security Implementation

See [docs/security.md](docs/security.md) for complete security details:
- SHA-256 PIN hashing with `MessageDigest` + constant-time `MessageDigest.isEqual` comparison.
- Zero plaintext PIN or hash persistence/logging/API exposure.
- BCrypt password hashing + stateless HMAC-SHA256 JWT authentication + server-side logout revocation.
- Strict backend RBAC (`/api/admin/**` -> `SUPER_ADMIN`, `/api/customer/**` -> `CUSTOMER`) and IDOR ownership verification.
- Masked card numbers (`4123 **** **** 2345`) in logs, APIs, and UI.

---

## 17. Known Limitations

- **In-Memory Persistence**: Data resets on service restart by assessment design (no external database).
- **Single-Instance Token Revocation**: The JWT revocation map and rate/state stores are per-instance in memory; horizontal scaling would require a shared store such as Redis.
- **POC PIN Hashing**: Plain SHA-256 is implemented per assessment specification; production payment environments require salted key-stretching (Argon2id/PBKDF2) or HSM-managed PIN blocks.
- **Environment Secrets**: `JWT_SECRET` and `INTERNAL_SERVICE_KEY` should be injected via environment variables in production deployments rather than relying on dev defaults/ephemeral startup keys.
