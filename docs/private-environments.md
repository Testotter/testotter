# Adopting Testotter in private environments

Testotter is built to run inside organizations with their own artifact repositories, model access, secret stores, policies and audit requirements. It contains no organization-specific code. Everything specific to your environment goes into **private extensions**: JARs you build against the public SPI and enable by ID. This page shows how to set that up and how to keep upgrades cheap. The design background is in the [HLD](HLD.md#adopting-testotter-in-private-environments).

## Principles

| Practice | Why |
|----------|-----|
| Consume the released artifacts through your artifact mirror | normal third-party intake; licence attribution comes with the package; upgrades change one version |
| Put all organization-specific behaviour in private extension artifacts | a clean boundary between public and private code; upgrades never touch private code |
| Need a fix before upstream releases it? Build a private patch release from the upstream tag (`0.3.1-acme.1`), pin it, and drop it when the fix is released | as fast as editing a copy, without permanent divergence |
| Missing an extension point? Propose it upstream; until then vendor the module **unmodified**, with its upstream version recorded | cherry-picked copies drift |
| Run every private extension's TCK contract on every Testotter upgrade | incompatibilities show up before rollout |

Copying small, stable snippets with their licence headers is fine. Copying modules and changing them in place is not.

## 1. Artifacts from your mirror

Testotter is published to the Gradle Plugin Portal (the plugin) and Maven Central (everything else). Point both at your mirror:

```kotlin
// settings.gradle.kts
pluginManagement {
    repositories {
        maven("https://artifacts.acme.internal/gradle-plugins")
    }
}
dependencyResolutionManagement {
    repositories {
        maven("https://artifacts.acme.internal/maven")
    }
}
```

The plugin resolves `testotter-junit`, the JUnit dependencies, steering packs and, for `testotterGenerate` only, the generation modules (`testotter-generate`, the configured agent adapter, `testotter-credentials-aws`) from the project's repositories, at the plugin's version. The mirror therefore needs the `io.github.testotter` group and its dependencies. `check` never resolves the generation modules.

For other build systems, mirror the CLI distribution (`testotter-<version>.zip` from the GitHub release) or embed `testotter-engine`.

## 2. One private extension artifact

Build one JAR (or a few) with your organization's extensions, as in [Writing an extension](extensions.md). [`examples/sample-extension`](../examples/sample-extension) is a complete example for the fictional organization Acme:

| Need | SPI | Example |
|------|-----|---------|
| only approved models | `PolicyEnforcer` | `acme-model-policy` allows one model |
| audit trail in your format or system | `AuditSink` | `acme-audit` writes tab-separated lines |
| redact customer data and internal identifiers | `ContextPolicy` | `acme-redaction` redacts `ACME-CUST-` numbers |
| house rules for generated tests | `GuardrailRule` | `acme-guardrails` forbids internal host names (`X-ACME-001`) |
| shared team conventions | `SteeringSource` or a steering pack | `acme-steering` adds the `acme-conventions` rule set |
| secrets from your vault | `CredentialProvider` | resolve `acme.*` names from your secret store |
| an internal model gateway | `AgentAdapterFactory` | an adapter that calls the gateway |
| results in your dashboards | `ReportSink` | publish `verify.json` and `coverage.json` |

Then, in every project:

```kotlin
dependencies {
    testotterExtensions("com.acme:acme-testotter:1.4.0")
}
```

```yaml
# testotter.yaml
extensions:
  enabled: [acme-model-policy, acme-audit, acme-redaction, acme-guardrails, acme-steering]
  acme-model-policy:
    settings: { model: "<approved model ID>" }
  acme-audit:
    settings: { required: "true" }
```

Extensions run only when enabled. An enabled ID that is missing from the class path fails the build ([`TOE-611`](errors.md#toe-611)), so a project cannot silently lose its policy.

To roll the same setup out to many projects, write a small convention plugin that applies `io.github.testotter`, adds the extension dependency and sets the `testotter { }` DSL.

## 3. Model access and credentials

- **Bedrock:** the `bedrock` adapter uses the AWS default credential chain (environment, profile, SSO, web identity) through the `aws` credential provider. Set `region`, `model` and the prices (`inputUsdPerMTok`, `outputUsdPerMTok`) in `agent.generate.settings`.
- **A model gateway:** write an `AgentAdapterFactory` that calls it, and enable its ID as `agent.generate.adapter`.
- **Secrets:** adapters ask the credential chain for names, never environment variables directly. A `CredentialProvider` for your secret store replaces environment variables; the `env` provider can map names to your variable names (`extensions.env.settings`).
- **Remove what you don't allow:** `extensions.disabled: [anthropic, claude-code]` switches off built-in adapters, so no project can select them.

## 4. What leaves the machine

Only `generate` talks to an agent. `lint`, `verify`, `coverage`, `lock` and `check` are deterministic and never call an agent or read credentials, so CI gates need no model access.

During generation:

- The agent sees the spec's clauses, the effective steering, the subject's public signatures and Javadoc (method bodies only with `contextBodies: true`), the support API, the fixtures source and the existing managed test class. Nothing else of your code.
- `generate.contextAllowlist` limits which files may be read at all; a file outside it blocks the unit.
- Built-in redaction replaces AWS keys, private key blocks and `secret`/`password`/`token` values; `generate.redact` adds your patterns; `ContextPolicy` extensions add more, or block a context entirely.
- Prompts are written to disk only with `--debug-prompts`.

## 5. Policy and audit

- **Policy:** every enabled `PolicyEnforcer` must allow the configuration of each operation and each agent call. The first denial stops the operation with [`TOE-401`](errors.md#toe-401) (CLI exit `3`) and is audited. There is no override flag: a denial is resolved by changing the configuration or the policy.
- **Audit:** the built-in `audit-file` sink appends one JSON line per agent call and denial to `build/testotter/audit/audit.jsonl` (user, project, clauses, adapter, model, context files, redaction count, tokens, cost, outcome; no prompt or response bodies). Add your own `AuditSink`, and set `required: "true"` in its settings where unaudited calls are not acceptable: a failing required sink stops the operation ([`TOE-402`](errors.md#toe-402)).
- The audit user is the OS user (`user.name`).

## 6. Upgrades

- `spiRange()` of each extension names the SPI versions it supports. Before 1.0, a minor release may change the SPI, so pin the minor version: `[0.3,0.4)`. An extension whose range does not contain the running release fails with [`TOE-613`](errors.md#toe-613).
- On every upgrade, rebuild your extensions against the new `testotter-spi` and run their contract tests with the new `testotter-tck` before rolling out.
- A new release can change prompt templates and steering packs. Their IDs and hashes are inputs of every clause, so after an upgrade `verify` may report `INPUTS_CHANGED` (a warning by default). Regenerate at your own pace; nothing fails unless you set `verify.inputsChanged: fail`.
