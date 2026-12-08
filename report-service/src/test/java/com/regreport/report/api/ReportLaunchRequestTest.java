package com.regreport.report.api;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

class ReportLaunchRequestTest {
    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void acceptsValidRequestParameters() {
        var request = new ReportController.ReportLaunchRequest(
                "daily-2026-12-01", "2026-12-01", "2026-12-01");

        assertThat(validator.validate(request)).isEmpty();
    }

    @Test
    void rejectsMalformedDateAndBlankRequestId() {
        var request = new ReportController.ReportLaunchRequest("", "yesterday", "2026-12-01");

        assertThat(validator.validate(request)).hasSize(3);
    }
}
