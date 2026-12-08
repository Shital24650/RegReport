package com.regreport.report.config;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockFilterChain;

class CorrelationIdFilterTest {
    private final CorrelationIdFilter filter = new CorrelationIdFilter();

    @AfterEach
    void clearMdc() {
        MDC.clear();
    }

    @Test
    void preservesSafeCorrelationIdAndAddsItToResponseAndMdc() throws Exception {
        var request = new MockHttpServletRequest();
        var response = new MockHttpServletResponse();
        request.addHeader("X-Correlation-ID", "report-test-123");
        var chain = new MockFilterChain((req, res) ->
                assertEquals("report-test-123", MDC.get("correlationId")));

        filter.doFilter(request, response, chain);

        assertEquals("report-test-123", response.getHeader("X-Correlation-ID"));
        assertNull(MDC.get("correlationId"));
    }

    @Test
    void replacesInvalidCorrelationIdWithGeneratedUuid() throws Exception {
        var request = new MockHttpServletRequest();
        var response = new MockHttpServletResponse();
        request.addHeader("X-Correlation-ID", "not a safe id");
        filter.doFilter(request, response, new MockFilterChain());

        assertNotNull(response.getHeader("X-Correlation-ID"));
        assertTrue(response.getHeader("X-Correlation-ID").matches(
                "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"));
        assertNull(MDC.get("correlationId"));
    }
}
