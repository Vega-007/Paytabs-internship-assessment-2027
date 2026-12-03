package com.paytabs.router.controller;

import com.paytabs.router.dto.CustomerBalanceDto;
import com.paytabs.router.dto.CustomerTopUpRequest;
import com.paytabs.router.dto.TransactionResponse;
import com.paytabs.router.dto.TransactionViewDto;
import com.paytabs.router.dto.UserProfileDto;
import com.paytabs.router.security.AuthenticatedUser;
import com.paytabs.router.service.CustomerService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/customer")
@PreAuthorize("hasRole('CUSTOMER')")
public class CustomerController {

    private final CustomerService customerService;

    public CustomerController(CustomerService customerService) {
        this.customerService = customerService;
    }

    @GetMapping("/balance")
    public ResponseEntity<CustomerBalanceDto> getBalance(@AuthenticationPrincipal AuthenticatedUser user) {
        return ResponseEntity.ok(customerService.getBalance(user));
    }

    @GetMapping("/transactions")
    public ResponseEntity<List<TransactionViewDto>> getTransactions(@AuthenticationPrincipal AuthenticatedUser user) {
        return ResponseEntity.ok(customerService.getTransactions(user));
    }

    @PostMapping("/topup")
    public ResponseEntity<TransactionResponse> topUp(
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody CustomerTopUpRequest request
    ) {
        return customerService.topUp(user, request);
    }

    @GetMapping("/profile")
    public ResponseEntity<UserProfileDto> getProfile(@AuthenticationPrincipal AuthenticatedUser user) {
        return ResponseEntity.ok(customerService.getProfile(user));
    }
}
