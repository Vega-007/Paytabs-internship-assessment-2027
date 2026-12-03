package com.paytabs.router.controller;

import com.paytabs.router.dto.TransactionRequest;
import com.paytabs.router.dto.TransactionResponse;
import com.paytabs.router.service.TransactionRouterService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class TransactionController {

    private final TransactionRouterService transactionRouterService;

    public TransactionRouterService getTransactionRouterService() {
        return transactionRouterService;
    }

    public TransactionController(TransactionRouterService transactionRouterService) {
        this.transactionRouterService = transactionRouterService;
    }

    @PostMapping("/transaction")
    public ResponseEntity<TransactionResponse> routeTransaction(
            @Valid @RequestBody TransactionRequest request
    ) {
        return transactionRouterService.routeTransaction(request);
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of(
                "service", "transaction-router",
                "status", "UP"
        ));
    }
}
