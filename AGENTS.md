# Testotter — instructions for coding agents

## Before you start
- Read docs/HLD.md (why) and docs/LLD.md (what, normative).
- Work on exactly one task card from docs/implementation-plan.md. Branch: t<id>-<slug>.
- Check that every "Depends on" task is merged.

## Rules
- The LLD is normative. If a task conflicts with it, stop and explain in the PR.
- Stay inside the modules listed in the task card.
- The deterministic path (testotter-core, testotter-engine, testotter-lang-java) must never depend on testotter-generate, testotter-agent-*, testotter-credentials-aws, java.net.http, the AWS SDK or any AI SDK (ArchUnit enforces this).
- Environment-specific behaviour goes behind an SPI in testotter-spi; the core never contains organization-specific names, endpoints or conventions.
- Every built-in extension must pass its TCK contract from testotter-tck.
- Never weaken or disable a test, never lower a threshold, never add @Disabled.
- Public API, SPI, file format, testotter.yaml, DSL or CLI changes must update the LLD in the same PR.
- Use Java 21 for every module (LLD O3), records for data, no Lombok.
- Tests: JUnit Jupiter 6 + AssertJ. Golden files live in src/test/resources/golden/.
- Output must be identical on Linux, macOS and Windows. Every file, report or string that is written or compared uses "\n" line breaks, UTF-8 and "/" in repo-relative paths. Never rely on platform defaults: no System.lineSeparator(), %n, println to files, default pretty printers (e.g. Jackson's) or the default charset. Readers accept "\n", "\r\n" and "\r".

## Definition of done
- ./gradlew build passes (and ./gradlew functionalTest when the task touches the plugin).
- The cross-platform build (macOS, Windows) passes on the branch of the PR that completes a milestone (the top branch of a stack), before it is merged. PR CI runs Linux only during Phase 1 (plan E2.10).
- Every acceptance criterion in the task card has a test that would fail without the change.
- Every line and branch you add is covered; the JaCoCo gate (≥85% line on testotter-core and testotter-engine, ≥80% elsewhere) passes.
- Checkstyle, PMD and CPD pass locally, and the SonarQube Cloud quality gate passes on the PR.
- PR description lists: task ID, LLD sections implemented, acceptance criteria → test names.
