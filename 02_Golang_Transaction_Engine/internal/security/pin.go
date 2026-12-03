package security

import (
	"crypto/rand"
	"crypto/sha256"
	"crypto/subtle"
	"encoding/hex"
	"fmt"
	"strings"
)

// HashPIN hashes a plaintext PIN using SHA-256 and returns the lowercase
// hexadecimal digest.
//
// Security limitation: Unsalted SHA-256 is fast to brute-force for low-entropy
// inputs such as 4-digit PINs and is susceptible to rainbow-table attacks.
// Production payment systems should use a salted, memory-hard KDF (e.g., Argon2id
// or bcrypt) or HSM-backed PIN verification. SHA-256 is used here per assessment
// specification.
func HashPIN(pin string) string {
	sum := sha256.Sum256([]byte(pin))
	return hex.EncodeToString(sum[:])
}

// VerifyPIN hashes an incoming plaintext PIN and performs a constant-time
// comparison against the stored SHA-256 hex digest.
func VerifyPIN(pin string, storedHash string) bool {
	if pin == "" || storedHash == "" {
		return false
	}

	incomingHash := HashPIN(pin)
	normalizedStored := strings.ToLower(storedHash)

	return subtle.ConstantTimeCompare([]byte(incomingHash), []byte(normalizedStored)) == 1
}

// GenerateTransactionID generates a cryptographically random transaction
// identifier formatted as "TXN-<32 hex chars>" using 16 random bytes.
func GenerateTransactionID() (string, error) {
	buf := make([]byte, 16)
	if _, err := rand.Read(buf); err != nil {
		return "", fmt.Errorf("generate random transaction id: %w", err)
	}
	return "TXN-" + strings.ToUpper(hex.EncodeToString(buf)), nil
}
