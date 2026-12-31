# Payments: integration level

A payments service that publishes a `PaymentCaptured` event to Amazon SQS for every captured
payment. Its integration spec is tested by generated tests that act through a driver, observe
through a probe and use known-good fixtures. The environment is LocalStack in a container
(Testcontainers), or an SQS endpoint you already run.

The generated test and its lock file are committed, so `./gradlew check` passes on a fresh clone.
The repository build regenerates them in CI and requires the same output
(`ExamplesFunctionalTest`). The CI job "Examples (Docker)" runs them against LocalStack
(`PaymentsIntegrationDockerTest`).

## 1. Prerequisites

- JDK 21 or newer, and Gradle 8.10 or newer, running on JDK 21 or newer. This project has no
  Gradle wrapper of its own: run `gradle`, or `../../gradlew -p examples/payments-integration …`
  from the repository root.
- Docker, only to run the integration tests (`testotterIntegrationTest`). Generating and `check`
  need no Docker.
- The steering packs reach Maven Central with release 0.3. Until then, this build resolves only
  inside the repository build, which publishes them to a local staging repository.
- No LLM: the `scripted` agent answers from `scripted/`.

## 2. Write a spec

[`specs/payment-capture.md`](specs/payment-capture.md) names a driver, a probe and fixtures instead
of a subject:

```markdown
---
testotter: 1
level: integration
driver: payments-api           # @TestotterDriver("payments-api")
probes: [payment-events]       # @TestotterProbe("payment-events")
fixtures: [payment-data]       # @TestotterFixtures("payment-data")
idPrefix: PAYINT
---
# Payment capture

## PAYINT-001 A captured payment publishes a PaymentCaptured event
- Given a known customer
- When a payment of 25.00 EUR is captured for the customer
- Then the capture is accepted with a payment ID
- And a PaymentCaptured event for the payment appears within 10 seconds
```

## 3. Drivers, probes and fixtures

They live in [`src/testotterSupport/java`](src/testotterSupport/java/com/acme/payments/support)
and are the only way a generated test reaches the system. The agent sees their signatures and
Javadoc; guardrail G010 rejects any production type they do not expose, and the steering pack
`aws-integration` forbids AWS SDK imports in tests (G012).

| Class | Annotation | Role |
|---|---|---|
| `PaymentsApiDriver` | `@TestotterDriver("payments-api")` | performs the `When` steps: `capture(customer, amount, currency)` |
| `PaymentEventsProbe` | `@TestotterProbe("payment-events")` | checks the `Then` steps: `capturedPaymentIds()` reads the queue once; the test waits for it with Awaitility |
| `PaymentData` | `@TestotterFixtures("payment-data")` | known-good data (`CUSTOMER`); the agent references the constant, never copies its value |
| `PaymentsEnvironment` | none | starts LocalStack (or uses `payments.sqs.endpoint`) and creates a queue with a unique name, so runs never see each other's events |

Support code may use the AWS SDK and Testcontainers. Fixture values may come from the environment
(`-Dpayments.customer=…`); secrets belong in credential providers, never in fixtures.

## 4. Configure

[`build.gradle.kts`](build.gradle.kts):

| Setting | What it does |
|---|---|
| `implementation("software.amazon.awssdk:sqs:…")` | the service's own dependency |
| `testotterSupportImplementation(...)` | what the drivers and probes need: Testcontainers' LocalStack module |
| `testotterIntegrationTestImplementation(...)` | what the managed integration tests need besides the support code: AssertJ, Awaitility. `testotterGenerate` compiles generated integration tests on this class path |
| `testotterSteering(...)` | packs `junit-core`, `assertj`, `awaitility`, `aws-integration` |
| `testotter { generate { integrationPackage = "com.acme.payments.integ" } }` | the package of integration test classes: `specs/payment-capture.md` becomes `com.acme.payments.integ.PaymentCaptureSpecTest` in `src/testotterIntegrationTest/java`. A spec can name its class with `testClass` instead |

A local JAR works for packs too: `testotterSteering(files("libs/my-pack.jar"))`.

[`testotter.yaml`](testotter.yaml) selects the agent and keeps `generate.runIntegration: false`:
generated integration tests are compiled, not run, during generation, so generation needs no
environment. With `true` they also run, which needs Docker here.

## 5. Generate

Delete the managed test and its lock to start from the spec alone:

```
$ rm src/testotterIntegrationTest/java/com/acme/payments/integ/PaymentCaptureSpecTest.java \
     testotter/locks/specs/payment-capture.md.lock.json
$ gradle testotterGenerate --debug-prompts
ACCEPTED specs/payment-capture.md PAYINT-001: compiled, not run (generate.runIntegration is false)
ACCEPTED specs/payment-capture.md PAYINT-002: compiled, not run (generate.runIntegration is false)
Testotter generate: 2 accepted, 0 ambiguous, 0 failed, 0 skipped, 0 blocked; 8000 tokens, $0.08
```

The first scripted answer imports `SqsClient`. The second prompt
(`build/testotter/generate/prompts/specs/payment-capture.md/2.user.md`) sends the violations back:

```
1. G010 (line 11): software.amazon.awssdk.services.sqs.SqsClient is not the subject, a driver, …
2. G012 (line 11): steering rule aws-integration.no-direct-sdk forbids the import software.amazon.awssdk.services.sqs.SqsClient
```

To use a real model, change the adapter in `testotter.yaml`, for example Amazon Bedrock with the
AWS default credentials (profile, SSO or environment):

```yaml
agent:
  generate:
    adapter: bedrock
    settings: { model: "<model ID>", region: us-east-1, inputUsdPerMTok: "3", outputUsdPerMTok: "15" }
```

## 6. Check, run and coverage

```
$ gradle check                                          # lint, verify, unit tests, coverage; no Docker
$ gradle testotterIntegrationTest testotterCoverage     # the integration tests against LocalStack
Testotter coverage: 2 clause(s), L0 0, L1 0, L2 2, L3 0
```

`testotterIntegrationTest` is not part of `check`, because it needs the environment. Options of
the support code, passed through by `build.gradle.kts`:

- `-Dpayments.sqs.endpoint=http://localhost:4566`: use an SQS endpoint that is already running
  instead of a container;
- `-Dpayments.localstack.image=<image>`: another LocalStack image. The default,
  `localstack/localstack:4.14.0`, is the last release that runs without a LocalStack auth token.

Coverage reports go to `build/testotter/coverage/`; `testotterCoverage` reads the results of the
integration tests when they ran.
