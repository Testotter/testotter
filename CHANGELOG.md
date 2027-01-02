# Changelog

Notable changes per release. The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/). Versions follow [Semantic Versioning](https://semver.org/). Before 1.0, `testotter-spi` and `testotter-tck` may change in a minor release, and every SPI change is listed here.

The release workflow publishes the section of the tagged version as the release notes. Its heading must be `## [<version>] - <YYYY-MM-DD>`.

## [Unreleased]

### Changed

- The guide for extensions uses the SPI range `[0.3,0.4)` in its example (`[0.1,0.2)` does not accept 0.3).

## [0.3.0] - 2027-01-02

### Added

- **Steering packs on Maven Central:** `io.github.testotter.steering:junit-core`, `assertj`, `awaitility` and `aws-integration`, at the Testotter version (`0.3.0`), for `testotterSteering(…)` or `steering.packs`.
- **Example projects:** [`examples/payments-unit`](examples/payments-unit) (unit level, with the Acme sample extension) and [`examples/payments-integration`](examples/payments-integration) (driver, probe and fixtures against LocalStack through Testcontainers), each a step-by-step walk-through with scripted agent answers.
- **Test method names from clause titles:** a generated test of `## REFUND-001 Full refund` is named `fullRefund`; the prompt names the method, the answer and guardrail G007 must use it. Lint TOL016 and `TOE-909` report two clauses of a spec with the same name. Tests generated before keep their names until their clause is regenerated.
- **Documentation:** reference pages for the [spec format](docs/spec-format.md), [steering](docs/steering.md), [drivers, probes and fixtures](docs/drivers-and-probes.md), the [configuration](docs/configuration.md) (generated from the schema), [lint and guardrail rules](docs/rules.md) and every extension SPI with its TCK contract ([extensions](docs/extensions.md)); guides for [adopting Testotter in private environments](docs/private-environments.md) and a [FAQ](docs/faq.md); an [index](docs/README.md).

### Fixed

- Release smoke test: the generation scenario no longer needs the staging repository, so it runs against the published artifacts.
- `testotterGenerate` compiles and runs generated integration tests on the `testotterIntegrationTest` class paths instead of the unit ones.
- G010 allows the types that a subject or support class with a public constructor refers to (their canonical text did not parse).
- G010 also allows the types of a subject or support record with a compact constructor (its canonical text did not parse either).

### Changed

- Constants renamed so that no field and method share a name (Sonar `java:S1845`): the extension ID constant of the built-in extensions is `EXTENSION_ID` instead of `ID` (`ScriptedAgentAdapterFactory`, `AnthropicAgentAdapterFactory`, `BedrockAgentAdapterFactory`, `ClaudeCodeAgentAdapterFactory`, `AwsCredentialProvider`, `EnvCredentialProvider`, `FileAuditSink`, `DefaultContextPolicy`), `InvalidSteeringException.INVALID_STEERING` instead of `CODE`, and `LockErrors.IO_FAILED` instead of `IO`. The values are unchanged.

### Changed (SPI)

- `ProjectLayout`: `integrationCompileClasspath`, `integrationRuntimeClasspath` and `forLevel(Level)`; the constructors without them use the unit class paths for both levels.
- `ExtensionContext.projectDir`: the project directory, against which extensions resolve relative paths of their settings; empty outside a project. The two-argument constructor remains.
- `LanguageAdapter.testMethodNames(Spec)`: the test method name of each clause (default: none, the agent chooses).

## [0.2.0] - 2026-12-31

Generation with agents (release 0.2). See [docs/generating-tests.md](docs/generating-tests.md).

### Added

- **Generation pipeline** (`testotter-generate`): context builder with allowlist and redaction, prompt templates, guardrails, the orchestrator and validation loop (compile and run in process), merge and write with google-java-format, lock entries with provenance, `report.md` and `report.json`, budgets, policy and audit of every agent call.
- **Agent adapters:** `scripted`, `anthropic`, `bedrock` and `claude-code`; the `aws` credential provider.
- **CLI:** `testotter generate` with `--spec`, `--clause`, `--force`, `--tdd`, `--strict`, `--dry-run`, `--debug-prompts` and `--runtime-classpath`; the distribution holds the generation modules in `lib/generate/`, loaded only by `generate`.
- **Gradle plugin:** `testotterGenerate` with the same options (`--plan` instead of `--dry-run`, which is Gradle's own option), in a worker JVM on the project's Java toolchain; the `testotterGenerator` configuration, resolved only by that task.
- **Integration level:** the `junit-integration@1` prompt template; generated integration tests go to `testotterIntegrationTest`; `@TestotterFixtures` classes with known-good test data, named in front matter `fixtures:`; default integration class names from `generate.integrationPackage` and the spec path (`TOL015`, `TOE-303`); lint `TOL014` and `TOL006` for integration specs.
- **Artifacts:** on Maven Central also `testotter-generate`, `testotter-agent-scripted`, `testotter-agent-anthropic`, `testotter-agent-bedrock`, `testotter-agent-claude-code` and `testotter-credentials-aws`.

### Changed (SPI)

- `ProjectLayout`: `outputDir` (compile output of generated classes) and `managedRoot(Level)`.
- `LanguageAdapter`: `run` takes the per-test timeout; `merge` with `MergeRequest` and `MergeResult`.
- Context views: `SubjectModel.files`, `SupportIndex.files`, `GeneratedFileView.plannedPath` and `managedRoot`, `ClauseView.allowedTypes`.
- `LanguageAdapter.planFile(Spec, FilePlanSettings)`; `SymbolLookup.fixturesExists`; `SubjectModel.types` and `SupportIndex.types` (types the signatures refer to, allowed by G010).
- Generation: `GenerationService`, `GenerationEnvironment` with `gate`, `outputDir`, `testotterVersion` and `warnings`, `AgentCallGate` and `AgentCallOutcome`; agent requests carry the `metadata` keys `clauseIds` and `attempt`.

## [0.1.0] - 2026-12-28

First release: the manual workflow, verify only, no AI. See [docs/getting-started.md](docs/getting-started.md).

### Added

- **Specs:** Markdown specs with clauses and stable IDs, lint with auto-fix (`TOL001`), clause hashing and rename markers.
- **Steering:** layered steering files with lint counterparts; repository steering and steering packs.
- **Java and JUnit:** test discovery, `testHash` and `fixtureHash`, support index. `io.github.testotter:testotter-junit` annotations (`@TestotterSpec`, `@TestotterClause`, `@TestotterPending`).
- **Lock and verify:** lock files with manual provenance; the verifier states (`IN_SYNC`, `MISSING_TEST`, `SPEC_CHANGED`, `TEST_EDITED`, `INPUTS_CHANGED`, `RENAME_PENDING`, pending tests and more) with policies; the baseline of hand-written tests.
- **Coverage:** clause coverage L0–L3 from JUnit Open Test Reporting results, as JSON, Cobertura XML and HTML; report sinks.
- **Engine and configuration:** `testotter.yaml`, extension discovery and versioning, credentials, policy and audit SPIs; `TOE-xxx` error codes ([docs/errors.md](docs/errors.md)).
- **CLI:** `lint`, `verify`, `coverage`, `baseline`, `lock`, `impact`, `config`, distributed as a zip/tar on GitHub Releases.
- **Gradle plugin `io.github.testotter`:**
  - managed source sets `testotterTest`, `testotterIntegrationTest` and `testotterSupport`;
  - the `testotter { }` DSL;
  - `testotterLint`, `testotterVerify` and `testotterCoverage` in `check`;
  - `testotterBaseline`, `testotterLock` and `testotterImpact`.
- **Extensions:** `testotter-spi` 0.1 and the compatibility kit `testotter-tck` ([docs/extensions.md](docs/extensions.md)).
- **In the repository, not published yet:** the agent adapters for generation in release 0.2, `scripted`, `anthropic` and `bedrock`, and the `aws` credential provider.
- **Artifacts:**
  - on Maven Central: `testotter-model`, `testotter-spi`, `testotter-tck`, `testotter-core`, `testotter-engine`, `testotter-lang-java` and `testotter-junit`;
  - on the Gradle Plugin Portal: the plugin `io.github.testotter`.
