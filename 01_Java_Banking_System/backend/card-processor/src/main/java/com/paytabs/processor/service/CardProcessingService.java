package com.paytabs.processor.service;

import com.paytabs.processor.dto.CardSummaryDto;
import com.paytabs.processor.dto.ProcessTransactionRequest;
import com.paytabs.processor.dto.RecordDeclinedTransactionRequest;
import com.paytabs.processor.dto.TransactionResponse;
import com.paytabs.processor.model.Card;
import com.paytabs.processor.model.CardStatus;
import com.paytabs.processor.model.TransactionRecord;
import com.paytabs.processor.model.TransactionStatus;
import com.paytabs.processor.repository.InMemoryCardRepository;
import com.paytabs.processor.repository.InMemoryTransactionRepository;
import com.paytabs.processor.security.CardMaskingUtil;
import com.paytabs.processor.security.PinHashService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Service
public class CardProcessingService {

    private static final Logger log = LoggerFactory.getLogger(CardProcessingService.class);

    private final InMemoryCardRepository cardRepository;
    private final InMemoryTransactionRepository transactionRepository;
    private final PinHashService pinHashService;

    public CardProcessingService(
            InMemoryCardRepository cardRepository,
            InMemoryTransactionRepository transactionRepository,
            PinHashService pinHashService
    ) {
        this.cardRepository = cardRepository;
        this.transactionRepository = transactionRepository;
        this.pinHashService = pinHashService;
    }

    public record ProcessingResult(HttpStatus httpStatus, TransactionResponse body) {
    }

    public ProcessingResult processTransaction(ProcessTransactionRequest request) {
        String cardNumber = request.cardNumber().trim();
        String maskedCard = CardMaskingUtil.mask(cardNumber);
        String type = request.type().trim().toLowerCase(Locale.ROOT);
        BigDecimal amount = request.amount().setScale(2, RoundingMode.HALF_UP);

        if (!"withdraw".equals(type) && !"topup".equals(type)) {
            TransactionRecord failed = recordTransaction(
                    cardNumber, type, amount, TransactionStatus.FAILED,
                    "INVALID_TYPE", "Unsupported transaction type"
            );
            log.warn("Transaction {} rejected for {}: unsupported type {}", failed.transactionId(), maskedCard, type);
            return new ProcessingResult(
                    HttpStatus.BAD_REQUEST,
                    TransactionResponse.failed("INVALID_TYPE", "Unsupported transaction type", failed.transactionId())
            );
        }

        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            TransactionRecord failed = recordTransaction(
                    cardNumber, type, amount, TransactionStatus.FAILED,
                    "INVALID_AMOUNT", "Amount must be greater than zero"
            );
            return new ProcessingResult(
                    HttpStatus.BAD_REQUEST,
                    TransactionResponse.failed("INVALID_AMOUNT", "Amount must be greater than zero", failed.transactionId())
            );
        }

        Optional<Card> optionalCard = cardRepository.findByCardNumber(cardNumber);
        if (optionalCard.isEmpty()) {
            TransactionRecord failed = recordTransaction(
                    cardNumber, type, amount, TransactionStatus.FAILED,
                    "05", "Invalid card"
            );
            log.warn("Transaction {} failed for {}: invalid card", failed.transactionId(), maskedCard);
            return new ProcessingResult(
                    HttpStatus.NOT_FOUND,
                    TransactionResponse.failed("05", "Invalid card", failed.transactionId())
            );
        }

        Object cardLock = cardRepository.getLockForCard(cardNumber);
        synchronized (cardLock) {
            Card card = optionalCard.get();

            if (card.getStatus() == CardStatus.BLOCKED) {
                TransactionRecord failed = recordTransaction(
                        cardNumber, type, amount, TransactionStatus.FAILED,
                        "CARD_BLOCKED", "Card is blocked"
                );
                log.warn("Transaction {} rejected for {}: card blocked", failed.transactionId(), maskedCard);
                return new ProcessingResult(
                        HttpStatus.FORBIDDEN,
                        TransactionResponse.failed("CARD_BLOCKED", "Card is blocked", failed.transactionId())
                );
            }

            if (!pinHashService.matches(request.pin(), card.getPinHash())) {
                TransactionRecord failed = recordTransaction(
                        cardNumber, type, amount, TransactionStatus.FAILED,
                        "06", "Invalid PIN"
                );
                log.warn("Transaction {} rejected for {}: invalid PIN", failed.transactionId(), maskedCard);
                return new ProcessingResult(
                        HttpStatus.UNAUTHORIZED,
                        TransactionResponse.failed("06", "Invalid PIN", failed.transactionId())
                );
            }

            BigDecimal currentBalance = card.getBalance().setScale(2, RoundingMode.HALF_UP);
            BigDecimal updatedBalance;

            if ("withdraw".equals(type)) {
                if (currentBalance.compareTo(amount) < 0) {
                    TransactionRecord failed = recordTransaction(
                            cardNumber, type, amount, TransactionStatus.FAILED,
                            "99", "Insufficient balance"
                    );
                    log.warn("Transaction {} rejected for {}: insufficient balance", failed.transactionId(), maskedCard);
                    return new ProcessingResult(
                            HttpStatus.UNPROCESSABLE_ENTITY,
                            TransactionResponse.failed("99", "Insufficient balance", failed.transactionId())
                    );
                }
                updatedBalance = currentBalance.subtract(amount).setScale(2, RoundingMode.HALF_UP);
            } else {
                updatedBalance = currentBalance.add(amount).setScale(2, RoundingMode.HALF_UP);
            }

            card.setBalance(updatedBalance);
            TransactionRecord success = recordTransaction(
                    cardNumber, type, amount, TransactionStatus.SUCCESS,
                    "00", "Transaction successful"
            );
            log.info("Transaction {} succeeded ({}) for {} amount={}", success.transactionId(), type, maskedCard, amount);
            return new ProcessingResult(
                    HttpStatus.OK,
                    TransactionResponse.success(updatedBalance, success.transactionId())
            );
        }
    }

    public TransactionRecord recordDeclinedTransaction(RecordDeclinedTransactionRequest request) {
        BigDecimal amount = request.amount().setScale(2, RoundingMode.HALF_UP);
        TransactionRecord record = recordTransaction(
                request.cardNumber().trim(),
                request.type().trim().toLowerCase(Locale.ROOT),
                amount,
                TransactionStatus.FAILED,
                request.responseCode(),
                request.message()
        );
        log.warn("Recorded router-declined transaction {} for {} code={}",
                record.transactionId(), CardMaskingUtil.mask(request.cardNumber()), request.responseCode());
        return record;
    }

    public Optional<CardSummaryDto> getCardSummary(String cardNumber) {
        return cardRepository.findByCardNumber(cardNumber)
                .map(card -> new CardSummaryDto(
                        card.getCardNumber(),
                        CardMaskingUtil.mask(card.getCardNumber()),
                        card.getCardHolder(),
                        card.getBalance().setScale(2, RoundingMode.HALF_UP),
                        card.getStatus()
                ));
    }

    public List<TransactionRecord> getAllTransactions() {
        return transactionRepository.findAll();
    }

    public List<TransactionRecord> getTransactionsByCardNumber(String cardNumber) {
        return transactionRepository.findByCardNumber(cardNumber);
    }

    private TransactionRecord recordTransaction(
            String cardNumber,
            String type,
            BigDecimal amount,
            TransactionStatus status,
            String responseCode,
            String message
    ) {
        String txId = "TXN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
        TransactionRecord record = new TransactionRecord(
                txId,
                cardNumber,
                type,
                amount,
                status,
                Instant.now(),
                responseCode,
                message
        );
        transactionRepository.save(record);
        return record;
    }
}
