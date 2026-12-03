# System Architecture

## Overview

The PayTabs Simplified Banking System POC is composed of **two independent Spring Boot 3.x microservices** and a **React + TypeScript SPA frontend**. There is no shared Java library or direct in-process service call between System 1 and System 2; all cross-service communication occurs strictly over HTTP/JSON.

```
┌───────────────────────────────┐
│   React + Vite + Tailwind     │
│        Port 5173              │
└───────────────┬───────────────┘
                │ HTTP / REST (JWT Bearer)
                ▼
┌───────────────────────────────┐
│   System 1: Transaction Router│
│          Port 8080            │
│  - POST /transaction          │
│  - /api/auth/*                │
│  - /api/admin/* (SUPER_ADMIN) │
│  - /api/customer/* (CUSTOMER) │
└───────────────┬───────────────┘
                │ HTTP / REST (RestClient)
                │ POST /process & /internal/*
                ▼
┌───────────────────────────────┐
│   System 2: Card Processor    │
│          Port 8081            │
│  - POST /process              │
│  - ConcurrentHashMap Cards    │
│  - Thread-safe Transaction Log│
│  - SHA-256 PIN Verification   │
└───────────────────────────────┘
```

## Service Responsibilities

### System 1: Transaction Router (`backend/transaction-router`, Port `8080`)
- **Gateway & Routing**: Exposes `POST /transaction` for direct card transaction requests and `/api/customer/topup` for authenticated customer top-ups.
- **Pre-Routing Validation**:
  - Validates required fields (`cardNumber` / `card_number`, `pin`, `type`, `amount`).
  - Rejects amounts `<= 0`, transaction types outside `withdraw` and `topup`, and non-16-digit card numbers.
  - Enforces BIN range routing: card numbers **not starting with `'4'`** are declined immediately with `CARD_RANGE_UNSUPPORTED` (`"Card range not supported"`), logged in System 2's transaction history without forwarding to `/process`, and never sent with PIN data.
- **HTTP Forwarding**: Uses Spring `RestClient` with configured connect/read timeouts to forward eligible `'4...'` card requests to System 2 (`POST http://localhost:8081/process`).
- **Resilience**: Catches connection errors, timeouts, and 5xx errors from System 2, returning HTTP `503 Service Unavailable` (`SYSTEM_UNAVAILABLE`) without leaking stack traces.
- **Authentication & RBAC**: Manages JWT issuance, server-side token revocation on logout, role enforcement (`SUPER_ADMIN` vs `CUSTOMER`), and card-ownership validation.

### System 2: Card Validation and Transaction Processing (`backend/card-processor`, Port `8081`)
- **Card & Transaction Storage**: Maintains independent in-memory `ConcurrentHashMap<String, Card>` card storage and `ConcurrentLinkedDeque<TransactionRecord>` transaction history.
- **PIN Authentication**: Hashes incoming PINs with `SHA-256` (`MessageDigest`) and compares against stored `pinHash` using constant-time `MessageDigest.isEqual`.
- **Business Rule Execution (`POST /process`)**:
  - Verifies card existence (`05` / Invalid card).
  - Acquires a **per-card synchronization lock** (`synchronized (cardLock)`) to prevent concurrent race conditions and double spending.
  - Checks card status (`ACTIVE` vs `BLOCKED` -> `CARD_BLOCKED`).
  - Validates PIN hash (`06` / Invalid PIN).
  - For `withdraw`, checks sufficient balance (`99` / Insufficient balance) before deducting.
  - For `topup`, credits the card balance.
  - Records both `SUCCESS` and `FAILED` transactions in memory without ever storing or logging plaintext PINs or hashes.
- **Internal Service Endpoints (`/internal/**`)**: Protected by `X-Internal-Service-Key` so System 1 can query card summaries, customer/admin transaction logs, and record router-level declines (`CARD_RANGE_UNSUPPORTED`).

## Request Lifecycle Walkthrough

1. **Customer Top-Up via UI**:
   - Customer logs in (`POST /api/auth/login`) and receives a JWT.
   - Customer submits Top-Up in the modal (`POST /api/customer/topup` with `amount`, `pin`, and masked card).
   - `CustomerService` derives the customer's card strictly from the JWT principal (`AuthenticatedUser`) and rejects any attempt to specify another customer's card with `403 Forbidden`.
   - `TransactionRouterService` validates fields, checks the `'4'` prefix, and invokes `CardProcessorClient.forwardTransaction(...)` over HTTP to `http://localhost:8081/process`.
   - System 2 locks the card, verifies `ACTIVE` status and SHA-256 PIN, updates the balance, records the transaction, and returns `200 OK` with the new balance.
2. **Unsupported Card Range**:
   - Caller sends `POST /transaction` with `5123456789012345`.
   - System 1 sees prefix `'5' != '4'`, declines with `400 Bad Request` (`CARD_RANGE_UNSUPPORTED`), records the failed attempt via `/internal/transactions/declined` (no PIN), and never calls `/process`.
