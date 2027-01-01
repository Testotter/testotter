# Testotter error codes

Every error Testotter reports is a `TestotterException` with a code `TOE-nnn`, a message and a hint (LLD §17). The CLI prints them as

```
error: <message> [TOE-nnn]
hint: <hint>
```

and exits with `3` for `TOE-401` and `2` for every other code (LLD §27.1). The Gradle plugin fails the task with the same message and hint.

The first digit is the area: `1` lock and baseline files, `2` steering, `3` language adapter, `4` policy and audit, `5` coverage and reports, `6` configuration and extensions, `7` engine operations, `8` agent adapters, `9` generation.

Gradle task names appear in some hints; the CLI equivalents are `testotter generate`, `testotter coverage` and `testotter baseline`.

| Code | Error |
|------|-------|
| [TOE-101](#toe-101) | unsupported lock or baseline format version |
| [TOE-102](#toe-102) | malformed lock or baseline file |
| [TOE-103](#toe-103) | lock or baseline file cannot be read or written |
| [TOE-201](#toe-201) | invalid steering file |
| [TOE-202](#toe-202) | steering file or pack cannot be read |
| [TOE-301](#toe-301) | subject, driver, probe or fixtures class not found |
| [TOE-302](#toe-302) | Java source cannot be read or parsed |
| [TOE-303](#toe-303) | no managed test class name for an integration spec |
| [TOE-401](#toe-401) | denied by a policy enforcer |
| [TOE-402](#toe-402) | a required audit sink failed |
| [TOE-501](#toe-501) | test report cannot be read or parsed |
| [TOE-502](#toe-502) | coverage below threshold |
| [TOE-503](#toe-503) | malformed `coverage.json` |
| [TOE-504](#toe-504) | a required report sink failed |
| [TOE-601](#toe-601) | invalid configuration file |
| [TOE-602](#toe-602) | invalid front-end configuration override |
| [TOE-603](#toe-603) | configuration file cannot be read |
| [TOE-611](#toe-611) | extension enablement cannot be applied |
| [TOE-612](#toe-612) | two extensions share an ID |
| [TOE-613](#toe-613) | extension does not support this SPI version |
| [TOE-614](#toe-614) | extension cannot be loaded or initialised |
| [TOE-701](#toe-701) | no language adapter for `language` |
| [TOE-702](#toe-702) | `lock` names an unknown spec or clause |
| [TOE-703](#toe-703) | project files cannot be read or written |
| [TOE-801](#toe-801) | invalid agent adapter setting |
| [TOE-802](#toe-802) | no price for the model |
| [TOE-901](#toe-901) | invalid generation request or setting |
| [TOE-902](#toe-902) | a file of the generation context cannot be read |
| [TOE-903](#toe-903) | a prompt template cannot be rendered |
| [TOE-904](#toe-904) | no agent adapter can run the generation |
| [TOE-905](#toe-905) | generation is not available: no generation service or no generation class path |
| [TOE-906](#toe-906) | two specs generate the same managed test class |
| [TOE-907](#toe-907) | google-java-format cannot run in this JVM |
| [TOE-908](#toe-908) | a file of the generation run cannot be written |
| [TOE-909](#toe-909) | two clauses of a spec give the same test method name |
| [TOE-920](#toe-920) | no system Java compiler |
| [TOE-921](#toe-921) | JUnit Platform cannot run the generated tests |
| [TOE-922](#toe-922) | class output directory cannot be cleaned or written |
| [TOE-930](#toe-930) | an extension guardrail rule failed |

## TOE-101

A lock file (`testotter/locks/**.lock.json`) or the baseline (`verify.orphans.baseline`) has a `format` this Testotter version does not read (LLD §11).

- Hint (lock): run testotterGenerate --relock (Phase 2), or delete the lock file and regenerate the spec's tests.
- Hint (baseline): recreate the baseline with testotterBaseline.

## TOE-102

A lock or baseline file is not valid JSON, or a field is missing or has the wrong type (LLD §11). The message names the file and the field.

- Hint: restore the file from version control, or delete it and run testotterGenerate.

## TOE-103

A lock or baseline file, or its directory, cannot be read or written.

- Hint: check that the file and its directory are readable and writable.

## TOE-201

A steering file has invalid front matter or structure (LLD §7.1). The message lists every problem with its line.

- Hint: fix the steering file; the format is described in LLD §7.1.

## TOE-202

A file of a steering directory or a steering pack cannot be read (LLD §23.5).

- Hint: check that the file exists and is readable.

## TOE-301

The Java adapter cannot find a class a spec names (LLD §9.4): the `subject` is not a class of the main sources, or `driver` / `probes` / `fixtures` are not `@TestotterDriver` / `@TestotterProbe` / `@TestotterFixtures` classes of the support sources.

- Hint (subject): set 'subject' to the fully qualified name of a class in the main sources (lint TOL005).
- Hint (driver, probes, fixtures): set 'driver', 'probes' and 'fixtures' to names of @TestotterDriver, @TestotterProbe and @TestotterFixtures classes in the support sources (lint TOL006).

## TOE-302

A Java source file cannot be read or parsed (LLD §9).

- Hint: fix the Java source so that it compiles.

## TOE-303

The Java adapter cannot name the managed test class of an integration spec without `testClass` (LLD §9.1): `generate.integrationPackage` is not set or is not a valid Java package name, the spec is not below a spec root, or a directory below the spec root or the file name gives no valid Java name (`my-dir`, `new`, `2fa.md`). `generate` stops before any agent call; lint reports the same spec as TOL015.

- Hint: set 'testClass' in the spec's front matter, or generate.integrationPackage in testotter.yaml to a package and the spec directories and file name to valid Java names (lint TOL015).

## TOE-401

A `PolicyEnforcer` denied the configuration of an operation, or an agent call (LLD §28). The message names the enforcer and its reason. The denial is written to the audit log. The CLI exits with `3`.

- Hint: change the configuration, or the settings of policy extension `<id>`; a denial cannot be overridden.

## TOE-402

An audit sink marked `required: true` failed to write a record (LLD §28.2). The operation stops; when it was already failing, this error is attached to it.

- Hint: fix the sink, or remove `required: true` from extensions.`<id>`.settings.

## TOE-501

A test report (Open Test Reporting XML) cannot be read or parsed (LLD §13).

- Hint: rerun the test task; delete its report directory if the problem stays.

## TOE-502

Coverage is below `coverage.minPassing` or `coverage.minStrong` (LLD §13). The message lists each breached threshold with the ratio and the minimum. The CLI reports breaches as a failed result (exit `1`).

- Hint: add or fix the tests of the clauses below L2 (or L3), or lower the threshold.

## TOE-503

`coverage.json` is malformed or has another format (LLD §11.3).

- Hint: rerun testotterCoverage to write the document again.

## TOE-504

A report sink marked `required: true` failed (LLD §23.6).

- Hint: fix the sink, or remove `required: true` from extensions.`<id>`.settings.

## TOE-601

`testotter.yaml` (or the file given with `--config`) is not valid: invalid YAML, an unknown key, a wrong type or an unsupported `testotter` format (LLD §26). The message lists every problem with its line.

- Hint: fix the listed keys; LLD §26.1 lists every key of format 1.

## TOE-602

A configuration override from a front end (Gradle DSL, CLI) has an unknown key or a wrong type (LLD §26.3).

- Hint: fix the option; LLD §26.1 lists every key and its type.

## TOE-603

The configuration file cannot be read. A missing `testotter.yaml` is not an error (the defaults apply), but a missing file given with `--config` is.

- Hint: check that the file exists and is readable.

## TOE-611

`extensions.enabled` names an extension that is not on the extension class path, `extensions.disabled` names a mandatory built-in extension, or an extension is in both lists (LLD §24.1).

- Hint: fix extensions.enabled and extensions.disabled in testotter.yaml.

## TOE-612

Two running extensions of one SPI have the same ID (LLD §24.1).

- Hint: remove one of the extensions from the extension class path.

## TOE-613

An extension's `spiRange()` does not include this `testotter-spi` version, or is invalid (LLD §24.1).

- Hint: use an extension version built for this Testotter version.

## TOE-614

An extension cannot be loaded by the `ServiceLoader`, or its `init` failed (LLD §24.1).

- Hint: check the extension and its settings in testotter.yaml.

## TOE-701

No running language adapter has the ID in `language` (LLD §25.2).

- Hint: set `language` in testotter.yaml to an installed adapter, or add the adapter.

## TOE-702

`lock` names a spec that does not exist or cannot be parsed, or a clause the spec does not have (LLD §25.2).

- Hint: check the spec path (relative to the project, with /) and clause ID.

## TOE-703

An engine operation cannot read or write a project file, such as a spec (LLD §25.2).

- Hint: check that the project files can be read and written.

## TOE-801

An agent adapter setting in `agent.generate.settings` (or `agent.review.settings`) is missing or invalid, for example no `model` or a `maxTokens` that is not a positive number (LLD §14.1).

- Hint: fix agent.generate.settings in testotter.yaml (LLD §14.1).

## TOE-802

The agent adapter has no price for the model: its built-in price table does not list it (`anthropic`) or it has no price table (`bedrock`), and the price settings are not set, so the cost of a call and the budget could not be computed (LLD §14.1, §10.8).

- Hint: set agent.generate.settings.inputUsdPerMTok and outputUsdPerMTok in testotter.yaml. For `bedrock` the hint names the model and region, and the prices come from [Amazon Bedrock pricing](https://aws.amazon.com/bedrock/pricing/) (on-demand, per million tokens, for your region and inference profile) or from your negotiated AWS prices:

```yaml
agent:
  generate:
    adapter: bedrock
    settings:
      model: global.anthropic.claude-opus-5-6
      region: eu-west-1
      inputUsdPerMTok: "<USD per million input tokens>"
      outputUsdPerMTok: "<USD per million output tokens>"
```

## TOE-901

A generation request or setting is invalid: `--spec` names a spec that does not exist or does not parse, `--clause` names a clause that none of the selected specs has (LLD §10.1), or a `generate.redact` pattern or `generate.contextAllowlist` glob is invalid (LLD §10.2).

- Hint: check --spec (spec paths relative to the project, with /), --clause and the generate settings in testotter.yaml.

## TOE-902

A file the generation context needs cannot be read, such as the spec's managed test class (LLD §10.2).

- Hint: check that the file exists and can be read.

## TOE-903

The language adapter's prompt template cannot be rendered: it has no `<!-- testotter:user -->` line, or a `{{placeholder}}` the renderer does not know (LLD §10.3).

- Hint: the language adapter ships a broken template; report it to its maintainers (LLD §10.3).

## TOE-904

Generation needs an agent adapter: `agent.generate.adapter` is not set, or names an adapter that is not on the generation class path (`testotterGenerator` in Gradle, `lib/generate/` and `--extensions-dir` in the CLI) or is disabled (LLD §10.5, §24).

- Hint: set agent.generate.adapter (and its settings) in testotter.yaml to an adapter on the generation class path, such as anthropic, bedrock, claude-code or scripted.

## TOE-905

`generate` needs the generation pipeline, which is loaded only for generation, from its own class path (LLD §25.3). The CLI reads it from `lib/generate/` next to its own JARs (or the directory of the system property `testotter.generationClassPath`): the directory does not exist, or it holds no `GenerationService`. In Gradle, `testotterGenerate` runs in a worker JVM whose class path holds `testotterGenerator`; the plugin fills it with `testotter-generate`, so the error means that the configuration was changed, for example by a dependency substitution or exclusion. An application that embeds the engine passes the service with `EngineEnvironment.withGenerationService`; without one the engine reports this error.

- Hint: use the testotter distribution, whose lib/generate/ holds testotter-generate and the agent adapters, or set -Dtestotter.generationClassPath to such a directory. In Gradle, check that testotterGenerator resolves testotter-generate from your repositories (Maven Central). An embedding application passes a GenerationService with EngineEnvironment.withGenerationService.

## TOE-906

Two specs plan the same managed test class, so their generated tests would overwrite each other: both have the same `subject` and no `testClass`, or the same `testClass`. `generate` checks every spec before it calls an agent (LLD §10.1, §25.2).

- Hint: give one of the specs another testClass in its front matter.

## TOE-907

Generation formats every managed test class with google-java-format in process, and the formatter needs internal packages of the `jdk.compiler` module that the JVM does not export: it was started without `--add-exports=jdk.compiler/com.sun.tools.javac.<package>=ALL-UNNAMED` for `api`, `code`, `file`, `parser`, `tree` and `util`. The message names the flags that are missing (LLD §10.6).

- Hint: start the JVM with these flags: the testotter start script sets them (add them to JAVA_OPTS if you start the CLI another way), a Gradle worker or test task takes them as jvmArgs, an embedding application on its java command line.

## TOE-908

A file of the generation run cannot be written or deleted: a managed test class, a lock file, a report, a debug prompt or the agent's work directory `build/testotter/generate/work` (LLD §10.5–§10.7).

- Hint: check that the project and its build directory can be written.

## TOE-909

Two clauses of a spec give the same test method name. The Java adapter names each clause's test method after its title in lower camel case (`## REFUND-001 Full refund` → `fullRefund`), so titles that differ only in punctuation or case collide. `generate` checks every spec before it calls an agent; `testotter lint` reports the same problem as TOL016 (LLD §9.1).

- Hint: give the clauses different titles; testotter lint reports this as TOL016.

## TOE-920

Generation compiles the generated tests in process with the system Java compiler (`javax.tools`), and the running Java has none: it is a JRE, not a JDK (LLD §9.5).

- Hint: run Gradle or the testotter CLI on a JDK 21+, not a JRE.

## TOE-921

The Java adapter runs generated tests with the JUnit Platform Launcher of the test runtime class path, and `org.junit.platform.launcher.core.LauncherFactory` cannot be loaded from it, or the platform fails to run, for example because no test engine is on it (LLD §9.5). The Gradle plugin adds both to the `testotterTest` runtime class path (LLD §16.2).

- Hint: put org.junit.platform:junit-platform-launcher and a JUnit engine of the same JUnit release on the test runtime class path.

## TOE-922

The class output directory of generation (`build/testotter/generate/classes` by default) cannot be deleted, created or written, for example because a file is in its place or another process holds a file in it (LLD §9.5).

- Hint: check that the directory is writable and no other process holds files in it.

## TOE-930

An extension guardrail rule threw an exception or returned `null` while `testotterGenerate` checked a generated file, so the unit stops: the agent cannot fix a broken rule (LLD §23.4). The message names the rule and the extension.

- Hint: fix or disable the extension; its TCK contract (`GuardrailRuleContract`) shows the failing check.
