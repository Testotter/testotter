# Generating tests (release 0.2)

From release 0.2, an agent writes the managed tests for you. `testotterGenerate` (Gradle) or `testotter generate` (CLI) asks the configured agent for one test per clause, checks the answer with [guardrails](rules.md#guardrails), compiles it and runs it, and writes only tests that pass. Then the lock records them, so `check` and `testotter verify` work as in the [manual workflow](getting-started.md). The build itself never calls an agent: generation runs only when you start it.

Read [Getting started](getting-started.md) first: specs, managed tests, locks and `check` work the same way here. Two example projects walk through the whole workflow with the `scripted` agent: [`examples/payments-unit`](../examples/payments-unit) (unit level, with a private extension) and [`examples/payments-integration`](../examples/payments-integration) (drivers, probes and fixtures against LocalStack).

Requirements: as for the manual workflow (JDK 21 or newer; Gradle 8.10 or newer, running on JDK 21 or newer), plus access to an agent, unless you use the `scripted` agent.

## 1. Configure the agent

The agent is set in `testotter.yaml` or in the `testotter { }` DSL. Each adapter has its own settings ([LLD §14.1](LLD.md#141-adapters-phase-1)):

| Adapter | Calls | Required settings | Credential |
|---|---|---|---|
| `anthropic` | the Anthropic Messages API | `model` | `anthropic.apiKey`, from the variable `ANTHROPIC_API_KEY` |
| `bedrock` | Amazon Bedrock (`Converse`) | `model`, `region`, `inputUsdPerMTok`, `outputUsdPerMTok` | `aws.default`: the AWS default credential chain (environment, profile, SSO, web identity) |
| `claude-code` | the Claude Code CLI on your `PATH` | `model` | the CLI's own login |
| `scripted` | nothing: it reads canned answers from files | none (`dir`, default `src/test/resources/scripted`) | none |

```yaml
# testotter.yaml
testotter: 1
agent:
  generate:
    adapter: anthropic
    settings:
      model: "<model ID>"
  budget:
    maxCostUsd: 5.0
```

The same in `build.gradle.kts` (DSL values override the file):

```kotlin
testotter {
    agent {
        generate { adapter = "anthropic"; settings.put("model", "<model ID>") }
        budget { maxCostUsd = 5.0 }
    }
}
```

Credentials are never written to `testotter.yaml`. The `env` provider reads a credential name from an environment variable: `anthropic.apiKey` becomes `ANTHROPIC_API_KEY` ([LLD §23.7](LLD.md#237-credentialprovider)). The `aws` provider resolves `aws.default` and `aws.profile.<name>` through the AWS SDK.

What the agent sees is limited by `generate.contextAllowlist` and `generate.redact` ([LLD §10.2](LLD.md#102-context-builder)): the spec, the steering, the subject's signatures and Javadoc, and the support code, never method bodies unless the spec asks for them. Budgets (`agent.budget`) stop the run before a call would exceed them. Every key is in the [configuration reference](configuration.md).

### Steering packs and extensions

Steering packs add rule sets to every prompt, and their lint rules are guardrail G012 ([Steering](steering.md)). Private extensions (policies, audit, redaction, guardrails, steering sources) are JARs on the extension class path ([Extensions](extensions.md)). In Gradle, both are dependencies, by coordinate or as a local file:

```kotlin
dependencies {
    testotterSteering("io.github.testotter.steering:aws-integration:<version>")  // Maven Central from 0.3
    testotterSteering(files("libs/my-pack.jar"))
    testotterExtensions("com.acme:acme-testotter:1.0")
    testotterExtensions(files("libs/acme-testotter.jar"))
}
```

An extension runs only when `testotter.yaml` lists its ID under `extensions.enabled`. With the CLI, `steering.packs` lists pack JAR paths and `--extensions-dir` names a directory of extension JARs.

## 2. Generate

### Gradle

```
$ ./gradlew testotterGenerate
ACCEPTED specs/refund.md REFUND-001
ACCEPTED specs/refund.md REFUND-002
Testotter generate: 2 accepted, 0 ambiguous, 0 failed, 0 skipped, 0 blocked; 3400 tokens, $0.02
```

The plugin resolves the generation modules into the `testotterGenerator` configuration, the generation module, the configured built-in adapter and the AWS credential provider, all at the plugin's version from Maven Central. Only `testotterGenerate` resolves it; `check` never does. The task runs in a separate JVM on the project's Java toolchain, with the JVM flags that google-java-format needs (it formats every managed class).

Options:

| Option | Effect |
|---|---|
| `--spec=<path>` | only this spec; repeatable |
| `--clause=<ID>` | only this clause; repeatable |
| `--force` | regenerate clauses that are up to date |
| `--tdd` | generate failing (red) tests for pending clauses ([LLD §5.5](LLD.md#55-pending-clauses-tdd)) |
| `--strict` | fail the task if a clause is ambiguous, failed, blocked by policy or skipped by the budget |
| `--plan` | plan and render the prompts, call no agent, write only the report |
| `--debug-prompts` | keep every prompt and answer under `build/testotter/generate/prompts/` |

The dry-run option is called `--plan` in Gradle, because Gradle reads `--dry-run` as its own option and would skip every task. The CLI calls it `--dry-run`.

`./gradlew testotterGenerate check` generates, then checks what it wrote, in one build.

### CLI

The distribution (`testotter-<version>.zip` from the [GitHub release](https://github.com/Testotter/testotter/releases)) contains the generation modules in `lib/generate/`. Only `testotter generate` loads them. Pass the class path of your compiled classes and test dependencies (JUnit, AssertJ, `testotter-junit`):

```
$ testotter generate --classpath build/classes/java/main:libs/junit-jupiter.jar:…
```

`testotter generate` takes the same options as the task, with `--dry-run` instead of `--plan`, `--runtime-classpath` when the tests run on another class path than they compile on, and `--format json`. Exit codes: `0` ok, `1` strict failures, `2` configuration error, `3` blocked by policy.

## 3. Read the outcome

Every clause ends in one status:

| Status | Meaning | What to do |
|---|---|---|
| `ACCEPTED` | the test passed every check and was written and locked | review and commit it |
| `AMBIGUOUS` | the agent asked questions instead of answering | answer them in the spec, then generate again |
| `FAILED` | no attempt passed guardrails, compilation or the run (`agent.maxAttempts`, default 3) | read the feedback, adjust the spec or the support code |
| `SKIPPED` | up to date, a dry run, or the budget was spent | `--force`, or raise the budget |
| `BLOCKED_BY_POLICY` | a policy extension denied the call | ask whoever owns the policy |

`build/testotter/generate/report.md` and `report.json` list every clause with its questions or last feedback, tokens and cost. Without `--strict`, ambiguous and failed clauses do not fail the build, so one run can make progress on many specs. Use `--strict` in CI bots.

Nothing is written for a clause that is not accepted. Clauses of other specs, and the methods of other clauses in the same class, stay byte-identical.

## 4. Commit and check

Review the generated tests like any other code, then commit the spec, the managed tests and the lock files together. `./gradlew check` or `testotter verify` keeps them in sync from then on. When a spec, the subject or the steering changes, `verify` reports the clause, and `testotterGenerate` (or a hand edit and `testotterLock`) brings it back.

## Integration specs

An integration spec (`level: integration`) names a driver, probes and fixtures from `src/testotterSupport/java` instead of a subject ([Drivers, probes and fixtures](drivers-and-probes.md) explains how to write them):

```markdown
---
testotter: 1
level: integration
driver: shipments-api          # @TestotterDriver("shipments-api")
probes: [shipment-events]      # @TestotterProbe("shipment-events")
fixtures: [shipping-data]      # @TestotterFixtures("shipping-data")
---
```

- **Fixtures** hold known-good test data that works against the real services, as constants of a class annotated `@TestotterFixtures`. The agent sees their full source and references the constants; it never copies their values. Changing a value makes the clauses of the specs that use it `INPUTS_CHANGED`. Keep secrets in credential providers, not in fixtures.
- **Class name.** Set `testClass` in the front matter, or `generate.integrationPackage` in `testotter.yaml` (Gradle: `generate { integrationPackage = "…" }`). Then `specs/shipments/shipment-api.md` with `integrationPackage: org.myservice.integ` generates `org.myservice.integ.shipments.ShipmentApiSpecTest` in `src/testotterIntegrationTest/java`. Spec directories and file names must give valid Java names; lint reports those that do not (TOL015). Moving or renaming the spec renames the class: generation then skips the spec until you rename the managed class or set `testClass` to its old name.
- **Dependencies.** Drivers, probes and fixtures compile with `testotterSupportImplementation` dependencies (an SDK, Testcontainers). Libraries that only the tests use go to `testotterIntegrationTestImplementation` (AssertJ, Awaitility): `testotterGenerate` compiles and runs generated integration tests on the `testotterIntegrationTest` class paths.
- Integration tests are compiled but not run during generation, unless `generate.runIntegration: true` and the environment is up ([LLD §9.5](LLD.md#95-java-adapter-compile-and-run-used-only-by-testotter-generate)).

## Try it without an agent

The `scripted` adapter answers from files, so you can try the workflow, or test it in CI, without an LLM. Configure it with a directory of answers:

```yaml
agent:
  generate:
    adapter: scripted
    settings:
      dir: scripted
```

Each answer is `scripted/<clause IDs>.<attempt>.json`, for example `scripted/REFUND-001+REFUND-002.1.json` for the first attempt at the unit with both refund clauses. The file holds `{"response": …, "usage": {…}}`, where `response` is the answer an LLM would give ([LLD §10.3](LLD.md#103-prompt-and-response-contract), [§14.1](LLD.md#141-adapters-phase-1)). The release smoke test runs this way.

## Embedding the engine

An application that calls `TestotterEngine.generate` itself must put the generation modules on its class path, pass a `GenerationService` with `EngineEnvironment.withGenerationService`, and start its JVM with `--add-exports=jdk.compiler/com.sun.tools.javac.<package>=ALL-UNNAMED` for `api`, `code`, `file`, `parser`, `tree` and `util` ([LLD §10.6](LLD.md#106-merge-and-write), [§25](LLD.md#25-engine-api-testotter-engine)). Without the flags, generation fails with [TOE-907](errors.md#toe-907).
