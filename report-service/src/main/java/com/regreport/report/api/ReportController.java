package com.regreport.report.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import java.time.LocalDate;
import java.util.Map;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.JobParameters;
import org.springframework.batch.core.JobParametersBuilder;
import org.springframework.batch.core.launch.JobLauncher;
import org.springframework.batch.core.repository.JobExecutionAlreadyRunningException;
import org.springframework.batch.core.repository.JobInstanceAlreadyCompleteException;
import org.springframework.batch.core.repository.JobRestartException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/reports")
public class ReportController {
    private final JobLauncher jobLauncher;
    private final Job reportJob;
    private final JdbcTemplate jdbcTemplate;

    public ReportController(JobLauncher jobLauncher, Job transactionRegulatoryReportJob,
                            JdbcTemplate jdbcTemplate) {
        this.jobLauncher = jobLauncher;
        this.reportJob = transactionRegulatoryReportJob;
        this.jdbcTemplate = jdbcTemplate;
    }

    @PostMapping("/transactions")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public ReportLaunchResponse launch(@Valid @RequestBody ReportLaunchRequest request) {
        LocalDate from = LocalDate.parse(request.fromDate());
        LocalDate to = LocalDate.parse(request.toDate());
        if (to.isBefore(from)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "toDate must be on or after fromDate");
        }

        JobParameters parameters = new JobParametersBuilder()
                .addString("requestId", request.requestId())
                .addString("fromDate", request.fromDate())
                .addString("toDate", request.toDate())
                .toJobParameters();
        try {
            JobExecution execution = jobLauncher.run(reportJob, parameters);
            return new ReportLaunchResponse(execution.getId(), execution.getStatus().name(),
                    request.requestId(), from, to);
        } catch (JobInstanceAlreadyCompleteException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "This requestId has already completed. Use a new requestId for a new report.", ex);
        } catch (JobExecutionAlreadyRunningException | JobRestartException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A report with this requestId is already running or cannot be restarted.", ex);
        } catch (org.springframework.batch.core.JobParametersInvalidException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage(), ex);
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Report job could not be launched.", ex);
        }
    }

    @GetMapping("/{reportRunId}/summary")
    public Map<String, Object> summary(@PathVariable long reportRunId) {
        var rows = jdbcTemplate.queryForMap("""
                SELECT COUNT(*) AS TRANSACTION_COUNT,
                       COALESCE(SUM(AMOUNT), 0) AS TOTAL_AMOUNT
                  FROM REPORT_TRANSACTION
                 WHERE REPORT_RUN_ID = ?
                """, reportRunId);
        return Map.of("reportRunId", reportRunId,
                "transactionCount", rows.get("TRANSACTION_COUNT"),
                "totalAmount", rows.get("TOTAL_AMOUNT"));
    }

    public record ReportLaunchRequest(
            @NotBlank @Pattern(regexp = "^(?:[A-Za-z0-9._-]{1,80})?$") String requestId,
            @NotBlank @Pattern(regexp = "\\d{4}-\\d{2}-\\d{2}") String fromDate,
            @NotBlank @Pattern(regexp = "\\d{4}-\\d{2}-\\d{2}") String toDate) {}

    public record ReportLaunchResponse(Long jobExecutionId, String status, String requestId,
                                        LocalDate fromDate, LocalDate toDate) {}
}
