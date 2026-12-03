package card

// Repository defines read operations for card lookup.
type Repository interface {
	GetCard(cardNumber string) (Card, bool)
}

// Service provides card-level business queries.
type Service struct {
	repo Repository
}

// NewService creates a new card Service backed by the given Repository.
func NewService(repo Repository) *Service {
	return &Service{repo: repo}
}

// GetBalance validates the card number format, fetches the card from storage,
// and returns its public balance summary without exposing PIN metadata.
func (s *Service) GetBalance(cardNumber string) (BalanceResponse, error) {
	if !IsValidCardNumberFormat(cardNumber) {
		return BalanceResponse{}, ErrInvalidCard
	}

	c, ok := s.repo.GetCard(cardNumber)
	if !ok {
		return BalanceResponse{}, ErrInvalidCard
	}

	return BalanceResponse{
		CardNumber: c.CardNumber,
		Balance:    FormatMinorAsJSON(c.BalanceMinor),
		Status:     c.Status,
	}, nil
}
