package com.paytabs.router.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public record AdminDashboardDto(
        long totalTransactions,
        long successfulTransactions,
        long failedTransactions,
        BigDecimal totalSuccessfulAmount,
        BigDecimal totalWithdrawAmount,
        BigDecimal totalTopupAmount,
        double successRate,
        List<TransactionViewDto> recentTransactions,
        Map<String, Long> statusBreakdown,
        Map<String, Long> typeBreakdown
) {
}
