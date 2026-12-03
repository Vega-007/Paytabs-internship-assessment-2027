# API Documentation

## Base URLs

- **System 1 (Transaction Router & Application API)**: `http://localhost:8080`
- **System 2 (Card Processor)**: `http://localhost:8081`

---

## 1. System 1 — Transaction Router

### `POST /transaction`
Validates and routes card transactions to System 2 over HTTP.

**Request Body:**
```json
{
  "cardNumber": "4123456789012345",
  "pin": "1234",
  "type": "withdraw",
  "amount": 200
}
```

**Success (`200 OK`):**
```json
{
  "status": "SUCCESS",
  "respCode": "00",
  "balance": 800.00,
  "message": "Transaction successful",
  "transactionId": "TXN-A1B2C3D4"
}
```

**Declined Responses:**

| Scenario | HTTP Status | `respCode` | `message` |
|---|---|---|---|
| Invalid card | `404 Not Found` | `05` | `Invalid card` |
| Invalid PIN | `401 Unauthorized` | `06` | `Invalid PIN` |
| Insufficient balance | `422 Unprocessable Entity` | `99` | `Insufficient balance` |
| Blocked card | `403 Forbidden` | `CARD_BLOCKED` | `Card is blocked` |
| Non-`4` card range | `400 Bad Request` | `CARD_RANGE_UNSUPPORTED` | `Card range not supported` |
| Validation error | `400 Bad Request` | `VALIDATION_ERROR` / `INVALID_AMOUNT` / `INVALID_TYPE` / `INVALID_CARD_FORMAT` | Descriptive message |
| System 2 down | `503 Service Unavailable` | `SYSTEM_UNAVAILABLE` | `Card processor service is currently unavailable. Please try again later.` |

---

## 2. System 2 — Card Processor

### `POST /process`
Receives forwarded requests from System 1, performs SHA-256 PIN verification, synchronizes per-card balance updates, and records transactions.

**Request Body:**
```json
{
  "cardNumber": "4123456789012345",
  "pin": "1234",
  "type": "topup",
  "amount": 150.00
}
```

### Internal Endpoints (`/internal/**`)
Require header `X-Internal-Service-Key: <configured-key>`:
- `GET /internal/cards/{cardNumber}`
- `GET /internal/transactions`
- `GET /internal/transactions/card/{cardNumber}`
- `POST /internal/transactions/declined`

---

## 3. Authentication Endpoints (System 1)

### `POST /api/auth/login`
**Request:**
```json
{
  "username": "john.doe@paytabs.com",
  "password": "Customer@123"
}
```
**Response (`200 OK`):**
```json
{
  "token": "<jwt>",
  "tokenType": "Bearer",
  "expiresInSeconds": 3600,
  "user": {
    "username": "john.doe@paytabs.com",
    "fullName": "John Doe",
    "role": "CUSTOMER",
    "maskedCardNumber": "4123 **** **** 2345",
    "cardStatus": "ACTIVE"
  }
}
```

### `GET /api/auth/me`
Requires `Authorization: Bearer <jwt>`. Returns the current `UserProfileDto`.

### `POST /api/auth/logout`
Requires `Authorization: Bearer <jwt>`. Revokes the JWT `jti` on the server immediately.

---

## 4. Super Admin Endpoints (`ROLE_SUPER_ADMIN`)

Requires `Authorization: Bearer <admin-jwt>`. Customer tokens receive `403 Forbidden`.

### `GET /api/admin/dashboard`
Returns aggregate counts, successful amount totals, withdraw/topup totals, success rate, status/type breakdowns, and the 6 most recent masked transactions.

### `GET /api/admin/transactions`
Optional query parameters:
- `cardNumber`: filter by full/partial card number (server-side match; masked in response)
- `status`: `SUCCESS` or `FAILED`
- `type`: `withdraw` or `topup`

---

## 5. Customer Endpoints (`ROLE_CUSTOMER`)

Requires `Authorization: Bearer <customer-jwt>`. Ownership is enforced strictly from the authenticated JWT principal.

- `GET /api/customer/balance`: Returns cardholder name, masked card number, current balance, and card status.
- `GET /api/customer/transactions`: Returns only the authenticated customer's transaction history.
- `GET /api/customer/profile`: Returns customer profile and masked card details.
- `POST /api/customer/topup`: Accepts `{ "amount": 100.00, "pin": "1234" }`. Rejects any attempt to specify another customer's card with `403 Forbidden`, and routes valid requests through System 1 -> HTTP -> System 2.
