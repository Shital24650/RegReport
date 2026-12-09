package com.regreport.txn.security;

import com.regreport.txn.config.SecurityConfig;
import com.regreport.txn.controller.TransactionController;
import com.regreport.txn.service.TransactionService;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(TransactionController.class)
@Import(SecurityConfig.class)
class ApiSecurityContractTest {

    private static final String TOKEN = "synthetic-test-token";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private TransactionService transactionService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private CustomUserDetailsService userDetailsService;

    @BeforeEach
    void setUp() {
        when(jwtService.extractUsername(TOKEN)).thenReturn("synthetic-user");
    }

    @Test
    void unauthenticatedTransactionReadReturns401() throws Exception {
        mvc.perform(get("/api/transactions"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(transactionService);
    }

    @Test
    void adminCanReadTransactions() throws Exception {
        authenticateAs("ADMIN");

        mvc.perform(get("/api/transactions")
                        .header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isOk());

        verify(transactionService).search(isNull(), isNull(), any());
    }

    @Test
    void analystCanReadTransactions() throws Exception {
        authenticateAs("ANALYST");

        mvc.perform(get("/api/transactions")
                        .header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isOk());

        verify(transactionService).search(isNull(), isNull(), any());
    }

    @Test
    void adminCanCreateTransactions() throws Exception {
        authenticateAs("ADMIN");

        mvc.perform(post("/api/transactions")
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"transactionReference":"SEC-TX-1","accountReference":"SEC-ACC-1",
                                 "amount":10.00,"currency":"INR","transactionType":"DEBIT",
                                 "transactionTimestamp":"2026-12-01T10:15:30Z"}
                                """))
                .andExpect(status().isCreated());

        verify(transactionService).create(any());
    }

    @Test
    void analystCannotCreateTransactions() throws Exception {
        authenticateAs("ANALYST");

        mvc.perform(post("/api/transactions")
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"transactionReference":"SEC-TX-2","accountReference":"SEC-ACC-1",
                                 "amount":10.00,"currency":"INR","transactionType":"DEBIT",
                                 "transactionTimestamp":"2026-12-01T10:15:30Z"}
                                """))
                .andExpect(status().isForbidden());

        verifyNoInteractions(transactionService);
    }

    @Test
    void authenticatedUserWithoutAllowedRoleCannotReadTransactions() throws Exception {
        authenticateAs("AUDITOR");

        mvc.perform(get("/api/transactions")
                        .header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isForbidden());

        verifyNoInteractions(transactionService);
    }

    @Test
    void invalidBearerTokenReturns401() throws Exception {
        when(jwtService.extractUsername("invalid-token"))
                .thenThrow(new JwtException("synthetic invalid token"));

        mvc.perform(get("/api/transactions")
                        .header("Authorization", "Bearer invalid-token"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(transactionService);
    }

    @Test
    void corsPreflightAllowsConfiguredDashboardOrigin() throws Exception {
        mvc.perform(options("/api/transactions")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "GET")
                        .header("Access-Control-Request-Headers", "Authorization,Content-Type"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"))
                .andExpect(header().doesNotExist("Access-Control-Allow-Credentials"));
    }

    @Test
    void corsPreflightRejectsUnconfiguredOrigin() throws Exception {
        mvc.perform(options("/api/transactions")
                        .header("Origin", "https://untrusted.example")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }

    private void authenticateAs(String role) {
        when(jwtService.extractRole(TOKEN)).thenReturn(role);
    }
}
