# Getting started

This guide shows the **manual workflow**, as released in 0.1. You write the specs and the managed tests yourself. Testotter locks the tests to their clauses, and then fails the build when a spec, a test or the code they depend on drifts. To have an LLM agent write the tests (from release 0.2), see [Generating tests](generating-tests.md).

The project [`examples/getting-started`](../examples/getting-started) contains everything below. The release build tests it against the published plugin and CLI.

Requirements: JDK 21 or newer. With Gradle, Gradle 8.10 or newer, running on JDK 21 or newer.

## Gradle

### 1. Apply the plugin

`settings.gradle.kts`:

```kotlin
pluginManagement {
    repositories {
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
    }
}

rootProject.name = "getting-started"
```

`build.gradle.kts`:

```kotlin
plugins {
    id("io.github.testotter") version "0.2.0"
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}
```

The plugin applies the `java` plugin. It adds these source sets:

- `src/testotterTest/java` for managed unit tests;
- `src/testotterIntegrationTest/java` for managed integration tests;
- `src/testotterSupport/java` for test helpers.

It adds JUnit Jupiter and `io.github.testotter:testotter-junit` to the managed source sets. It also wires `testotterLint`, `testotterVerify`, `testotterTest` and `testotterCoverage` into `check`.

### 2. Write a spec

`specs/refund.md`:

```markdown
---
testotter: 1
level: unit
subject: com.example.RefundService
---
# Refunds

## REFUND-001 Full refund inside the window
- Given an order paid 10 days ago
- When a refund of the full amount is requested
- Then the full amount is refunded

## REFUND-002 No refund after the window
- Given an order paid 31 days ago
- When a refund is requested
- Then nothing is refunded
```

Every `##` heading is a clause with a stable ID. `subject` is the class under test.

### 3. Write the managed test

`src/testotterTest/java/com/example/RefundSpecTest.java`. Each test method claims one clause:

```java
@TestotterSpec("specs/refund.md")
class RefundSpecTest {

    private final RefundService service = new RefundService(30);

    @Test
    @TestotterClause("REFUND-001")
    @DisplayName("REFUND-001 Full refund inside the window")
    void fullRefundInsideTheWindow() {
        assertEquals(1000, service.refund(1000, 10));
    }

    @Test
    @TestotterClause("REFUND-002")
    @DisplayName("REFUND-002 No refund after the window")
    void noRefundAfterTheWindow() {
        assertEquals(0, service.refund(1000, 31));
    }
}
```

### 4. Lock and check

At first, `./gradlew check` fails, because nothing has locked these tests to their clauses yet:

```
Testotter: 2 problems
  TEST_EDITED  RefundSpecTest#fullRefundInsideTheWindow (REFUND-001)
  ...
```

Lock them, then run the checks:

```
$ ./gradlew testotterLock --spec=specs/refund.md
locked REFUND-001
locked REFUND-002
Testotter lock: specs/refund.md, 2 locked, 0 refused

$ ./gradlew check
Testotter coverage: 2 clause(s), L0 0, L1 0, L2 2, L3 0
```

Commit the lock file `testotter/locks/specs/refund.md.lock.json` with the spec and the test.

Coverage reports are written to `build/testotter/coverage/`: `coverage.json`, `cobertura.xml` and `html/index.html`.

### 5. Keep them in sync

From now on, `check` fails when the spec and its tests drift apart:

| You change | `testotterVerify` reports | Fix |
|---|---|---|
| a managed test by hand | `TEST_EDITED` | review the test, then `testotterLock --spec=…` |
| the text of a clause | `SPEC_CHANGED` | update the test, then `testotterLock --spec=…` |
| a new clause without a test | `MISSING_TEST` | write the test, then `testotterLock --spec=…` |
| the subject, steering or support code | `INPUTS_CHANGED` (a warning by default) | review the tests, then `testotterLock --spec=…` |

`--clause=<ID>` locks a single clause. The fix lines print `testotter generate …`, which only exists from release 0.2 on. In 0.1, write or update the test yourself and lock it.

Hand-written tests in `src/test/java` that claim no clause are recorded once with `./gradlew testotterBaseline`. After that, a new untraced test fails `testotterVerify`.

## CLI

Download `testotter-0.2.0.zip` (or `.tar.gz`) from the [GitHub release](https://github.com/Testotter/testotter/releases) and unpack it. `bin/testotter` (`bin\testotter.bat` on Windows) needs JDK 21 or newer, found through `JAVA_HOME` or on the `PATH`. Commands run on the working directory, or on the directory given with `--project-dir`:

```
$ testotter verify
Testotter: 2 problems
  TEST_EDITED  RefundSpecTest#fullRefundInsideTheWindow (REFUND-001)
  ...
$ testotter lock --spec specs/refund.md
Testotter lock: specs/refund.md, 2 locked, 0 refused
$ testotter verify
Testotter: no problems
```

The CLI uses the same lock files as the plugin. The other commands are `lint`, `coverage --results <dir>`, `baseline`, `impact` and `config`; run `testotter <command> --help` for their options. Exit codes: `0` ok, `1` findings, `2` configuration error.

## Next steps

- Generating the managed tests with an agent: [generating-tests.md](generating-tests.md).
- Writing specs: [spec-format.md](spec-format.md). How tests are written: [steering.md](steering.md). Integration specs: [drivers-and-probes.md](drivers-and-probes.md).
- `testotter.yaml`, the `testotter { }` DSL and the CLI options: [configuration.md](configuration.md).
- Every lint and guardrail rule: [rules.md](rules.md). Error codes and their fixes: [errors.md](errors.md). Common questions: [faq.md](faq.md).
- Writing an extension: [extensions.md](extensions.md). Using Testotter inside an organization: [private-environments.md](private-environments.md).
