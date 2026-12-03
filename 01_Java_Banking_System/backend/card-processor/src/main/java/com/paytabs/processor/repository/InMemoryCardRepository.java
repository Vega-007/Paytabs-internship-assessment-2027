package com.paytabs.processor.repository;

import com.paytabs.processor.model.Card;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Repository
public class InMemoryCardRepository {

    private final ConcurrentHashMap<String, Card> cards = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Object> cardLocks = new ConcurrentHashMap<>();

    public void save(Card card) {
        cards.put(card.getCardNumber(), card);
        cardLocks.computeIfAbsent(card.getCardNumber(), key -> new Object());
    }

    public Optional<Card> findByCardNumber(String cardNumber) {
        if (cardNumber == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(cards.get(cardNumber));
    }

    public Object getLockForCard(String cardNumber) {
        return cardLocks.computeIfAbsent(cardNumber, key -> new Object());
    }

    public Collection<Card> findAll() {
        return cards.values();
    }
}
