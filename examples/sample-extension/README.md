# Sample private extension (Acme)

A private Testotter extension for the fictional organisation Acme (plan T10.6, LLD §23, §24, §29). It
shows how an organisation adds its own rules without changing the core: one extension per SPI, each
tested with its TCK contract from `testotter-tck`.

The module is built and tested with the repository (`./gradlew :sample-extension:build`); the JAR is
`build/libs/sample-extension.jar`, which [payments-unit](../payments-unit) enables. It is never
published. A real organisation builds the same classes in its own project. That project depends on
`io.github.testotter:testotter-spi` as `compileOnly`, because the CLI or the Gradle plugin provides
the SPI, and on `io.github.testotter:testotter-tck` for its tests.

## Extensions

| ID | SPI | Behaviour |
|----|-----|-----------|
| `acme-model-policy` | `PolicyEnforcer` | Allows agent calls to one model only: the setting `model`, by default `acme-approved-model`. Any other model, or none, is denied right before the call: `testotter generate` fails with `TOE-401` (CLI exit code 3), and the audit gets a `denied` record. The configuration itself is always allowed, so lint, verify and coverage never depend on the generate settings. |
| `acme-audit` | `AuditSink` | Appends one tab-separated line per agent call to the setting `file` (default `build/acme-audit/audit.tsv`). A relative path is resolved against the project directory. The columns are timestamp, operation, outcome, adapter, model, clause IDs, redactions, input tokens, output tokens, cost in USD and denial reason. No prompt, response or file content is written. |
| `acme-redaction` | `ContextPolicy` | Replaces Acme customer IDs (`ACME-CUST-` and six digits) with `[REDACTED]` in everything sent to an agent. The redaction count of the audit records includes it. |
| `acme-guardrails` | `GuardrailRule` | `X-ACME-001`: a generated test must not name an Acme internal host (`*.acme.internal`). Tests reach environments through drivers and probes, and the agent gets each violation back as feedback. |
| `acme-steering` | `SteeringSource` | Adds the rule set `acme-conventions` (`src/main/resources/acme-steering/`) at the pack layer, for every spec. |

The guardrail rule is in a package of its own. The TCK checks that no class in a rule's package uses
file, network or process APIs, and the audit sink writes files.

## Enabling it

Put the JAR on the extension class path: `--extensions-dir` for the CLI, the `testotterExtensions`
configuration in Gradle. Then list the IDs in `testotter.yaml`:

```yaml
extensions:
  enabled: [acme-model-policy, acme-audit, acme-redaction, acme-guardrails, acme-steering]
  acme-model-policy: { settings: { model: acme-approved-model } }
  acme-audit: { settings: { file: build/acme-audit/audit.tsv } }
```

Enabling `acme-steering` changes the steering of every clause, and with it each clause's
`steeringHash`. `verify` then reports every locked clause as `INPUTS_CHANGED` until it is generated
again (or the change is accepted with `lock`).

## Tests

- **TCK contracts:** one `*ContractTest` per extension.
- **Unit tests:** the behaviour of each extension.
- **`SampleExtensionAcceptanceTest`:** runs the installed `testotter` CLI (`:testotter-cli:installDist`)
  in a copy of `src/test/resources/sample-project`, with the built JAR in `--extensions-dir`. The test
  checks two things:
  - A model other than the allowed one ends with exit code 3.
  - The audit counts one more redaction when `acme-redaction` is enabled.
