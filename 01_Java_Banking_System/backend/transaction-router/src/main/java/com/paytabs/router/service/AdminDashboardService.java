package com.paytabs.router.service;

import com.paytabs.router.client.CardProcessorClient;
import com.paytabs.router.dto.AdminDashboardDto;
import com.paytabs.router.dto.ProcessorTransactionRecord;
import com.paytabs.router.dto.TransactionViewDto;
import com.paytabs.router.security.CardMaskingUtil;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class AdminDashboardService {

    private final CardProcessorClient cardProcessorClient;

    public AdminDashboardService(CardProcessorClient cardProcessorClient) {
        this.cardProcessorClient = cardProcessorClient;
    }

    public List<TransactionViewDto> getTransactions(String cardNumberQuery, String statusFilter, String typeFilter) {
        List<ProcessorTransactionRecord> all = cardProcessorClient.getAllTransactions();

        String normalizedCardQuery = cardNumberQuery != null ? cardNumberQuery.trim().replaceAll("\\s+", "") : "";
        String normalizedStatus = statusFilter != null ? statusFilter.trim().toUpperCase(Locale.ROOT) : "";
        String normalizedType = typeFilter != null ? typeFilter.trim().toLowerCase(Locale.ROOT) : "";

        return all.stream()
                .filter(tx -> normalizedCardQuery.isEmpty()
                        || tx.cardNumber().contains(normalizedCardQuery)
                        || CardMaskingUtil.mask(tx.cardNumber()).replaceAll("\\s+", "").contains(normalizedCardQuery))
                .filter(tx -> normalizedStatus.isEmpty() || "ALL".equals(normalizedStatus)
                        || tx.status().equalsIgnoreCase(normalizedStatus))
                .filter(tx -> normalizedType.isEmpty() || "all".equals(normalizedType)
                        || tx.type().equalsIgnoreCase(normalizedType))
                .map(this::toMaskedView)
                .toList();
    }

    public AdminDashboardDto getDashboardSummary() {
        List<ProcessorTransactionRecord> all = cardProcessorClient.getAllTransactions();

        long total = all.size();
        long successful = all.stream().filter(tx -> "SUCCESS".equalsIgnoreCase(tx.status())).count();
        long failed = total - successful;

        BigDecimal totalSuccessfulAmount = all.stream()
                .filter(tx -> "SUCCESS".equalsIgnoreCase(tx.status()))
                .map(ProcessorTransactionRecord::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal totalWithdrawAmount = all.stream()
                .filter(tx -> "SUCCESS".equalsIgnoreCase(tx.status()) && "withdraw".equalsIgnoreCase(tx.type()))
                .map(ProcessorTransactionRecord::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal totalTopupAmount = all.stream()
                .filter(tx -> "SUCCESS".equalsIgnoreCase(tx.status()) && "topup".equalsIgnoreCase(tx.type()))
                .map(ProcessorTransactionRecord::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        double successRate = total == 0 ? 0.0 : Math.round(((double) successful / total) * 1000.0) / 10.0;

        long withdrawCount = all.stream().filter(tx -> "withdraw".equalsIgnoreCase(tx.type())).count();
        long topupCount = all.stream().filter(tx -> "topup".equalsIgnoreCase(tx.type())).count();

        Map<String, Long> statusBreakdown = new LinkedHashMap<>();
        statusBreakdown.put("SUCCESS", successful);
        statusBreakdown.put("FAILED", failed);

        Map<String, Long> typeBreakdown = new LinkedHashMap<>();
        typeBreakdown.put("withdraw", withdrawCount);
        typeBreakdown.put("topup", topupCount);

        List<TransactionViewDto> recent = all.stream()
                .limit(6)
                .map(this::toMaskedView)
                .toList();

        return new AdminDashboardDto(
                total,
                successful,
                failed,
                totalSuccessfulAmount,
                totalWithdrawAmount,
                totalTopupAmount,
                successRate,
                recent,
                statusBreakdown,
                typeBreakdown
        );
    }

    private TransactionViewDto toMaskedView(ProcessorTransactionRecord tx) {
        String masked = CardMaskingUtil.mask(tx.cardNumber());
        return new TransactionViewDto(
                tx.transactionId(),
                masked,
                masked,
                tx.type(),
                tx.amount().setScale(2, RoundingMode.HALF_UP),
                tx.status(),
                tx.timestamp(),
                tx.responseCode(),
                tx.message()
        );
    }
}
