# Configuration

Testotter reads `testotter.yaml` at the project root. Every key is optional except the format version, and the Gradle DSL `testotter { }` and CLI options can override any of them. The normative definition is [LLD §26](LLD.md#26-configuration-testotteryaml).

```yaml
testotter: 1
specs: [specs]
agent:
  generate:
    adapter: anthropic
    settings: { model: "<model ID>" }
  budget: { maxCostUsd: 5 }
generate:
  integrationPackage: org.acme.integ
verify:
  inputsChanged: fail
extensions:
  enabled: [acme-audit]
  acme-audit:
    settings: { required: "true" }
```

## Where values come from

1. Built-in defaults (the table below).
2. `testotter.yaml`, or the file given with `--config` (CLI) or `configFile` (Gradle).
3. Front-end overrides: the Gradle DSL, or CLI options.
4. Policy extensions check the result ([Adopting in private environments](private-environments.md#5-policy-and-audit)). They may reject a configuration, never change it.

`testotter config` and `./gradlew testotterConfig` print the effective value of every key and where it came from:

```
agent.budget.maxCostUsd = 5  # testotter.yaml:7
agent.maxAttempts = 3  # default
specs = [specs]  # default
```

The file is checked strictly. An unknown key, a duplicate key, a wrong type (`maxTokens: "5"` is a string, not a number) or a value out of range stops every operation with [`TOE-601`](errors.md#toe-601), which lists every problem with its line. Credentials never go into the file: see [credentials](#credentials).

## Keys

<!-- The Key, Type and Default columns are generated from the schema by ConfigReferenceTest
     (testotter-engine); ./gradlew :testotter-engine:test -Ptestotter.updateDocs=true rewrites them.
     Edit only the Description column. -->
<!-- config-keys:start -->
| Key | Type | Default | Description |
|---|---|---|---|
| `testotter` | integer ≥ 1 | `1` | The format version of the file. Required, and `1` is the only version. |
| `specs` | list of strings | `[specs]` | The spec roots, relative to the project. Every `**/*.md` file below a root with the front matter key `testotter` is a spec ([Spec format](spec-format.md)). |
| `language` | string | `java` | The language adapter. Phase 1 ships `java`. |
| `layout.mainSources` | list of strings | `[src/main/java]` | The production sources (CLI only: Gradle takes every `layout` value from its source sets). Subjects are looked up here. |
| `layout.supportSources` | list of strings | `[src/testotterSupport/java]` | The developer-owned support sources: drivers, probes, fixtures and helpers ([Drivers, probes and fixtures](drivers-and-probes.md)). |
| `layout.managedTests.unit` | string | `src/testotterTest/java` | The root of the managed unit tests, which Testotter writes and locks. |
| `layout.managedTests.integration` | string | `src/testotterIntegrationTest/java` | The root of the managed integration tests. |
| `layout.handWrittenTests` | list of strings | `[src/test/java]` | Hand-written test sources. Their tests are recorded in the baseline; new untraced tests fail `verify` (see `verify.orphans`). |
| `steering.packs` | list of strings | `[]` | Steering packs: JAR paths for the CLI, artifact coordinates for Gradle (added to `testotterSteering`). See [Steering](steering.md#built-in-packs). |
| `steering.dirs` | list of strings | `[testotter/steering]` | Directories of the project's own rule sets, later directories after earlier ones. |
| `agent.generate.adapter` | string | none | The agent adapter that generates tests: `anthropic`, `bedrock`, `claude-code`, `scripted`, or the ID of an extension. Without it, `generate` fails with `TOE-904`. |
| `agent.generate.settings` | map of strings | `{}` | The adapter's settings, such as `model` ([Generating tests](generating-tests.md#1-configure-the-agent)). |
| `agent.review.adapter` | string | none | Reserved for the semantic reviewer of Phase 2; not used yet. |
| `agent.review.settings` | map of strings | `{}` | Reserved for the semantic reviewer of Phase 2; not used yet. |
| `agent.budget.maxCostUsd` | number ≥ 0 | `5` | The most one `generate` run may spend, in US dollars. A call that could exceed it is not made; its clauses are `SKIPPED`. |
| `agent.budget.maxTokens` | integer ≥ 1 | `2000000` | The most input plus output tokens of one `generate` run. |
| `agent.budget.maxClauses` | integer ≥ 1 | `200` | The most clauses one `generate` run sends to the agent. |
| `agent.maxAttempts` | integer ≥ 1 | `3` | Attempts per generation unit. After a guardrail, compile or test failure the agent gets the problems as feedback and tries again. |
| `generate.contextAllowlist` | list of strings | `[src/main/java/**, src/testotterSupport/java/**]` | Globs of the files the agent's context may contain. A needed file outside them stops the unit as `BLOCKED_BY_POLICY`. |
| `generate.redact` | list of strings | `[]` | Java regular expressions whose matches are replaced by `[REDACTED]` in everything sent to the agent, in addition to the built-in patterns for keys and secrets. |
| `generate.runIntegration` | boolean | `false` | `true` also runs generated integration tests during generation (the environment must be up); otherwise they are compiled only. |
| `generate.maxTimeoutSeconds` | integer ≥ 1 | `30` | The largest timeout a generated test may use ([G005](rules.md#g005-bounded-timeouts)), and the timeout of each test run during generation. |
| `generate.integrationPackage` | Java package name | none | The package of integration test classes for specs without `testClass`; directories below the spec root become sub-packages ([TOL015](rules.md#tol015-no-test-class-name)). |
| `verify.inputsChanged` | `warn` or `fail` | `warn` | Whether `INPUTS_CHANGED` (the subject, support code, steering or prompt template changed) fails `verify` or only warns. |
| `verify.orphans.baseline` | string | `testotter/baseline.json` | The baseline of hand-written tests that claim no clause, written by `testotterBaseline` / `testotter baseline`. |
| `verify.orphans.failOnNew` | boolean | `true` | Whether a new hand-written test that claims no clause and is not in the baseline fails `verify`. |
| `verify.orphans.exclude` | list of strings | `[]` | Globs of hand-written test files that are never orphans, such as architecture tests. |
| `verify.pending.enabled` | boolean | `false` | Turns on pending clauses ([Spec format](spec-format.md#pending-clauses)). Off, pending markers are only checked by lint. |
| `coverage.minPassing` | number from 0 to 1 | `0.0` | The smallest share of clauses at coverage level L2 or higher (a locked test that passed); below it, `coverage` fails. |
| `coverage.minStrong` | number from 0 to 1 | `0.0` | The smallest share of clauses at level L3 (passing, and the test's strength verified); below it, `coverage` fails. In Phase 1 only integration clauses reach L3, so leave it at 0 for unit specs. |
| `coverage.cobertura` | boolean | `true` | Whether `coverage` writes `build/testotter/coverage/cobertura.xml`. |
| `coverage.html` | boolean | `true` | Whether `coverage` writes the HTML report `build/testotter/coverage/html/`. |
| `extensions.enabled` | list of strings | `[]` | IDs of the extensions that run besides the built-in ones. An enabled ID that is not on the extension class path is `TOE-611`. |
| `extensions.disabled` | list of strings | `[]` | IDs of built-in extensions to switch off, such as `report-html` or an agent adapter. The `default` context policy and the guardrails cannot be disabled. |
| `extensions.<id>.settings` | map of strings | `{}` | The settings passed to the extension `<id>` (kebab-case). `required: true` makes a failing report or audit sink stop the operation. |
<!-- config-keys:end -->

## Gradle DSL

The `testotter { }` block mirrors the file key by key, except that it has no `testotter` format key and no `layout` block (the source sets define the layout):

```kotlin
testotter {
    specs.from("specs")
    steering { packs.add("io.github.testotter.steering:junit-core:<version>") }
    agent {
        generate { adapter = "anthropic"; settings.put("model", "<model ID>") }
        budget { maxCostUsd = 5.0 }
        maxAttempts = 3
    }
    generate { integrationPackage = "org.acme.integ"; maxTimeoutSeconds = 30 }
    verify {
        inputsChanged = "fail"
        orphans { exclude.add("**/arch/**") }
    }
    coverage { minPassing = 0.9 }
    extensions {
        enabled.add("acme-audit")
        extension("acme-audit") { settings.put("required", "true") }
    }
    configFile = file("testotter.yaml")   // the default
}
```

- A DSL value wins over the file. A scalar overrides when it is set; a list or map overrides when it is not empty, so an empty DSL list keeps the file's value.
- Whole numbers are `Int`, decimals and ratios `Double`, settings `String` to `String`.
- In Java build scripts the `extensions` block is `getExtensionsBlock()`.

See [LLD §16.3](LLD.md#163-extension-dsl) for the full DSL.

## CLI options

Every command accepts these options after its name, for example `testotter verify --project-dir app`:

| Option | Meaning |
|--------|---------|
| `--project-dir <dir>` | the project; default the working directory |
| `--config <file>` | the configuration file, inside the project; default `testotter.yaml` |
| `--extensions-dir <dir>` | a directory of extension JARs; repeatable |
| `--classpath <path>` | the compile class path, for subjects that are not in the main sources and for generation |
| `--format text\|json` | the output format |

`testotter generate` adds `--runtime-classpath`. Exit codes: `0` ok, `1` the result failed, `2` usage or configuration error, `3` blocked by policy, `4` internal error ([errors](errors.md)).

## Credentials

Agent adapters ask a chain of credential providers for named credentials, such as `anthropic.apiKey` or `aws.default`, when they make a call. The built-in providers:

| Provider | Resolves |
|----------|----------|
| `env` | an environment variable named after the credential: `anthropic.apiKey` → `ANTHROPIC_API_KEY`; `extensions.env.settings` maps a name to another variable (`anthropic.apiKey: MY_KEY`) |
| `aws` | `aws.default` through the AWS default credential chain, `aws.profile.<name>` through a named profile; used by the `bedrock` adapter |

`env` is asked first. Organizations add their own providers, for example for a secret store ([Writing an extension](extensions.md#credentialprovider)). Deterministic operations (`lint`, `verify`, `coverage`, `lock`) never need credentials.
