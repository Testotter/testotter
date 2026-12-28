---
id: junit-core
title: JUnit Jupiter conventions
appliesTo: [unit, integration]
rules:
  - id: junit-core.no-junit4-test
    lint: { forbidImport: "org.junit.Test" }
  - id: junit-core.no-junit4-assert
    lint: { forbidImport: "org.junit.Assert*" }
  - id: junit-core.no-junit4-runner
    lint: { forbidImport: "org.junit.runner.*" }
  - id: junit-core.no-junit3
    lint: { forbidImport: "junit.framework.*" }
  - id: junit-core.no-test-order
    lint: { forbidAnnotation: "org.junit.jupiter.api.Order" }
  - id: junit-core.no-method-order
    lint: { forbidAnnotation: "org.junit.jupiter.api.TestMethodOrder" }
---
Write JUnit Jupiter tests (`org.junit.jupiter.api`). Never use JUnit 4 or JUnit 3.

Naming:
- Annotate every test method with `@DisplayName("<clause ID> <clause title>")`, for example `@DisplayName("REFUND-001 Full refund of a captured payment")`.
- Name the method after the behaviour in lower camel case, for example `fullRefundOfCapturedPayment`.

Layout (arrange, act, assert):
- Arrange the inputs, perform one action, then assert its outcome, in that order. Separate the three parts with a blank line.
- Test one behaviour per method: one action, and assertions only about its outcome. Several assertions are fine when they describe the same outcome.

No logic in tests:
- No `if`, `switch`, loops or `try`/`catch` in a test method. Use `@ParameterizedTest` for example tables and the assertion library's exception assertions for errors.
- Write expected values as literals; never recompute them with the production algorithm.
- Put shared setup in support code or a `@BeforeEach` method instead of copying it.

Independence:
- Each test creates the state it needs and does not depend on other tests or on their order. Do not use `@Order` or `@TestMethodOrder`.
