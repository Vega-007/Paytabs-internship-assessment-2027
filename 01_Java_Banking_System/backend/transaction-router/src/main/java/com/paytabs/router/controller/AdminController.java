package com.paytabs.router.controller;

import com.paytabs.router.dto.AdminDashboardDto;
import com.paytabs.router.dto.TransactionViewDto;
import com.paytabs.router.service.AdminDashboardService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('SUPER_ADMIN')")
public class AdminController {

    private final AdminDashboardService adminDashboardService;

    public AdminController(AdminDashboardService adminDashboardService) {
        this.adminDashboardService = adminDashboardService;
    }

    @GetMapping("/transactions")
    public ResponseEntity<List<TransactionViewDto>> getTransactions(
            @RequestParam(required = false) String cardNumber,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String type
    ) {
        return ResponseEntity.ok(adminDashboardService.getTransactions(cardNumber, status, type));
    }

    @GetMapping("/dashboard")
    public ResponseEntity<AdminDashboardDto> getDashboard() {
        return ResponseEntity.ok(adminDashboardService.getDashboardSummary());
    }
}
