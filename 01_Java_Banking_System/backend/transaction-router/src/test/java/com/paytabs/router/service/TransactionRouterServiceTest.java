package com.paytabs.router.service;

import com.paytabs.router.client.CardProcessorClient;
import com.paytabs.router.dto.RecordDeclinedRequest;
import com.paytabs.router.dto.TransactionRequest;
import com.paytabs.router.dto.TransactionResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TransactionRouterServiceTest {

    @Mock
    private CardProcessorClient cardProcessorClient;

    private TransactionRouterService routerService;

    @BeforeEach
    void setUp() {
        routerService = new TransactionRouterService(cardProcessorClient);
    }

    @Test
    void rejectsZeroAndNegativeAmountsWithoutCallingSystem2() {
        var zeroResp = routerService.routeTransaction(
                new TransactionRequest("4123456789012345", "1234", "withdraw", BigDecimal.ZERO)
        );
        assertEquals(HttpStatus.BAD_REQUEST, zeroResp.getStatusCode());
        assertEquals("FAILED", zeroResp.getBody().status());

        var negResp = routerService.routeTransaction(
                new TransactionRequest("4123456789012345", "1234", "topup", new BigDecimal("-10.00"))
        );
        assertEquals(HttpStatus.BAD_REQUEST, negResp.getStatusCode());
        assertEquals("FAILED", negResp.getBody().status());

        verifyNoInteractions(cardProcessorClient);
    }

    @Test
    void rejectsUnsupportedTransactionTypeWithoutCallingSystem2() {
        var resp = routerService.routeTransaction(
                new TransactionRequest("4123456789012345", "1234", "transfer", new BigDecimal("50.00"))
        );

        assertEquals(HttpStatus.BAD_REQUEST, resp.getStatusCode());
        assertEquals("FAILED", resp.getBody().status());
        assertEquals("INVALID_TYPE", resp.getBody().respCode());
        verifyNoInteractions(cardProcessorClient);
    }

    @Test
    void rejectsInvalidCardFormatWithoutCallingSystem2() {
        var resp = routerService.routeTransaction(
                new TransactionRequest("412345", "1234", "withdraw", new BigDecimal("50.00"))
        );

        assertEquals(HttpStatus.BAD_REQUEST, resp.getStatusCode());
        assertEquals("INVALID_CARD_FORMAT", resp.getBody().respCode());
        verifyNoInteractions(cardProcessorClient);
    }

    @Test
    void declinesUnsupportedCardRangeAndRecordsDeclineWithoutForwardingToProcess() {
        when(cardProcessorClient.recordDeclinedTransaction(any()))
                .thenReturn(Optional.of("TXN-DECL-01"));

        var resp = routerService.routeTransaction(
                new TransactionRequest("5123456789012345", "9999", "withdraw", new BigDecimal("100.00"))
        );

        assertEquals(HttpStatus.BAD_REQUEST, resp.getStatusCode());
        assertEquals("FAILED", resp.getBody().status());
        assertEquals("CARD_RANGE_UNSUPPORTED", resp.getBody().respCode());
        assertEquals("Card range not supported", resp.getBody().message());

        verify(cardProcessorClient, never()).forwardTransaction(any());
        ArgumentCaptor<RecordDeclinedRequest> captor = ArgumentCaptor.forClass(RecordDeclinedRequest.class);
        verify(cardProcessorClient).recordDeclinedTransaction(captor.capture());
        assertEquals("5123456789012345", captor.getValue().cardNumber());
        assertEquals("CARD_RANGE_UNSUPPORTED", captor.getValue().responseCode());
    }

    @Test
    void forwardsSupportedVisaCardToSystem2() {
        TransactionResponse system2Body = new TransactionResponse(
                "SUCCESS", "00", new BigDecimal("800.00"), "Transaction successful", "TXN-1234"
        );
        when(cardProcessorClient.forwardTransaction(any()))
                .thenReturn(ResponseEntity.ok(system2Body));

        var resp = routerService.routeTransaction(
                new TransactionRequest("4123456789012345", "1234", "withdraw", new BigDecimal("200"))
        );

        assertEquals(HttpStatus.OK, resp.getStatusCode());
        assertEquals("SUCCESS", resp.getBody().status());
        assertEquals("00", resp.getBody().respCode());
        assertEquals(new BigDecimal("800.00"), resp.getBody().balance());
        verify(cardProcessorClient).forwardTransaction(any());
    }
}
