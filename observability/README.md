# Local ELK observability

This folder provides a local Elasticsearch + Logstash + Kibana stack for the two Spring Boot services. It is a development/demo setup, not a production security configuration.

## What it does

1. Each service writes one-line Logstash-compatible JSON events to the repository-level `logs/` directory.
2. Logstash tails those files and indexes events in Elasticsearch as `regreport-YYYY.MM.dd`.
3. Kibana lets you search and filter the indexed events.

Spring Boot 3.5's built-in structured logging is used; no extra logging encoder dependency is required. Events include the standard timestamp, level, logger, message and the configured `service` field. The servlet filters add an `X-Correlation-ID` to each HTTP response and place `correlationId` in the logging MDC for request-scoped log events. If a caller supplies an invalid or missing ID, the service generates a UUID.

## Start locally

Run these commands from the repository root. Docker Engine with the Compose plugin and Java 21 are required.

```bash
mkdir -p logs
docker compose -f observability/docker-compose.yml up -d
mvn spring-boot:run
```

In a second terminal, start the report service:

```bash
mvn -f report-service/pom.xml spring-boot:run
```

The services write to `logs/txn-service.json` and `logs/report-service.json`. You can override the paths with `REGREPORT_TXN_LOG_FILE` and `REGREPORT_REPORT_LOG_FILE`.

- Elasticsearch: http://localhost:9200
- Kibana: http://localhost:5601

In Kibana, open **Discover**, create a data view named `regreport-*`, and select `@timestamp` as the time field. Filter by `service` or `correlationId`.

## Stop

```bash
docker compose -f observability/docker-compose.yml down
```

Add `-v` only when you intentionally want to delete the Elasticsearch and Logstash data volumes.

## Security and operational limits

- Elasticsearch security is disabled and ports are published on localhost for a simple local demo. Never expose this compose stack to an untrusted network or use it as-is in production.
- The Logstash file input reads files from the host-mounted `logs/` folder. Start the services from the repository root so their default log paths match the mount.
- This stack is not part of the Java CI jobs; CI verifies compilation and tests, not Docker image startup or end-to-end log ingestion.
- Correlation IDs are request-scoped. This does not yet guarantee propagation into asynchronously executed background work.
- Avoid logging account numbers, credentials, authorization headers, full transaction payloads or other sensitive banking data.
