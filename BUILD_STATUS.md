# Build status

- Step 1 (txn-service) is merged to main; GitHub Actions run #3 completed successfully with Java 21 compilation and unit tests.
- Step 2 (report-service) is being developed on feature/report-service-batch; its CI result is pending.
- The report service is a separate Maven project under report-service/.
- Oracle-backed runtime behavior has not yet been verified in a live database environment.
- Do not claim Step 2 is verified until its dedicated GitHub Actions workflow passes.
