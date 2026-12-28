---
id: aws-integration
title: AWS integration tests with drivers and probes
appliesTo: [integration]
rules:
  - id: aws-integration.no-direct-sdk
    lint: { forbidImport: "software.amazon.awssdk.*" }
---
Integration tests act on the system only through the spec's driver and observe it only through the spec's probes.

Drivers and probes:
- Perform every `When` step with a method of the driver named in the spec.
- Check every `Then` step with a method of a probe named in the spec. Use only the methods the driver and probes expose; never call AWS services directly from the test.
- Outcomes on queues, topics, streams and tables arrive asynchronously: read probes inside a bounded wait.

Idempotent setup:
- Setup must succeed again against an environment that already contains data from earlier runs.
- Give every resource and record the test creates a unique identifier, and filter probe results by these identifiers. Never assume that a queue, bucket or table is empty.
- Clean up only what the test created.

No shared mutable state:
- No mutable `static` fields, and no fields that one test writes and another reads.
- Tests may run in parallel and in any order. Share only immutable configuration and the driver and probe instances from the support code.
