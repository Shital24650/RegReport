package com.regreport.report.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ReportPipelineIntegrationTest {
    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private ObjectMapper objectMapper;

    @BeforeEach
    void clearBusinessTables() {
        jdbcTemplate.update("DELETE FROM REPORT_TRANSACTION");
        jdbcTemplate.update("DELETE FROM BANK_TRANSACTION");
    }

    @Test
    void launchesBatchJobAndReturnsOnlyAcceptedTransactionsInInclusiveDateRange() throws Exception {
        insertTransaction(101L, "TX-101", "ACCT-1", "125.50", "ACCEPTED", "2026-12-01T09:00:00");
        insertTransaction(102L, "TX-102", "ACCT-2", "75.00", "REJECTED", "2026-12-01T10:00:00");
        insertTransaction(103L, "TX-103", "ACCT-3", "200.00", "ACCEPTED", "2026-12-02T00:00:00");

        String requestId = "integration-" + UUID.randomUUID();
        MvcResult launch = mockMvc.perform(post("/api/reports/transactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "requestId": "%s",
                                  "fromDate": "2026-12-01",
                                  "toDate": "2026-12-01"
                                }
                                """.formatted(requestId)))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andReturn();

        long reportRunId = objectMapper.readTree(launch.getResponse().getContentAsString())
                .path("jobExecutionId").asLong();

        mockMvc.perform(get("/api/reports/{reportRunId}/summary", reportRunId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reportRunId").value(reportRunId))
                .andExpect(jsonPath("$.transactionCount").value(1))
                .andExpect(jsonPath("$.totalAmount").value(125.5));

        Integer persistedRows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM REPORT_TRANSACTION WHERE REPORT_RUN_ID = ?",
                Integer.class, reportRunId);
        org.assertj.core.api.Assertions.assertThat(persistedRows).isEqualTo(1);
    }

    @Test
    void rejectsDateRangeWhereEndPrecedesStart() throws Exception {
        mockMvc.perform(post("/api/reports/transactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "requestId": "invalid-range",
                                  "fromDate": "2026-12-02",
                                  "toDate": "2026-12-01"
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    private void insertTransaction(long id, String reference, String account, String amount,
                                   String transactionStatus, String timestamp) {
        jdbcTemplate.update("""
                INSERT INTO BANK_TRANSACTION
                    (ID, TRANSACTION_REFERENCE, ACCOUNT_REFERENCE, AMOUNT, CURRENCY,
                     TRANSACTION_TYPE, TRANSACTION_TIMESTAMP, STATUS)
                VALUES (?, ?, ?, ?, 'INR', 'CREDIT', ?, ?)
                """,
                id, reference, account, new BigDecimal(amount),
                Timestamp.valueOf(LocalDateTime.parse(timestamp)), transactionStatus);
    }
}
