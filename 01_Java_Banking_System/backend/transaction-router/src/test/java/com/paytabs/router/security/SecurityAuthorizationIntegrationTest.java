package com.paytabs.router.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.paytabs.router.client.CardProcessorClient;
import com.paytabs.router.dto.ProcessorCardSummary;
import com.paytabs.router.dto.ProcessorTransactionRecord;
import com.paytabs.router.dto.TransactionResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class SecurityAuthorizationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private CardProcessorClient cardProcessorClient;

    @BeforeEach
    void setupProcessorStubs() {
        ProcessorTransactionRecord johnTx = new ProcessorTransactionRecord(
                "TXN-JOHN-01", "4123456789012345", "topup", new BigDecimal("500.00"),
                "SUCCESS", Instant.now(), "00", "Transaction successful"
        );
        ProcessorTransactionRecord janeTx = new ProcessorTransactionRecord(
                "TXN-JANE-01", "4987654321098765", "withdraw", new BigDecimal("200.00"),
                "FAILED", Instant.now(), "06", "Invalid PIN"
        );

        when(cardProcessorClient.getAllTransactions()).thenReturn(List.of(johnTx, janeTx));
        when(cardProcessorClient.getCardTransactions("4123456789012345")).thenReturn(List.of(johnTx));
        when(cardProcessorClient.getCardSummary("4123456789012345")).thenReturn(Optional.of(
                new ProcessorCardSummary("4123456789012345", "4123 **** **** 2345", "John Doe", new BigDecimal("1000.00"), "ACTIVE")
        ));
        when(cardProcessorClient.forwardTransaction(any())).thenReturn(
                ResponseEntity.ok(new TransactionResponse("SUCCESS", "00", new BigDecimal("1250.00"), "Transaction successful", "TXN-TOP-1"))
        );
    }

    private String loginAndGetToken(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"username\":\"%s\",\"password\":\"%s\"}", username, password)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode root = objectMapper.readTree(result.getResponse().getContentAsString());
        return root.get("token").asText();
    }

    @Test
    void unauthenticatedRequestsAreRejectedWith401() throws Exception {
        mockMvc.perform(get("/api/admin/transactions")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/admin/dashboard")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/customer/balance")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/customer/transactions")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/customer/topup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":100,\"pin\":\"1234\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void superAdminCanViewAllTransactionsAndDashboardWithMaskedCards() throws Exception {
        String adminToken = loginAndGetToken("admin@paytabs.com", "Admin@123");

        mockMvc.perform(get("/api/admin/dashboard")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalTransactions").value(2))
                .andExpect(jsonPath("$.successfulTransactions").value(1))
                .andExpect(jsonPath("$.failedTransactions").value(1))
                .andExpect(jsonPath("$.totalSuccessfulAmount").value(500.00));

        mockMvc.perform(get("/api/admin/transactions")
                        .param("cardNumber", "4987654321098765")
                        .param("status", "FAILED")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].transactionId").value("TXN-JANE-01"))
                .andExpect(jsonPath("$[0].maskedCardNumber").value("4987 **** **** 8765"))
                .andExpect(content().string(not(containsString("4987654321098765"))));
    }

    @Test
    void customerCanAccessOwnDataOnlyAndCannotAccessAdminOrOtherCustomerCard() throws Exception {
        String johnToken = loginAndGetToken("john.doe@paytabs.com", "Customer@123");

        mockMvc.perform(get("/api/customer/balance")
                        .header("Authorization", "Bearer " + johnToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.maskedCardNumber").value("4123 **** **** 2345"))
                .andExpect(jsonPath("$.balance").value(1000.00));

        mockMvc.perform(get("/api/customer/transactions")
                        .header("Authorization", "Bearer " + johnToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].transactionId").value("TXN-JOHN-01"));

        mockMvc.perform(post("/api/customer/topup")
                        .header("Authorization", "Bearer " + johnToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":250,\"pin\":\"1234\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.balance").value(1250.00));

        // Customer must NOT top up another customer's card
        mockMvc.perform(post("/api/customer/topup")
                        .header("Authorization", "Bearer " + johnToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":250,\"pin\":\"1234\",\"cardNumber\":\"4987654321098765\"}"))
                .andExpect(status().isForbidden());

        // Customer must NOT access Super Admin endpoints
        mockMvc.perform(get("/api/admin/transactions")
                        .header("Authorization", "Bearer " + johnToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/admin/dashboard")
                        .header("Authorization", "Bearer " + johnToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void logoutRevokesJwtToken() throws Exception {
        String johnToken = loginAndGetToken("john.doe@paytabs.com", "Customer@123");

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + johnToken))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/auth/logout")
                        .header("Authorization", "Bearer " + johnToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + johnToken))
                .andExpect(status().isUnauthorized());
    }
}
