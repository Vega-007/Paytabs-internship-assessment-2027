# Security Architecture & Controls

## 1. PIN Hashing & Protection
- **SHA-256 Hashing (`PinHashService`)**: Customer card PINs are never stored in plaintext. On startup (`DataSeeder`) and during verification (`CardProcessingService`), PINs are hashed with `java.security.MessageDigest.getInstance("SHA-256")` and compared in constant time via `MessageDigest.isEqual` to mitigate timing side-channels.
- **No PIN or Hash Exposure**:
  - `CardSummaryDto` and all transaction DTOs exclude `pinHash`.
  - Logger statements never log raw PINs, PIN hashes, or unmasked card numbers.
- **Production Advisory**: The assessment explicitly specifies SHA-256 for this POC. In a production banking environment, plain SHA-256 is insufficient for low-entropy 4-digit PINs against offline brute-force attacks; production systems should use HSM-backed PIN blocks (ANSI X9.8 / ISO 9564), unique per-card cryptographic salts, and key-stretching algorithms (Argon2id or PBKDF2-HMAC-SHA256).

## 2. Authentication & Session Security
- **Password Storage**: User passwords in `InMemoryUserRepository` are hashed with `BCryptPasswordEncoder` (`Spring Security`).
- **Stateless JWT + Server-Side Revocation**:
  - Tokens are signed with HMAC-SHA256 (`jjwt 0.12.6`) using `JWT_SECRET` when configured, or an ephemeral 256-bit key generated at startup when unset (avoiding hardcoded production secrets).
  - `POST /api/auth/logout` registers the token's `jti` in `TokenRevocationService` until expiration, ensuring logged-out tokens cannot be replayed.

## 3. Role-Based Access Control (RBAC) & Ownership
- **Backend-Enforced Authorization**:
  - `/api/admin/**` requires `ROLE_SUPER_ADMIN`.
  - `/api/customer/**` requires `ROLE_CUSTOMER`.
  - Unauthenticated requests to protected endpoints receive `401 Unauthorized`.
  - Cross-role requests receive `403 Forbidden`.
- **IDOR Prevention**:
  - `CustomerService` always resolves the target card from the authenticated `AuthenticatedUser` principal rather than URL parameters or untrusted request fields.
  - Submitting another customer's `cardNumber` to `POST /api/customer/topup` throws `AccessDeniedException` (`403 Forbidden`).

## 4. Service-to-Service & Network Controls
- **Internal Endpoint Protection**: System 2's `/internal/**` endpoints require the `X-Internal-Service-Key` header verified via constant-time `MessageDigest.isEqual`.
- **CORS**: Configured explicitly in System 1 (`SecurityConfig`) for permitted frontend origins (`http://localhost:5173`, `http://127.0.0.1:5173`, `http://localhost:3000`) and allowed headers (`Authorization`, `Content-Type`, `Accept`).
- **Safe Error Handling**: Centralized `@RestControllerAdvice` handlers return structured JSON responses without stack traces or internal exception details.

## 5. Thread-Safe Concurrency Control
- `InMemoryCardRepository` maintains per-card lock objects (`ConcurrentHashMap<String, Object>`).
- `CardProcessingService` synchronizes balance checks and mutations on the target card's lock, preventing double spending and race conditions under concurrent requests.

## 6. Card Number Masking
- `CardMaskingUtil.mask` formats 16-digit PANs as `4123 **** **** 2345` across logs, admin/customer API responses, and the React UI.
