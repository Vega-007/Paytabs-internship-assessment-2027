package com.paytabs.processor.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class CardProcessorControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Value("${app.internal.service-key}")
    private String internalKey;

    @Test
    void processEndpointHandlesSuccessAndNeverExposesPinHash() throws Exception {
        mockMvc.perform(post("/process")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "cardNumber": "4123456789012345",
                                  "pin": "1234",
                                  "type": "withdraw",
                                  "amount": 200
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.respCode").value("00"))
                .andExpect(jsonPath("$.balance").value(800.00))
                .andExpect(jsonPath("$.message").value("Transaction successful"))
                .andExpect(content().string(not(containsString("pinHash"))));
    }

    @Test
    void processEndpointRejectsZeroAndNegativeAmounts() throws Exception {
        mockMvc.perform(post("/process")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "cardNumber": "4123456789012345",
                                  "pin": "1234",
                                  "type": "withdraw",
                                  "amount": 0
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("FAILED"));

        mockMvc.perform(post("/process")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "cardNumber": "4123456789012345",
                                  "pin": "1234",
                                  "type": "topup",
                                  "amount": -50
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("FAILED"));
    }

    @Test
    void internalEndpointsRequireValidServiceKey() throws Exception {
        mockMvc.perform(get("/internal/transactions"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/internal/cards/4123456789012345")
                        .header("X-Internal-Service-Key", internalKey))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cardHolder").value("John Doe"))
                .andExpect(jsonPath("$.balance").value(1000.00))
                .andExpect(content().string(not(containsString("pinHash"))));
    }
}
