package com.paytabs.processor.controller;

import com.paytabs.processor.dto.ProcessTransactionRequest;
import com.paytabs.processor.dto.TransactionResponse;
import com.paytabs.processor.service.CardProcessingService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class CardProcessorController {

    private final CardProcessingService cardProcessingService;

    public CardProcessorController(CardProcessingService cardProcessingService) {
        this.cardProcessingService = cardProcessingService;
    }

    @PostMapping("/process")
    public ResponseEntity<TransactionResponse> processTransaction(
            @Valid @RequestBody ProcessTransactionRequest request
    ) {
        CardProcessingService.ProcessingResult result = cardProcessingService.processTransaction(request);
        return ResponseEntity.status(result.httpStatus()).body(result.body());
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of(
                "service", "card-processor",
                "status", "UP"
        ));
    }
}
