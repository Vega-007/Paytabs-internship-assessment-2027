package com.paytabs.router.client;

import com.paytabs.router.dto.ProcessorCardSummary;
import com.paytabs.router.dto.ProcessorTransactionRecord;
import com.paytabs.router.dto.RecordDeclinedRequest;
import com.paytabs.router.dto.TransactionRequest;
import com.paytabs.router.dto.TransactionResponse;
import com.paytabs.router.exception.CardProcessorUnavailableException;
import com.paytabs.router.security.CardMaskingUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.List;
import java.util.Optional;

@Component
public class CardProcessorClient {

    private static final Logger log = LoggerFactory.getLogger(CardProcessorClient.class);
    private static final String INTERNAL_KEY_HEADER = "X-Internal-Service-Key";

    private final RestClient restClient;
    private final String internalServiceKey;

    public CardProcessorClient(
            RestClient cardProcessorRestClient,
            @Value("${app.internal.service-key}") String internalServiceKey
    ) {
        this.restClient = cardProcessorRestClient;
        this.internalServiceKey = internalServiceKey;
    }

    public ResponseEntity<TransactionResponse> forwardTransaction(TransactionRequest request) {
        try {
            ResponseEntity<TransactionResponse> response = restClient.post()
                    .uri("/process")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .exchange((req, res) -> {
                        HttpStatusCode statusCode = res.getStatusCode();
                        if (statusCode.is5xxServerError()) {
                            throw new CardProcessorUnavailableException(
                                    "Card processor returned error status: " + statusCode.value()
                            );
                        }
                        TransactionResponse body = res.bodyTo(TransactionResponse.class);
                        if (body == null) {
                            throw new CardProcessorUnavailableException("Empty response from card processor");
                        }
                        return ResponseEntity.status(statusCode).body(body);
                    });

            return response != null ? response : unavailableResponse();
        } catch (CardProcessorUnavailableException ex) {
            log.error("Card processor error for {}: {}", CardMaskingUtil.mask(request.cardNumber()), ex.getMessage());
            return unavailableResponse();
        } catch (RestClientException ex) {
            log.error("Failed to connect to card processor for {}: {}",
                    CardMaskingUtil.mask(request.cardNumber()), ex.getMessage());
            return unavailableResponse();
        }
    }

    public Optional<String> recordDeclinedTransaction(RecordDeclinedRequest request) {
        try {
            ProcessorTransactionRecord saved = restClient.post()
                    .uri("/internal/transactions/declined")
                    .header(INTERNAL_KEY_HEADER, internalServiceKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .body(ProcessorTransactionRecord.class);
            return Optional.ofNullable(saved).map(ProcessorTransactionRecord::transactionId);
        } catch (RestClientException ex) {
            log.warn("Could not persist router-declined transaction in System 2: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    public Optional<ProcessorCardSummary> getCardSummary(String cardNumber) {
        try {
            return restClient.get()
                    .uri("/internal/cards/{cardNumber}", cardNumber)
                    .header(INTERNAL_KEY_HEADER, internalServiceKey)
                    .exchange((req, res) -> {
                        if (res.getStatusCode() == HttpStatus.NOT_FOUND) {
                            return Optional.empty();
                        }
                        if (res.getStatusCode().isError()) {
                            throw new CardProcessorUnavailableException(
                                    "Failed to retrieve card summary: HTTP " + res.getStatusCode().value()
                            );
                        }
                        return Optional.ofNullable(res.bodyTo(ProcessorCardSummary.class));
                    });
        } catch (RestClientException ex) {
            throw new CardProcessorUnavailableException("Card processor service is currently unavailable", ex);
        }
    }

    public List<ProcessorTransactionRecord> getAllTransactions() {
        try {
            List<ProcessorTransactionRecord> records = restClient.get()
                    .uri("/internal/transactions")
                    .header(INTERNAL_KEY_HEADER, internalServiceKey)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            return records != null ? records : List.of();
        } catch (RestClientException ex) {
            throw new CardProcessorUnavailableException("Card processor service is currently unavailable", ex);
        }
    }

    public List<ProcessorTransactionRecord> getCardTransactions(String cardNumber) {
        try {
            List<ProcessorTransactionRecord> records = restClient.get()
                    .uri("/internal/transactions/card/{cardNumber}", cardNumber)
                    .header(INTERNAL_KEY_HEADER, internalServiceKey)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            return records != null ? records : List.of();
        } catch (RestClientException ex) {
            throw new CardProcessorUnavailableException("Card processor service is currently unavailable", ex);
        }
    }

    private ResponseEntity<TransactionResponse> unavailableResponse() {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(TransactionResponse.failed(
                        "SYSTEM_UNAVAILABLE",
                        "Card processor service is currently unavailable. Please try again later.",
                        null
                ));
    }
}
