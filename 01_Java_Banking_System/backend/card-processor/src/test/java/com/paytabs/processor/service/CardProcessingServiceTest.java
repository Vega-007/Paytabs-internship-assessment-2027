package com.paytabs.processor.service;

import com.paytabs.processor.dto.ProcessTransactionRequest;
import com.paytabs.processor.model.Card;
import com.paytabs.processor.model.CardStatus;
import com.paytabs.processor.model.TransactionRecord;
import com.paytabs.processor.model.TransactionStatus;
import com.paytabs.processor.repository.InMemoryCardRepository;
import com.paytabs.processor.repository.InMemoryTransactionRepository;
import com.paytabs.processor.security.PinHashService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.*;

class CardProcessingServiceTest {

    private InMemoryCardRepository cardRepository;
    private InMemoryTransactionRepository transactionRepository;
    private PinHashService pinHashService;
    private CardProcessingService service;

    @BeforeEach
    void setUp() {
        cardRepository = new InMemoryCardRepository();
        transactionRepository = new InMemoryTransactionRepository();
        pinHashService = new PinHashService();
        service = new CardProcessingService(cardRepository, transactionRepository, pinHashService);

        cardRepository.save(new Card(
                "4123456789012345",
                "John Doe",
                pinHashService.hashPin("1234"),
                new BigDecimal("1000.00"),
                CardStatus.ACTIVE
        ));
        cardRepository.save(new Card(
                "4000123456789012",
                "Robert Brown",
                pinHashService.hashPin("4321"),
                new BigDecimal("500.00"),
                CardStatus.BLOCKED
        ));
    }

    @Test
    void successfulWithdrawalDeductsBalanceAndRecordsTransaction() {
        var result = service.processTransaction(new ProcessTransactionRequest(
                "4123456789012345", "1234", "withdraw", new BigDecimal("200.00")
        ));

        assertEquals(HttpStatus.OK, result.httpStatus());
        assertEquals("SUCCESS", result.body().status());
        assertEquals("00", result.body().respCode());
        assertEquals(new BigDecimal("800.00"), result.body().balance());
        assertEquals(1, transactionRepository.findAll().size());
        assertEquals(TransactionStatus.SUCCESS, transactionRepository.findAll().getFirst().status());
    }

    @Test
    void successfulTopUpIncreasesBalanceAndRecordsTransaction() {
        var result = service.processTransaction(new ProcessTransactionRequest(
                "4123456789012345", "1234", "topup", new BigDecimal("250.50")
        ));

        assertEquals(HttpStatus.OK, result.httpStatus());
        assertEquals("SUCCESS", result.body().status());
        assertEquals("00", result.body().respCode());
        assertEquals(new BigDecimal("1250.50"), result.body().balance());
    }

    @Test
    void invalidCardReturnsCode05AndRecordsFailedTransaction() {
        var result = service.processTransaction(new ProcessTransactionRequest(
                "4999999999999999", "1234", "withdraw", new BigDecimal("50.00")
        ));

        assertEquals(HttpStatus.NOT_FOUND, result.httpStatus());
        assertEquals("FAILED", result.body().status());
        assertEquals("05", result.body().respCode());
        assertEquals("Invalid card", result.body().message());
        assertEquals(TransactionStatus.FAILED, transactionRepository.findAll().getFirst().status());
    }

    @Test
    void invalidPinReturnsCode06AndRecordsFailedTransaction() {
        var result = service.processTransaction(new ProcessTransactionRequest(
                "4123456789012345", "9999", "withdraw", new BigDecimal("50.00")
        ));

        assertEquals(HttpStatus.UNAUTHORIZED, result.httpStatus());
        assertEquals("FAILED", result.body().status());
        assertEquals("06", result.body().respCode());
        assertEquals("Invalid PIN", result.body().message());
        assertEquals(new BigDecimal("1000.00"), cardRepository.findByCardNumber("4123456789012345").orElseThrow().getBalance());
    }

    @Test
    void blockedCardIsRejectedAndRecorded() {
        var result = service.processTransaction(new ProcessTransactionRequest(
                "4000123456789012", "4321", "withdraw", new BigDecimal("50.00")
        ));

        assertEquals(HttpStatus.FORBIDDEN, result.httpStatus());
        assertEquals("FAILED", result.body().status());
        assertEquals("CARD_BLOCKED", result.body().respCode());
        assertEquals("Card is blocked", result.body().message());
    }

    @Test
    void insufficientBalanceReturnsCode99() {
        var result = service.processTransaction(new ProcessTransactionRequest(
                "4123456789012345", "1234", "withdraw", new BigDecimal("1500.00")
        ));

        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, result.httpStatus());
        assertEquals("FAILED", result.body().status());
        assertEquals("99", result.body().respCode());
        assertEquals("Insufficient balance", result.body().message());
    }

    @Test
    void concurrentWithdrawalsPreventDoubleSpending() throws Exception {
        int threads = 10;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch readyLatch = new CountDownLatch(threads);
        CountDownLatch startLatch = new CountDownLatch(1);
        List<Callable<CardProcessingService.ProcessingResult>> tasks = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            tasks.add(() -> {
                readyLatch.countDown();
                startLatch.await();
                return service.processTransaction(new ProcessTransactionRequest(
                        "4123456789012345", "1234", "withdraw", new BigDecimal("200.00")
                ));
            });
        }

        List<Future<CardProcessingService.ProcessingResult>> futures = new ArrayList<>();
        for (Callable<CardProcessingService.ProcessingResult> task : tasks) {
            futures.add(executor.submit(task));
        }

        readyLatch.await();
        startLatch.countDown();

        int successCount = 0;
        int insufficientCount = 0;
        for (Future<CardProcessingService.ProcessingResult> future : futures) {
            var res = future.get();
            if ("SUCCESS".equals(res.body().status())) {
                successCount++;
            } else if ("99".equals(res.body().respCode())) {
                insufficientCount++;
            }
        }
        executor.shutdown();

        assertEquals(5, successCount, "Only 5 withdrawals of 200 should succeed from 1000.00 balance");
        assertEquals(5, insufficientCount, "Remaining 5 withdrawals should fail with insufficient balance");
        assertEquals(new BigDecimal("0.00"), cardRepository.findByCardNumber("4123456789012345").orElseThrow().getBalance());

        List<TransactionRecord> records = transactionRepository.findByCardNumber("4123456789012345");
        assertEquals(10, records.size());
    }
}
