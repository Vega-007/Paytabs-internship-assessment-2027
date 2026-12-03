package com.paytabs.router.integration;

import com.paytabs.router.dto.TransactionResponse;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class TransactionRouterHttpIntegrationTest {

    private static HttpServer mockSystem2Server;
    private static int system2Port;
    private static final AtomicInteger processCalls = new AtomicInteger(0);
    private static final AtomicBoolean simulateDown = new AtomicBoolean(false);

    @Autowired
    private TestRestTemplate restTemplate;

    @BeforeAll
    static void startMockSystem2() throws IOException {
        mockSystem2Server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        system2Port = mockSystem2Server.getAddress().getPort();

        mockSystem2Server.createContext("/process", exchange -> {
            if (simulateDown.get()) {
                exchange.close();
                return;
            }
            processCalls.incrementAndGet();
            String reqBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);

            byte[] respBytes;
            int status;
            if (reqBody.contains("9999")) {
                status = 401;
                respBytes = """
                        {"status":"FAILED","respCode":"06","message":"Invalid PIN","transactionId":"TXN-HTTP-02"}
                        """.getBytes(StandardCharsets.UTF_8);
            } else {
                status = 200;
                respBytes = """
                        {"status":"SUCCESS","respCode":"00","balance":800.00,"message":"Transaction successful","transactionId":"TXN-HTTP-01"}
                        """.getBytes(StandardCharsets.UTF_8);
            }

            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, respBytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(respBytes);
            }
        });

        mockSystem2Server.createContext("/internal/transactions/declined", exchange -> {
            byte[] respBytes = """
                    {"transactionId":"TXN-DECL-99","cardNumber":"5123456789012345","type":"withdraw","amount":100.00,"status":"FAILED","timestamp":"2026-01-01T00:00:00Z","responseCode":"CARD_RANGE_UNSUPPORTED","message":"Card range not supported"}
                    """.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(201, respBytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(respBytes);
            }
        });

        mockSystem2Server.start();
    }

    @AfterAll
    static void stopMockSystem2() {
        if (mockSystem2Server != null) {
            mockSystem2Server.stop(0);
        }
    }

    @DynamicPropertySource
    static void configureSystem2Url(DynamicPropertyRegistry registry) {
        registry.add("app.card-processor.base-url", () -> "http://127.0.0.1:" + system2Port);
    }

    @Test
    void routesSupportedCardOverHttpAndForwardsSuccessAndFailureResponses() {
        simulateDown.set(false);
        int beforeCalls = processCalls.get();

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        ResponseEntity<TransactionResponse> successResp = restTemplate.postForEntity(
                "/transaction",
                new HttpEntity<>("""
                        {"cardNumber":"4123456789012345","pin":"1234","type":"withdraw","amount":200}
                        """, headers),
                TransactionResponse.class
        );

        assertEquals(HttpStatus.OK, successResp.getStatusCode());
        assertNotNull(successResp.getBody());
        assertEquals("SUCCESS", successResp.getBody().status());
        assertEquals("00", successResp.getBody().respCode());
        assertEquals(beforeCalls + 1, processCalls.get());

        ResponseEntity<TransactionResponse> pinFailResp = restTemplate.postForEntity(
                "/transaction",
                new HttpEntity<>("""
                        {"cardNumber":"4123456789012345","pin":"9999","type":"withdraw","amount":200}
                        """, headers),
                TransactionResponse.class
        );

        assertEquals(HttpStatus.UNAUTHORIZED, pinFailResp.getStatusCode());
        assertNotNull(pinFailResp.getBody());
        assertEquals("FAILED", pinFailResp.getBody().status());
        assertEquals("06", pinFailResp.getBody().respCode());
    }

    @Test
    void declinesNon4CardAtRouterWithoutCallingProcessEndpoint() {
        simulateDown.set(false);
        int beforeCalls = processCalls.get();

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        ResponseEntity<TransactionResponse> resp = restTemplate.postForEntity(
                "/transaction",
                new HttpEntity<>("""
                        {"cardNumber":"5123456789012345","pin":"9999","type":"withdraw","amount":100}
                        """, headers),
                TransactionResponse.class
        );

        assertEquals(HttpStatus.BAD_REQUEST, resp.getStatusCode());
        assertNotNull(resp.getBody());
        assertEquals("CARD_RANGE_UNSUPPORTED", resp.getBody().respCode());
        assertEquals("Card range not supported", resp.getBody().message());
        assertEquals(beforeCalls, processCalls.get(), "Unsupported card should not hit /process");
    }

    @Test
    void handlesSystem2ConnectionFailureGracefullyWith503() {
        simulateDown.set(true);
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);

            ResponseEntity<TransactionResponse> resp = restTemplate.postForEntity(
                    "/transaction",
                    new HttpEntity<>("""
                            {"cardNumber":"4123456789012345","pin":"1234","type":"withdraw","amount":50}
                            """, headers),
                    TransactionResponse.class
            );

            assertEquals(HttpStatus.SERVICE_UNAVAILABLE, resp.getStatusCode());
            assertNotNull(resp.getBody());
            assertEquals("FAILED", resp.getBody().status());
            assertEquals("SYSTEM_UNAVAILABLE", resp.getBody().respCode());
        } finally {
            simulateDown.set(false);
        }
    }
}
