package com.paytabs.router.service;

import com.paytabs.router.client.CardProcessorClient;
import com.paytabs.router.dto.RecordDeclinedRequest;
import com.paytabs.router.dto.TransactionRequest;
import com.paytabs.router.dto.TransactionResponse;
import com.paytabs.router.security.CardMaskingUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import java.util.regex.Pattern;

@Service
public class TransactionRouterService {

    private static final Logger log = LoggerFactory.getLogger(TransactionRouterService.class);
    private static final Pattern CARD_NUMBER_PATTERN = Pattern.compile("^\\d{16}$");

    private final CardProcessorClient cardProcessorClient;

    public TransactionRouterService(CardProcessorClient cardProcessorClient) {
        this.cardProcessorClient = cardProcessorClient;
    }

    public ResponseEntity<TransactionResponse> routeTransaction(TransactionRequest request) {
        String cardNumber = request.cardNumber() != null ? request.cardNumber().trim() : "";
        String maskedCard = CardMaskingUtil.mask(cardNumber);
        String type = request.type() != null ? request.type().trim().toLowerCase(Locale.ROOT) : "";
        BigDecimal amount = request.amount();

        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            return ResponseEntity.badRequest().body(
                    TransactionResponse.failed("INVALID_AMOUNT", "Amount must be greater than zero", null)
            );
        }

        if (!"withdraw".equals(type) && !"topup".equals(type)) {
            return ResponseEntity.badRequest().body(
                    TransactionResponse.failed("INVALID_TYPE", "Transaction type must be 'withdraw' or 'topup'", null)
            );
        }

        if (!CARD_NUMBER_PATTERN.matcher(cardNumber).matches()) {
            log.warn("Rejected transaction with invalid card format: {}", maskedCard);
            return ResponseEntity.badRequest().body(
                    TransactionResponse.failed("INVALID_CARD_FORMAT", "Card number must be a valid 16-digit numeric value", null)
            );
        }

        if (!cardNumber.startsWith("4")) {
            log.warn("Declined unsupported card range for {}", maskedCard);
            String txId = cardProcessorClient.recordDeclinedTransaction(new RecordDeclinedRequest(
                    cardNumber,
                    type,
                    amount.setScale(2, RoundingMode.HALF_UP),
                    "CARD_RANGE_UNSUPPORTED",
                    "Card range not supported"
            )).orElse(null);
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
                    TransactionResponse.failed("CARD_RANGE_UNSUPPORTED", "Card range not supported", txId)
            );
        }

        TransactionRequest normalized = new TransactionRequest(
                cardNumber,
                request.pin(),
                type,
                amount.setScale(2, RoundingMode.HALF_UP)
        );
        log.info("Routing {} transaction for {} amount={} to System 2", type, maskedCard, normalized.amount());
        return cardProcessorClient.forwardTransaction(normalized);
    }
}
