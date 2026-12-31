# Payments: unit level

A small payments service whose refund policy is specified in Markdown and tested by generated unit
tests. It shows the whole workflow: write a spec, add support code, configure the agent and the
extensions, generate the tests, then keep them in sync with `check`.

The project also enables the [Acme sample extension](../sample-extension): a model policy, an audit
file, an extra redaction, a guardrail rule and a steering rule set. A real organisation ships the
same kind of rules in its own extension.

The generated test and its lock file are committed, so `./gradlew check` passes on a fresh clone.
The repository build regenerates them in CI and requires the same output
(`ExamplesFunctionalTest`).

## 1. Prerequisites

- JDK 21 or newer, and Gradle 8.10 or newer, running on JDK 21 or newer. This project has no
  Gradle wrapper of its own: run `gradle`, or `../../gradlew -p examples/payments-unit …` from the
  repository root.
- The Acme extension JAR: run `./gradlew :sample-extension:jar` once in the repository root. It
  writes `examples/sample-extension/build/libs/sample-extension.jar`, which `build.gradle.kts`
  names.
- The steering packs reach Maven Central with release 0.3. Until then, this build resolves only
  inside the repository build, which publishes them to a local staging repository.
- No LLM: the `scripted` agent answers from `scripted/`.

## 2. Write a spec

[`specs/refund-policy.md`](specs/refund-policy.md) describes `com.acme.payments.RefundPolicy` with
four clauses:

```markdown
---
testotter: 1
level: unit
subject: com.acme.payments.RefundPolicy
idPrefix: PAY
---
# Refund policy

## PAY-001 A refund inside the window is paid in full
- Given a payment of 100.00 EUR captured on 2026-12-01
- When 100.00 EUR are requested on 2026-12-20
- Then 100.00 EUR are refundable
```

Every `##` heading is a clause with a stable ID. The managed test class is named after the subject:
`com.acme.payments.RefundPolicySpecTest`, in `src/testotterTest/java`.

## 3. Support code

Test helpers live in `src/testotterSupport/java`. The agent sees their signatures and Javadoc and
uses them instead of inventing data. [`Payments`](src/testotterSupport/java/com/acme/payments/support/Payments.java)
builds captured payments. Unit specs need no drivers, probes or fixtures; see
[payments-integration](../payments-integration) for those.

The agent also sees the subject's signatures and Javadoc, never its method bodies
(`contextBodies: true` in the front matter changes that). It may use the types they refer to
(`Money`, `Payment`); guardrail G010 rejects any other production type.

## 4. Configure

[`build.gradle.kts`](build.gradle.kts):

| Setting | Where | What it does |
|---|---|---|
| plugin `io.github.testotter` | `plugins { }` | source sets `src/testotterTest/java` (managed unit tests), `src/testotterIntegrationTest/java` (managed integration tests), `src/testotterSupport/java` (support code); tasks wired into `check` |
| `testotterTestImplementation(...)` | `dependencies { }` | libraries of the managed tests (AssertJ); JUnit Jupiter and `testotter-junit` come with the plugin |
| `testotterSteering(...)` | `dependencies { }` | steering packs `junit-core` and `assertj`: guidance in the prompt, and lint rules that guardrail G012 enforces on every answer |
| `testotterExtensions(files(...))` | `dependencies { }` | the Acme extension JAR; a published extension is a coordinate instead |

A local JAR works for packs too: `testotterSteering(files("libs/my-pack.jar"))`. Steering files in
[`testotter/steering/`](testotter/steering) are the repository's own rules
(`payments.md`).

[`testotter.yaml`](testotter.yaml):

```yaml
agent:
  generate:
    adapter: scripted
    settings: { dir: scripted, model: acme-approved-model }
extensions:
  enabled: [acme-model-policy, acme-audit, acme-redaction, acme-guardrails, acme-steering]
```

- `acme-model-policy` allows only the model `acme-approved-model`. The scripted agent reports the
  model of its `model` setting, so that setting names the allowed model. Any other model ends
  `testotterGenerate` with `TOE-401`, and the clauses are `BLOCKED_BY_POLICY`.
- `acme-audit` appends one line per agent call to `build/acme-audit/audit.tsv`. A relative path is
  resolved against the project directory.
- `acme-redaction` replaces Acme customer IDs: the Javadoc of `RefundPolicy` holds one, and the
  prompt shows `[REDACTED]`.
- `acme-guardrails` rejects Acme internal hosts in tests (X-ACME-001).
- `acme-steering` adds the rule set `acme-conventions` to every prompt.

Every key can also be set in the `testotter { }` DSL, which wins over the file.

## 5. Generate

Delete the managed test and its lock to start from the spec alone:

```
$ rm src/testotterTest/java/com/acme/payments/RefundPolicySpecTest.java \
     testotter/locks/specs/refund-policy.md.lock.json
$ gradle testotterGenerate --debug-prompts
ACCEPTED specs/refund-policy.md PAY-001
ACCEPTED specs/refund-policy.md PAY-002
ACCEPTED specs/refund-policy.md PAY-003
ACCEPTED specs/refund-policy.md PAY-004
Testotter generate: 4 accepted, 0 ambiguous, 0 failed, 0 skipped, 0 blocked; 6780 tokens, $0.06
```

The first scripted answer names `wiki.acme.internal`. The Acme guardrail rejects it, and the
second prompt (`build/testotter/generate/prompts/specs/refund-policy.md/2.user.md`) sends the
violation back to the agent, which answers again. `build/testotter/generate/report.md` lists the
outcome per clause.

To use a real model, change the adapter in `testotter.yaml`, for example:

```yaml
agent:
  generate:
    adapter: anthropic          # the key comes from the variable ANTHROPIC_API_KEY
    settings: { model: "<model ID>" }
```

With the Acme policy enabled, set its `model` setting to that model ID too. Other adapters
(`bedrock`, `claude-code`) are listed in [Generating tests](../../docs/generating-tests.md).

## 6. Check and coverage

```
$ gradle check
Testotter coverage: 4 clause(s), L0 0, L1 0, L2 4, L3 0
```

`check` lints the spec, verifies that the managed tests still match the spec, the subject, the
support code and the steering, runs the managed tests and writes the coverage reports to
`build/testotter/coverage/` (`coverage.json`, `cobertura.xml`, `html/index.html`). It never calls
an agent.

When the spec changes, `testotterVerify` reports the clause; `gradle testotterGenerate`
regenerates only what changed. Commit the spec, the managed test and the lock file together.
