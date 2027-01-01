# Drivers, probes and fixtures

An integration spec tests a running system: a service with its queues, databases and downstream calls. The agent never learns how to reach that system. You write small classes that do, and the agent writes tests against them:

- a **driver** acts on the system (calls the API, sends a message);
- **probes** observe what the system did (read a queue, query a table);
- **fixtures** hold known-good test data of the environment (a customer ID that exists).

They live in the support source set, `src/testotterSupport/java`, which you own: Testotter never writes there. The agent sees their signatures and Javadoc, never the bodies of drivers and probes, so endpoints and credentials stay out of prompts. [`examples/payments-integration`](../examples/payments-integration) is a complete project with a driver, a probe and fixtures against LocalStack; the normative definition is in [LLD §10.2](LLD.md#102-context-builder) and [§15](LLD.md#15-testotter-junit-runtime-annotations).

## The spec

```markdown
---
testotter: 1
level: integration
driver: payments-api
probes: [payment-events]
fixtures: [payment-data]
---
# Payment capture

## PAYINT-001 A captured payment publishes a PaymentCaptured event
- Given a known customer
- When a payment of 25.00 EUR is captured for the customer
- Then the capture is accepted with a payment ID
- And a PaymentCaptured event for the payment appears within 10 seconds
```

`driver` is required; `probes` and `fixtures` are optional lists. The names are the values of the annotations below. An unknown or repeated name is lint error [TOL006](rules.md#tol006-unknown-driver-probe-or-fixtures).

## A driver

```java
package com.acme.payments.support;

import io.github.testotter.junit.TestotterDriver;

/** Acts on the payments service, connected to the test environment's queue. */
@TestotterDriver("payments-api")
public class PaymentsApiDriver {

    /** A driver for the shared test environment. */
    public PaymentsApiDriver() { … }

    /** Captures a payment of an amount such as {@code "25.00"} in a currency such as {@code "EUR"}. */
    public Capture capture(String customerId, String amount, String currency) { … }
}
```

- The public constructors and methods are the API the agent uses. Name methods after actions of the domain, not of the transport (`capture`, not `postJson`).
- The Javadoc is part of the prompt. Say what a method does, what its arguments look like and what it returns or throws.
- Return types may be your own classes (`Capture`). The agent may use the types that the driver's signatures name, and nothing else of your production code ([G010](rules.md#g010-known-types-only)).
- Keep connection setup in the body or in package-private helpers (like `PaymentsEnvironment` in the example). Only public and protected members are shown.

## A probe

```java
/** Reads the PaymentCaptured events of the payment-events queue. */
@TestotterProbe("payment-events")
public class PaymentEventsProbe {

    /**
     * The IDs of the payments whose PaymentCaptured event has arrived so far. Reads the queue once
     * without waiting; call it inside a bounded wait.
     */
    public List<String> capturedPaymentIds() { … }
}
```

- A probe answers a question about the system's state now. Let the test do the waiting: the prompt tells the agent to use Awaitility with a literal bound, and [G005](rules.md#g005-bounded-timeouts) enforces it, so a slow system gives a clear timeout instead of a hang.
- Make probe reads safe to repeat, because a wait calls them many times.
- Isolate runs: create unique queues, topics or IDs per run, so parallel runs and earlier runs never see each other's data.

## Fixtures

```java
/** Known-good data of the test environment. */
@TestotterFixtures("payment-data")
public final class PaymentData {

    /** A customer the payments service knows; the system property payments.customer overrides it. */
    public static final String CUSTOMER = System.getProperty("payments.customer", "customer-1001");

    private PaymentData() {}
}
```

- Fixtures are constants the tests reference by name; the agent is told never to copy their values, and to use only the fixtures the spec lists.
- Unlike drivers and probes, the agent sees the **whole source** of a fixtures class, because the values matter. Redaction ([`generate.redact`](configuration.md)) still applies.
- Values may depend on the environment (system properties, environment variables), so one spec runs against several stages.
- Never put secrets in fixtures. Resolve them in the driver from your secret store or a [credential provider](extensions.md#credentialprovider).
- Data that belongs to one scenario stays in the clause (its steps or example table).

## Support code

Other helpers in the support sources are shown to the agent too:

- classes annotated `@TestotterSupport`, with their public API;
- the `public static` methods of classes in a package named `support` or ending in `.support`.

Unit specs see the same support index, so builders and test-data factories are shared by both levels.

## What changes trigger

| You change | Clauses reported `INPUTS_CHANGED` |
|------------|-----------------------------------|
| the signature or Javadoc of a driver, a probe or another support class | every clause of every spec: the support index, which holds them all, is an input of every clause |
| a value in a fixtures class | the clauses of the specs that list it |
| a method body of a driver or probe | none: bodies are not inputs |

`INPUTS_CHANGED` is a warning by default (`verify.inputsChanged: warn`). Review the tests, then lock them again or regenerate them.

## Dependencies and running

```kotlin
dependencies {
    // What the drivers and probes need:
    testotterSupportImplementation("software.amazon.awssdk:sqs:<version>")
    testotterSupportImplementation("org.testcontainers:testcontainers-localstack:<version>")
    // What only the tests need:
    testotterIntegrationTestImplementation("org.assertj:assertj-core:<version>")
    testotterIntegrationTestImplementation("org.awaitility:awaitility:<version>")
}
```

- `./gradlew testotterIntegrationTest` runs the managed integration tests. It is not part of `check`, because it needs the environment; run it in the pipeline stage that has one.
- During generation, integration tests are compiled but not run, unless `generate.runIntegration: true` and the environment is up.
- Pass environment settings as system properties of the test task, for example `tasks.named<Test>("testotterIntegrationTest") { systemProperty("payments.sqs.endpoint", …) }`.

## Test class names

An integration spec has no subject to name its class after. Set `testClass` in the front matter, or `generate.integrationPackage` in the configuration: `specs/shipments/shipment-api.md` with `integrationPackage: org.acme.integ` becomes `org.acme.integ.shipments.ShipmentApiSpecTest` in `src/testotterIntegrationTest/java` ([TOL015](rules.md#tol015-no-test-class-name)).
