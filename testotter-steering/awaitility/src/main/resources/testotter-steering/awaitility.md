---
id: awaitility
title: Awaitility for eventual outcomes
appliesTo: [unit, integration]
rules:
  - id: awaitility.no-forever
    lint: { forbidCall: "org.awaitility.core.ConditionFactory.forever" }
---
Use Awaitility (`import static org.awaitility.Awaitility.await;`) for every outcome that happens asynchronously. Never wait with `Thread.sleep`.

Bounded waits:
- Always bound the wait with `atMost`, for example `await().atMost(Duration.ofSeconds(5))`. Never use `forever()`.
- Take the bound from the clause ("within 5 seconds"). If the clause gives none, use the smallest bound the system needs; the build rejects bounds above its timeout limit (30 seconds by default).

Poll intervals:
- Keep the default poll interval for cheap checks. Set `pollInterval(Duration.ofMillis(...))` when each check is expensive, such as a remote call.
- Set `pollDelay` only when the first check must not run immediately.

Eventual outcomes:
- Assert inside the wait with `untilAsserted(() -> assertThat(...)...)`, so a timeout reports the last failed assertion.
- Wait for the outcome the clause names, not for a side signal such as a log line.
- To check that something does not happen or stays true, use `during(...)` together with `atMost(...)`.
- Use `ignoreException(...)` only for the specific exception the system throws while it is not ready.
