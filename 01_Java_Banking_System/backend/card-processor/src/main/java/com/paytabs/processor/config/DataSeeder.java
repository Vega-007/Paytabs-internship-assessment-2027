package com.paytabs.processor.config;

import com.paytabs.processor.model.Card;
import com.paytabs.processor.model.CardStatus;
import com.paytabs.processor.model.TransactionRecord;
import com.paytabs.processor.model.TransactionStatus;
import com.paytabs.processor.repository.InMemoryCardRepository;
import com.paytabs.processor.repository.InMemoryTransactionRepository;
import com.paytabs.processor.security.PinHashService;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Component
public class DataSeeder {

    private final InMemoryCardRepository cardRepository;
    private final InMemoryTransactionRepository transactionRepository;
    private final PinHashService pinHashService;

    public DataSeeder(
            InMemoryCardRepository cardRepository,
            InMemoryTransactionRepository transactionRepository,
            PinHashService pinHashService
    ) {
        this.cardRepository = cardRepository;
        this.transactionRepository = transactionRepository;
        this.pinHashService = pinHashService;
    }

    @PostConstruct
    public void seedData() {
        cardRepository.save(new Card(
                "4123456789012345",
                "John Doe",
                pinHashService.hashPin("1234"),
                new BigDecimal("1000.00"),
                CardStatus.ACTIVE
        ));

        cardRepository.save(new Card(
                "4987654321098765",
                "Jane Smith",
                pinHashService.hashPin("5678"),
                new BigDecimal("2500.00"),
                CardStatus.ACTIVE
        ));

        cardRepository.save(new Card(
                "4000123456789012",
                "Robert Brown",
                pinHashService.hashPin("4321"),
                new BigDecimal("500.00"),
                CardStatus.BLOCKED
        ));

        // Seeded with unsupported BIN range ('5') to demonstrate System 1 range rejection
        cardRepository.save(new Card(
                "5123456789012345",
                "Mastercard Test",
                pinHashService.hashPin("9999"),
                new BigDecimal("750.00"),
                CardStatus.ACTIVE
        ));

        Instant now = Instant.now();
        transactionRepository.save(new TransactionRecord(
                "TXN-SEED-0001",
                "4123456789012345",
                "topup",
                new BigDecimal("1200.00"),
                TransactionStatus.SUCCESS,
                now.minus(3, ChronoUnit.DAYS),
                "00",
                "Transaction successful"
        ));
        transactionRepository.save(new TransactionRecord(
                "TXN-SEED-0002",
                "4987654321098765",
                "topup",
                new BigDecimal("2500.00"),
                TransactionStatus.SUCCESS,
                now.minus(2, ChronoUnit.DAYS),
                "00",
                "Transaction successful"
        ));
        transactionRepository.save(new TransactionRecord(
                "TXN-SEED-0003",
                "4123456789012345",
                "withdraw",
                new BigDecimal("200.00"),
                TransactionStatus.SUCCESS,
                now.minus(1, ChronoUnit.DAYS),
                "00",
                "Transaction successful"
        ));
        transactionRepository.save(new TransactionRecord(
                "TXN-SEED-0004",
                "4000123456789012",
                "withdraw",
                new BigDecimal("100.00"),
                TransactionStatus.FAILED,
                now.minus(6, ChronoUnit.HOURS),
                "CARD_BLOCKED",
                "Card is blocked"
        ));
    }
}
