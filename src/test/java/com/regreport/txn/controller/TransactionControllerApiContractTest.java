package com.regreport.txn.controller;

import com.regreport.txn.domain.TransactionStatus;
import com.regreport.txn.domain.TransactionType;
import com.regreport.txn.dto.*;
import com.regreport.txn.exception.GlobalExceptionHandler;
import com.regreport.txn.exception.ResourceNotFoundException;
import com.regreport.txn.service.TransactionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.*;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class TransactionControllerApiContractTest {

    @Mock
    private TransactionService service;

    private MockMvc mvc;
    private LocalValidatorFactoryBean validator;

    @BeforeEach
    void setUp() {
        validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        mvc = MockMvcBuilders.standaloneSetup(new TransactionController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setValidator(validator)
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .build();
    }

    @Test
    void createReturns201AndTransactionRepresentation() throws Exception {
        when(service.create(any(CreateTransactionRequest.class))).thenReturn(transaction());

        mvc.perform(post("/api/transactions")
                        .contentType(APPLICATION_JSON)
                        .content(validCreateJson()))
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(41))
                .andExpect(jsonPath("$.transactionReference").value("TX-API-41"))
                .andExpect(jsonPath("$.accountReference").value("ACC-API-9"))
                .andExpect(jsonPath("$.amount").value(125.50))
                .andExpect(jsonPath("$.currency").value("INR"))
                .andExpect(jsonPath("$.transactionType").value("DEBIT"))
                .andExpect(jsonPath("$.status").value("ACCEPTED"));
    }

    @Test
    void createRejectsBlankRequiredReferencesWithFieldErrors() throws Exception {
        mvc.perform(post("/api/transactions")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"transactionReference":" ","accountReference":"",
                                 "amount":12.00,"currency":"INR","transactionType":"DEBIT",
                                 "transactionTimestamp":"2026-12-01T10:15:30Z"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Request validation failed"))
                .andExpect(jsonPath("$.fieldErrors.transactionReference").exists())
                .andExpect(jsonPath("$.fieldErrors.accountReference").exists());
        verifyNoInteractions(service);
    }

    @Test
    void createRejectsInvalidCurrencyAndNonPositiveAmount() throws Exception {
        mvc.perform(post("/api/transactions")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"transactionReference":"TX-BAD","accountReference":"ACC-1",
                                 "amount":0,"currency":"inr","transactionType":"DEBIT",
                                 "transactionTimestamp":"2026-12-01T10:15:30Z"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.currency").exists())
                .andExpect(jsonPath("$.fieldErrors.amount").exists());
        verifyNoInteractions(service);
    }

    @Test
    void createRejectsUnknownTransactionType() throws Exception {
        mvc.perform(post("/api/transactions")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"transactionReference":"TX-BAD","accountReference":"ACC-1",
                                 "amount":1.00,"currency":"INR","transactionType":"TRANSFER",
                                 "transactionTimestamp":"2026-12-01T10:15:30Z"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Request body is missing or malformed"));
        verifyNoInteractions(service);
    }

    @Test
    void createRejectsMalformedTimestampWithValidTransactionType() throws Exception {
        mvc.perform(post("/api/transactions")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"transactionReference":"TX-BAD","accountReference":"ACC-1",
                                 "amount":1.00,"currency":"INR","transactionType":"DEBIT",
                                 "transactionTimestamp":"not-a-timestamp"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Request body is missing or malformed"));
        verifyNoInteractions(service);
    }

    @Test
    void searchBindsFiltersPageSizeAndSort() throws Exception {
        PageRequest requestedPage = PageRequest.of(1, 5, Sort.by(Sort.Direction.DESC, "transactionTimestamp"));
        when(service.search(eq("ACC-API-9"), eq(TransactionStatus.ACCEPTED), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(transaction()), requestedPage, 11));

        mvc.perform(get("/api/transactions")
                        .param("accountReference", "ACC-API-9")
                        .param("status", "ACCEPTED")
                        .param("page", "1")
                        .param("size", "5")
                        .param("sort", "transactionTimestamp,desc"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(APPLICATION_JSON))
                .andExpect(jsonPath("$.content[0].transactionReference").value("TX-API-41"))
                .andExpect(jsonPath("$.number").value(1))
                .andExpect(jsonPath("$.size").value(5))
                .andExpect(jsonPath("$.totalElements").value(11));

        verify(service).search(eq("ACC-API-9"), eq(TransactionStatus.ACCEPTED),
                argThat(pageable -> pageable.getPageNumber() == 1
                        && pageable.getPageSize() == 5
                        && pageable.getSort().getOrderFor("transactionTimestamp").isDescending()));
    }

    @Test
    void searchRejectsUnknownStatusAsBadRequest() throws Exception {
        mvc.perform(get("/api/transactions").param("status", "PENDING"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Invalid value for parameter 'status'"))
                .andExpect(jsonPath("$.fieldErrors.status").exists());
        verifyNoInteractions(service);
    }

    @Test
    void getByIdReturns404WithStandardErrorEnvelope() throws Exception {
        when(service.getById(404L)).thenThrow(new ResourceNotFoundException("Transaction not found: 404"));

        mvc.perform(get("/api/transactions/404"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message").value("Transaction not found: 404"))
                .andExpect(jsonPath("$.path").value("/api/transactions/404"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void updateReturnsUpdatedRepresentation() throws Exception {
        when(service.update(eq(41L), any(UpdateTransactionRequest.class))).thenReturn(transaction());

        mvc.perform(put("/api/transactions/41")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"accountReference":"ACC-API-9","amount":125.50,"currency":"INR",
                                 "transactionType":"DEBIT","transactionTimestamp":"2026-12-01T10:15:30Z",
                                 "description":"API contract test","status":"ACCEPTED"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(41))
                .andExpect(jsonPath("$.status").value("ACCEPTED"));
    }

    @Test
    void updateRejectsMissingRequiredFields() throws Exception {
        mvc.perform(put("/api/transactions/41")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"accountReference":" ","amount":-1,"currency":"INR",
                                 "transactionType":"DEBIT","transactionTimestamp":"2026-12-01T10:15:30Z",
                                 "status":"ACCEPTED"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.accountReference").exists())
                .andExpect(jsonPath("$.fieldErrors.amount").exists());
        verifyNoInteractions(service);
    }

    @Test
    void deleteReturns204WithoutResponseBody() throws Exception {
        mvc.perform(delete("/api/transactions/41"))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));
        verify(service).delete(41L);
    }

    @Test
    void malformedJsonReturnsStableBadRequestEnvelope() throws Exception {
        mvc.perform(post("/api/transactions")
                        .contentType(APPLICATION_JSON)
                        .content("{not-json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Request body is missing or malformed"))
                .andExpect(jsonPath("$.path").value("/api/transactions"));
        verifyNoInteractions(service);
    }

    private static String validCreateJson() {
        return """
                {"transactionReference":"TX-API-41","accountReference":"ACC-API-9",
                 "amount":125.50,"currency":"INR","transactionType":"DEBIT",
                 "transactionTimestamp":"2026-12-01T10:15:30Z","description":"API contract test"}
                """;
    }

    private static TransactionResponse transaction() {
        Instant timestamp = Instant.parse("2026-12-01T10:15:30Z");
        return new TransactionResponse(41L, "TX-API-41", "ACC-API-9",
                new BigDecimal("125.50"), "INR", TransactionType.DEBIT, timestamp,
                "API contract test", TransactionStatus.ACCEPTED, timestamp, timestamp);
    }
}
