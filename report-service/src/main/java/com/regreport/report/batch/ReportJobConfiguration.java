package com.regreport.report.batch;

import com.regreport.report.domain.ReportRow;
import com.regreport.report.domain.TransactionRecord;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.Map;
import javax.sql.DataSource;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.Step;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.item.database.JdbcBatchItemWriter;
import org.springframework.batch.item.database.JdbcCursorItemReader;
import org.springframework.batch.item.database.builder.JdbcBatchItemWriterBuilder;
import org.springframework.batch.item.database.builder.JdbcCursorItemReaderBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.transaction.PlatformTransactionManager;

@Configuration
public class ReportJobConfiguration {
    private static final String SOURCE_QUERY = """
            SELECT ID, TRANSACTION_REFERENCE, ACCOUNT_REFERENCE, AMOUNT, CURRENCY,
                   TRANSACTION_TYPE, TRANSACTION_TIMESTAMP
              FROM BANK_TRANSACTION
             WHERE STATUS = 'ACCEPTED'
               AND TRANSACTION_TIMESTAMP >= ?
               AND TRANSACTION_TIMESTAMP < ?
             ORDER BY ID
            """;

    @Bean
    @StepScope
    JdbcCursorItemReader<TransactionRecord> transactionReader(
            DataSource dataSource,
            @Value("#{jobParameters['fromDate']}") String fromDate,
            @Value("#{jobParameters['toDate']}") String toDate) {
        LocalDate start = LocalDate.parse(fromDate);
        LocalDate endExclusive = LocalDate.parse(toDate).plusDays(1);
        RowMapper<TransactionRecord> mapper = (rs, rowNum) -> new TransactionRecord(
                rs.getLong("ID"),
                rs.getString("TRANSACTION_REFERENCE"),
                rs.getString("ACCOUNT_REFERENCE"),
                rs.getBigDecimal("AMOUNT"),
                rs.getString("CURRENCY"),
                rs.getString("TRANSACTION_TYPE"),
                rs.getTimestamp("TRANSACTION_TIMESTAMP").toInstant()
        );

        return new JdbcCursorItemReaderBuilder<TransactionRecord>()
                .name("acceptedTransactionReader")
                .dataSource(dataSource)
                .sql(SOURCE_QUERY)
                .preparedStatementSetter(statement -> {
                    statement.setTimestamp(1, Timestamp.valueOf(start.atStartOfDay()));
                    statement.setTimestamp(2, Timestamp.valueOf(endExclusive.atStartOfDay()));
                })
                .rowMapper(mapper)
                .saveState(true)
                .build();
    }

    @Bean
    @StepScope
    JdbcBatchItemWriter<ReportRow> reportWriter(
            DataSource dataSource,
            @Value("#{stepExecution.jobExecution.id}") Long reportRunId) {
        return new JdbcBatchItemWriterBuilder<ReportRow>()
                .dataSource(dataSource)
                .sql("""
                        INSERT INTO REPORT_TRANSACTION
                        (REPORT_RUN_ID, TRANSACTION_ID, TRANSACTION_REFERENCE, ACCOUNT_REFERENCE,
                         AMOUNT, CURRENCY, TRANSACTION_TYPE, TRANSACTION_TIMESTAMP)
                        VALUES (:reportRunId, :transactionId, :transactionReference, :accountReference,
                                :amount, :currency, :transactionType, :transactionTimestamp)
                        """)
                .beanMapped()
                .itemSqlParameterSourceProvider(item -> {
                    var parameters = new org.springframework.jdbc.core.namedparam.MapSqlParameterSource();
                    parameters.addValue("reportRunId", item.reportRunId());
                    parameters.addValue("transactionId", item.transactionId());
                    parameters.addValue("transactionReference", item.transactionReference());
                    parameters.addValue("accountReference", item.accountReference());
                    parameters.addValue("amount", item.amount());
                    parameters.addValue("currency", item.currency());
                    parameters.addValue("transactionType", item.transactionType());
                    parameters.addValue("transactionTimestamp", Timestamp.from(item.transactionTimestamp()));
                    return parameters;
                })
                .build();
    }

    @Bean
    @StepScope
    org.springframework.batch.item.ItemProcessor<TransactionRecord, ReportRow> reportProcessor(
            @Value("#{stepExecution.jobExecution.id}") Long reportRunId) {
        return transaction -> new ReportRow(
                reportRunId,
                transaction.transactionId(),
                transaction.transactionReference(),
                transaction.accountReference(),
                transaction.amount(),
                transaction.currency(),
                transaction.transactionType(),
                transaction.transactionTimestamp()
        );
    }

    @Bean
    Step generateRegulatoryReportStep(
            JobRepository jobRepository,
            PlatformTransactionManager transactionManager,
            JdbcCursorItemReader<TransactionRecord> transactionReader,
            org.springframework.batch.item.ItemProcessor<TransactionRecord, ReportRow> reportProcessor,
            JdbcBatchItemWriter<ReportRow> reportWriter) {
        return new StepBuilder("generateRegulatoryReportStep", jobRepository)
                .<TransactionRecord, ReportRow>chunk(500, transactionManager)
                .reader(transactionReader)
                .processor(reportProcessor)
                .writer(reportWriter)
                .build();
    }

    @Bean
    Job transactionRegulatoryReportJob(JobRepository jobRepository, Step generateRegulatoryReportStep) {
        return new JobBuilder("transactionRegulatoryReportJob", jobRepository)
                .start(generateRegulatoryReportStep)
                .build();
    }
}
