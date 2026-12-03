package com.paytabs.router.service;

import com.paytabs.router.client.CardProcessorClient;
import com.paytabs.router.dto.CustomerBalanceDto;
import com.paytabs.router.dto.CustomerTopUpRequest;
import com.paytabs.router.dto.ProcessorCardSummary;
import com.paytabs.router.dto.ProcessorTransactionRecord;
import com.paytabs.router.dto.TransactionRequest;
import com.paytabs.router.dto.TransactionResponse;
import com.paytabs.router.dto.TransactionViewDto;
import com.paytabs.router.dto.UserProfileDto;
import com.paytabs.router.security.AuthenticatedUser;
import com.paytabs.router.security.CardMaskingUtil;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.math.RoundingMode;
import java.util.List;

@Service
public class CustomerService {

    private final CardProcessorClient cardProcessorClient;
    private final TransactionRouterService transactionRouterService;

    public CustomerService(
            CardProcessorClient cardProcessorClient,
            TransactionRouterService transactionRouterService
    ) {
        this.cardProcessorClient = cardProcessorClient;
        this.transactionRouterService = transactionRouterService;
    }

    public CustomerBalanceDto getBalance(AuthenticatedUser user) {
        String ownCard = requireOwnCard(user);
        ProcessorCardSummary card = cardProcessorClient.getCardSummary(ownCard)
                .orElseThrow(() -> new IllegalStateException("Customer card record not found"));
        return new CustomerBalanceDto(
                card.cardHolder(),
                card.maskedCardNumber(),
                card.balance().setScale(2, RoundingMode.HALF_UP),
                card.status()
        );
    }

    public List<TransactionViewDto> getTransactions(AuthenticatedUser user) {
        String ownCard = requireOwnCard(user);
        return cardProcessorClient.getCardTransactions(ownCard).stream()
                .map(this::toMaskedView)
                .toList();
    }

    public ResponseEntity<TransactionResponse> topUp(AuthenticatedUser user, CustomerTopUpRequest request) {
        String ownCard = requireOwnCard(user);
        String maskedOwnCard = CardMaskingUtil.mask(ownCard);

        if (request.cardNumber() != null && !request.cardNumber().isBlank()) {
            String provided = request.cardNumber().trim();
            if (!provided.equals(ownCard) && !provided.equals(maskedOwnCard)) {
                throw new AccessDeniedException("You are not authorized to initiate top-ups for another customer's card");
            }
        }

        TransactionRequest routedRequest = new TransactionRequest(
                ownCard,
                request.pin(),
                "topup",
                request.amount()
        );
        return transactionRouterService.routeTransaction(routedRequest);
    }

    public UserProfileDto getProfile(AuthenticatedUser user) {
        String ownCard = requireOwnCard(user);
        String cardStatus = cardProcessorClient.getCardSummary(ownCard)
                .map(ProcessorCardSummary::status)
                .orElse("UNKNOWN");
        return new UserProfileDto(
                user.getUsername(),
                user.getFullName(),
                user.getRole(),
                CardMaskingUtil.mask(ownCard),
                cardStatus
        );
    }

    private String requireOwnCard(AuthenticatedUser user) {
        if (user == null || user.getCardNumber() == null || user.getCardNumber().isBlank()) {
            throw new AccessDeniedException("No card associated with authenticated customer");
        }
        return user.getCardNumber();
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
