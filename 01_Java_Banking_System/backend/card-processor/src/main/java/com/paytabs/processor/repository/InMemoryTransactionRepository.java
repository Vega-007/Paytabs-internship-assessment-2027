package com.paytabs.processor.repository;

import com.paytabs.processor.model.TransactionRecord;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.concurrent.ConcurrentLinkedDeque;

@Repository
public class InMemoryTransactionRepository {

    private final ConcurrentLinkedDeque<TransactionRecord> transactions = new ConcurrentLinkedDeque<>();

    public void save(TransactionRecord record) {
        transactions.addFirst(record);
    }

    public List<TransactionRecord> findAll() {
        return List.copyOf(transactions);
    }

    public List<TransactionRecord> findByCardNumber(String cardNumber) {
        if (cardNumber == null) {
            return List.of();
        }
        return transactions.stream()
                .filter(tx -> cardNumber.equals(tx.cardNumber()))
                .toList();
    }
}
