package com.paytabs.processor.controller;

import com.paytabs.processor.dto.CardSummaryDto;
import com.paytabs.processor.dto.RecordDeclinedTransactionRequest;
import com.paytabs.processor.model.TransactionRecord;
import com.paytabs.processor.service.CardProcessingService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/internal")
public class InternalDataController {

    private final CardProcessingService cardProcessingService;

    public InternalDataController(CardProcessingService cardProcessingService) {
        this.cardProcessingService = cardProcessingService;
    }

    @GetMapping("/cards/{cardNumber}")
    public ResponseEntity<CardSummaryDto> getCardSummary(@PathVariable String cardNumber) {
        return cardProcessingService.getCardSummary(cardNumber)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @GetMapping("/transactions")
    public ResponseEntity<List<TransactionRecord>> getAllTransactions() {
        return ResponseEntity.ok(cardProcessingService.getAllTransactions());
    }

    @GetMapping("/transactions/card/{cardNumber}")
    public ResponseEntity<List<TransactionRecord>> getCardTransactions(@PathVariable String cardNumber) {
        return ResponseEntity.ok(cardProcessingService.getTransactionsByCardNumber(cardNumber));
    }

    @PostMapping("/transactions/declined")
    public ResponseEntity<TransactionRecord> recordDeclinedTransaction(
            @Valid @RequestBody RecordDeclinedTransactionRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(cardProcessingService.recordDeclinedTransaction(request));
    }
}
