# Testotter — Implementation & Distribution Plan

| Field | Value |
|-------|-------|
| Version | 2.33 |
| Status | Draft |
| Based on | HLD.md, LLD.md |
| Last Updated | 2027-01-02 |

---

## 1. Objective

Deliver Testotter Phase 1 (Java + JUnit Jupiter, Gradle and CLI front ends) as published open-source artifacts that a team can apply to an existing project and extend through SPIs, and lay out Phases 2–3.

Guiding principles:
- **Ship the deterministic gate first.** Release 0.1 verifies hand-annotated tests against specs with no AI at all. Generation is added on top of a gate that already works, so the critical path never depends on LLM behaviour.
- **Extension points before features.** The SPIs, the engine and `testotter.yaml` exist from the first release, so external consumers can build private extensions against a stable contract instead of copying code (HLD D10, D11).

| Release | Content | Usable for |
|---------|---------|------------|
| **0.1 "Gate"** | spec format, lint, steering, lock, verifier, baseline, coverage reports, `testotter-spi` + TCK, `TestotterEngine`, `testotter.yaml`, CLI, policy/audit/credential plumbing, Gradle plugin, `testotter-junit` | Teams writing tests by hand, traced to specs, enforced in CI; extension authors |
| **0.2 "Generate"** | agent adapters (scripted, Anthropic, Amazon Bedrock), context policies, guardrail rules, orchestrator, validation loop, unit level, `testotterGenerate` / `testotter generate` | Generating unit tests from specs |
| **0.3 "Phase 1 MVP"** | integration level (drivers/probes), Claude Code CLI adapter, steering packs, examples (incl. a sample private extension), docs | Full Phase 1 scope from the HLD |

---

## 2. How to Execute This Plan (developers and agents)

### 2.1 Working rules
1. **One task = one pull request.** Task IDs (`T1.3`) go in the branch name (`t1.3-spec-parser`) and PR title.
2. Read the task card **and the LLD sections it cites** before writing code. The LLD is normative; if the task and the LLD disagree, stop and raise it in the PR description.
3. Do not start a task until all its `Depends on` tasks are merged. Exception, only with the repository owner's approval: dependent tasks may be **stacked** (each branch and PR based on the previous task's branch) and merged in order.
4. Every task ends green on `./gradlew build` (compile, unit tests, Spotless, Error Prone, ArchUnit). Functional tests run with `./gradlew functionalTest` where a task says so.
5. No task may weaken an existing test, add `@Disabled`, or lower a coverage threshold to pass.
6. Public API changes (SPI interfaces, file formats, `testotter.yaml`, DSL, CLI) require updating the LLD section in the same PR.
7. Keep changes inside the modules listed in the task card; anything else needs a note in the PR.
8. Every built-in extension must pass its TCK contract (LLD §29) in the same PR that introduces it.

### 2.2 Task card format
Each task lists: **Goal**, **Depends on**, **Modules**, **LLD refs**, **Deliverables**, **Acceptance criteria** (testable statements), **Verify** (commands).

Every card starts with a **Status** line, kept up to date by whoever works on the task:

| Status | Meaning | Set when |
|--------|---------|----------|
| `todo` | not started | — |
| `in review — PR #n` | implemented, PR open | in the task's own PR, once the PR number is known |
| `done — PR #n` | PR merged into `main` | after the merge, in the next task's PR (or a status-only PR if no task follows) |

PR numbers up to T7.5 (`#1`–`#64`) refer to the original repository, now the private archive `Testotter/testotter-archive`; the public repository started again at `#1` on 2026-12-27.

The same change updates the milestone's **Status** in §3 and the Phase 1 total.

### 2.3 Agent instructions file
Task T0.1 creates `AGENTS.md` (and a `CLAUDE.md` pointing to it) at the repository root with the content of Appendix A, so coding agents pick up these rules automatically.

---

## 3. Milestones and Timeline

**Status** is updated with the task Status lines when a task PR is merged: `todo`, then `<n>/<m> done`, then `done <date>` with the merge date of the milestone's last task.

| Milestone | Tasks | Estimate (1 dev) | Release | Status |
|-----------|-------|------------------|---------|--------|
| M0 Foundations | T0.1–T0.8 | 2 weeks | — | done 2026-12-25 |
| M1 Specs and lint | T1.1–T1.5 | 1.5 weeks | — | done 2026-12-26 |
| M2 Steering, hashing, lock | T2.1–T2.4 | 1 week | — | done 2026-12-26 |
| M3 Java adapter (deterministic) | T3.1–T3.4 | 1.5 weeks | — | done 2026-12-26 |
| M4 Verifier and baseline | T4.1–T4.4 | 1 week | — | done 2026-12-26 |
| M5 Coverage and reports | T5.1–T5.5 | 1.5 weeks | — | done 2026-12-26 |
| M6 Engine, configuration, CLI, governance | T6.1–T6.6 | 2.5 weeks | — | done 2026-12-27 |
| M7 Gradle plugin + release 0.1 | T7.1–T7.7 | 1.5 weeks | **0.1** | done 2026-12-28 |
| M8 Agent adapters | T8.1–T8.5 | 1 week | — | done 2026-12-28 |
| M9 Generation pipeline + release 0.2 | T9.1–T9.9 | 3 weeks | **0.2** | done 2026-12-31 |
| M10 Integration level, CLI agent, packs, examples + release 0.3 | T10.1–T10.10 | 3 weeks | **0.3** | 9/10 done |
| **Phase 1 total** | | **≈ 19 weeks (1 dev) / ≈ 11 weeks (2 devs)** | | 66/67 done |

Parallelism with two developers: M2 ∥ M3 after M1; M5 ∥ M4; M8 can start after M0; M6 can start once M4 is merged.

```
M0 → M1 → M2 ─┬→ M4 ─┬→ M6 → M7 (0.1) → M9 (0.2) → M10 (0.3)
              ├→ M3 ─┘      ↑               ↑
              ├→ M5 ────────┘               │
M0 ───────────┴→ M8 ────────────────────────┘
```

**M9 and M10 in parallel streams.** The streams follow the `Depends on` lines. A task starts only when its dependencies are merged into `main`. Inside a stream the tasks are stacked PRs.

| Wave | Stream A (`testotter-generate`) | Stream B (guardrails) | Stream C (Java compile/run, integration) | Stream D (Claude Code CLI) | Stream E (steering packs) |
|---|---|---|---|---|---|
| 1 (done 2026-12-28) | T9.1 → T9.2 → T9.3 | T9.4 | T9.5 | T10.3 | T10.4 |
| 2 | T9.6 → T9.7 → T9.8 (after T9.3, T9.4, T9.5) | T10.6 (after T9.4) | T10.1 (after T9.2), then T10.2 (after T9.6) | — | — |
| 3 | T9.9 release 0.2 (owner's go-ahead) | T10.5 (after T10.2, T10.4) | T10.7 (after T10.5, T10.6) | — | T10.8 release 0.3 |

New error codes per stream, so parallel PRs never collide: A `TOE-901`–`919`, B `TOE-930`–`939`, C `TOE-920`–`929`, D `TOE-803`–`809`, E `TOE-203`–`209`.

**Progress 2026-12-28.** Wave 1 is merged: #13 (SPI additions for M9: `SubjectModel.files`, `SupportIndex.files`, `GeneratedFileView.plannedPath`/`managedRoot`, `ClauseView.allowedTypes`, `ProjectLayout.outputDir`), T9.1 #15, T9.2 #18, T9.3 #20, T9.4 #19, T9.5 #16, T10.3 #17, T10.4 #14. Wave 2 is next: T9.6 → T9.7 → T9.8, T10.6 and T10.1, with at most two agents at a time and one PR merged at a time (each changelog row of the LLD conflicts with the next).

**Progress 2026-12-30.** T9.6 #26, T9.7 #27 and T9.8 #28 are merged (one stack). `testotter generate` works end to end with the scripted agent, and `verify` never loads `lib/generate/`. Release 0.1 is complete: the Plugin Portal approved `io.github.testotter` and the release smoke test passed. The quality gate of `main` passes. Next:
- T9.9 `testotterGenerate` and release 0.2, the last M9 task. It needs the owner's go-ahead to publish. Its PR is the milestone-completing PR, so it also runs the macOS and Windows builds.
- In parallel: T10.1 (integration level; depends on T9.2) and T10.6 (sample private extension; depends on T9.4).
- After T9.9: T10.2, then T10.5, T10.7 and T10.8.

**Progress 2026-12-31.** T9.9 #35, T10.1 #33 and T10.6 #34 are merged; M9 is complete (the macOS and Windows builds passed on #35). T10.2 #37 is merged and 0.2.0 is released. T10.5 #40 is merged. Next: T10.7, then T10.8.

**Progress 2027-01-02.** T10.7 #42 and T10.10 #44 are merged (#43 was merged into its stack branch and landed again as #44); the macOS and Windows builds passed on the T10.10 branch. T10.9 is done: #45 and #46 fixed the Sonar findings, the owner accepted the rest. Next: T10.8 (release 0.3), which needs the owner's go-ahead to publish.

**Progress 2027-01-02 (release).** T10.8 #48 is merged and 0.3.0 is released; the macOS and Windows builds passed on #48. The examples now pin 0.3.0, the first release with the steering packs on Maven Central. Next: the owner's pilot run with a real model (T10.8 card, "Next step"); it closes M10 and Phase 1.

**Pending items** (owner = repository owner, else the task that takes it):
- Cross-platform: the Windows build passed with the fixture fix #21 (`JavaFixture` used the working directory as the project directory; the fixture is on another drive on the Windows runner). The macOS job was not run ("not acquired by Runner", GitHub capacity); it runs again on the PR that completes M9.
- Follow-up (not taken by T9.8): `JavaLanguageAdapter.relative` throws if a source root is on another drive than the project directory (Windows). Real projects keep their roots inside the project; report it as a configuration error in a later task.
- T9.9: fill `compileClasspath` and `testRuntimeClasspath` with the `testotterTest` class paths for generate operations (T9.8 did it for the CLI: `--classpath`, `--runtime-classpath`; it also added `--debug-prompts` and `TOE-906` for two specs with one test class).
- Owner: the T10.8 pilot run with a real model, steps on the T10.8 card ("Next step").
- UX findings of T10.5, deferred (owner decision 2026-12-31: documented here, revisited later, no cards yet):
  - one support source set for both levels: integration-only dependencies (Testcontainers, AWS SDK) reach the unit test class path; per-level support source sets;
  - `check` on an integration-only project warns that `testotterTest` has no reports; skip the warning without unit specs;
  - regeneration rewrites the lock entry (`generatedAt`, `testotterVersion`) when the test is unchanged; keep the provenance when `testHash` is unchanged;
  - without `--strict`, `testotterGenerate` succeeds when every clause failed; print a warning that points to `report.md`;
  - system properties for `testotterIntegrationTest` (endpoints, images) need build-script code; a DSL or a documented pattern;
  - the CLI has one `--classpath` for both levels; add `--integration-classpath` and `--integration-runtime-classpath`;
  - new LocalStack images need an auth token, so the pinned `localstack/localstack:4.14.0` will age; document a token or use an alternative such as ElasticMQ;
  - the examples have no Gradle wrapper of their own.
- `awssdk` 2.61.7 → 2.61.10 (Dependabot or a dependency PR).
- T10.8: bump the plugin and steering-pack versions that `examples/payments-unit` and `examples/payments-integration` pin from `0.2.0` to `0.3.0` (`ExampleProjects.PINNED`).
- T10.8: independent pack versions and their publication.
- Follow-up without a card (found in T10.7): the `TOL020` problems that test discovery finds in test code (`@TestotterExempt` with an empty reason, an invalid `@TestotterPending`, LLD §9.2) are reported by neither `lint` nor `verify`; `docs/rules.md` says so. Report them (in `verify`, as the LLD §6 note intends) and update the page.
- Follow-ups without a card: engine `strongTests` (T9.4 D14); make `ClaudeCodeLiveTest` configurable for a Bedrock login (`bare: false`, `passEnv`), with which it passed locally on 2026-12-28; `verify` fix hints name `testotter generate`, which 0.1 does not have; two support types with the same driver, probe or fixtures name: the first wins silently (LLD §10.2), a lint finding would need a `SymbolLookup` addition (T10.1, T10.2).

---

## 4. Phase 1 Task Cards

### M0 — Foundations

#### T0.1 Repository bootstrap
- **Status:** done — PR #4
- **Goal:** multi-project build that compiles and enforces quality gates.
- **Depends on:** —
- **Modules:** root, `build-logic`, all module skeletons from LLD §3
- **LLD refs:** §3, §21
- **Deliverables:** `settings.gradle.kts` with all modules (`testotter-model`, `testotter-spi`, `testotter-core`, `testotter-engine`, `testotter-cli`, `testotter-tck`, `testotter-lang-java`, `testotter-agent-*`, `testotter-credentials-aws`, `testotter-generate`, `testotter-junit`, `testotter-gradle-plugin`, `testotter-steering/*`); `gradle/libs.versions.toml`; convention plugins `testotter.java-library` (toolchain 21, Spotless with google-java-format, Error Prone, JUnit Jupiter 6 + AssertJ) and `testotter.publishing`; `gradle.properties` with `group=io.github.testotter`, `version=0.1.0-SNAPSHOT`; `AGENTS.md` + `CLAUDE.md` (Appendix A); `LICENSE` (Apache-2.0); `README.md` stub; `.editorconfig`; `docs/` with HLD, LLD, this plan and images.
- **Acceptance:** `./gradlew build` succeeds on a clean clone; each module has one placeholder test that passes; Spotless check fails on a badly formatted file.
- **Verify:** `./gradlew build`

#### T0.2 CI pipeline
- **Status:** done — PR #4 (workflow added in 0e1675f; green on PR #4 and on `main` for Linux, macOS and Windows)
- **Goal:** every PR is built and tested.
- **Depends on:** T0.1
- **Deliverables:** `.github/workflows/ci.yml` (already in the repository; the build job activates once `gradlew` exists) — Markdown link check; Gradle wrapper validation; JDK 21 (Temurin); `gradle/actions/setup-gradle` cache (written only from `main`); `./gradlew build` (add `functionalTest` with T7.1); test reports uploaded on failure; Linux on every PR (the build is skipped when only Markdown outside the modules changes) and every push to `main`, macOS and Windows nightly when `main` changed in the last 24 hours and on manual runs (`workflow_dispatch`); Dependabot for GitHub Actions.
- **Acceptance:** workflow green on the bootstrap PR.

#### T0.3 Architecture rules
- **Status:** done — PR #10
- **Goal:** enforce HLD D4 structurally.
- **Depends on:** T0.1
- **Modules:** `testotter-core`, `testotter-engine` (tests)
- **LLD refs:** §3.1, §25.3
- **Deliverables:** `DeterministicPathHasNoAiDependencyTest` (ArchUnit) covering `io.github.testotter.core..`, `io.github.testotter.engine..`, `io.github.testotter.lang..` against `io.github.testotter.generate..`, `io.github.testotter.agent..`, `io.github.testotter.credentials.aws..`, `java.net.http`, `software.amazon.awssdk..`, `com.anthropic..`.
- **Acceptance:** adding a deliberate `import java.net.http.HttpClient;` to a core or engine class makes the build fail (prove in the PR, then revert).

#### T0.4 Model types
- **Status:** done — PR #11
- **Goal:** shared records used by every module.
- **Depends on:** T0.1
- **Modules:** `testotter-model`
- **LLD refs:** §4
- **Deliverables:** records `SourceRange, Level, Spec, Clause, ClauseId, Step, StepKind, ExampleTable, LineRole, Pending`; `ClauseId` validates the O2 regex.
- **Acceptance:** unit tests for `ClauseId` (valid: `REFUND-003`, `A1-12345`; invalid: `refund-003`, `R-1`, `TOOLONGPREFIXXXXX-001`); records are immutable (defensive copies tested).
- **Verify:** `./gradlew :testotter-model:test`

#### T0.5 SPI skeleton and TCK harness
- **Status:** done — PR #12
- **Goal:** the extension contract exists from day one.
- **Depends on:** T0.4
- **Modules:** `testotter-spi`, `testotter-tck`
- **LLD refs:** §9.1, §14, §23, §24, §29
- **Deliverables:** `TestotterExtension`, `ExtensionContext`; interfaces `LanguageAdapter`, `AgentAdapter`, `AgentAdapterFactory`, `SteeringSource`, `ContextPolicy`, `GuardrailRule`, `ReportSink`, `CredentialProvider`, `PolicyEnforcer`, `AuditSink`, `GenerationService` with their records and view types; `testotter-tck` with one abstract contract class per SPI (initially only the generic checks: id format, `spiRange` parseable, `init` tolerates empty settings).
- **Acceptance:** a trivial in-test implementation of each SPI passes its contract; `testotter-spi` has no dependency except `testotter-model` (build check).

#### T0.6 Coverage gate
- **Status:** done — PR #7
- **Goal:** enforce the coverage bar from LLD §20 in every build, before production code lands.
- **Depends on:** T0.1 · **Modules:** `build-logic`, `testotter-core`, `testotter-engine` (build scripts only) · **LLD refs:** §20, §21
- **Deliverables:** JaCoCo in the `testotter.java-library` convention; `jacocoTestReport` (XML + HTML) and `jacocoTestCoverageVerification` wired into `check`; a `testotterCoverageGate { minLine }` convention setting, default 0.80, set to 0.85 in `testotter-core` and `testotter-engine`; verification skipped for modules without production classes; JaCoCo XML reports uploaded by CI on failure.
- **Acceptance:** `./gradlew check` fails when a module with production code drops below its threshold (prove in the PR with a temporary uncovered class, then revert); modules without production classes pass; `build/reports/jacoco/test/html` exists for modules with code.
- **Note:** implement right after T0.2, before T0.3, so every later task is measured from its first line of code.

#### T0.7 Checkstyle
- **Status:** done — PR #8
- **Goal:** enforce the code rules that Spotless and Error Prone do not cover.
- **Depends on:** T0.1 · **Modules:** `build-logic`, `config/checkstyle` · **LLD refs:** §20, §21
- **Deliverables:** Checkstyle (latest stable) in the `testotter.java-library` convention, running on main and test sources and wired into `check`, failing on any violation (`maxWarnings = 0`); rule set `config/checkstyle/checkstyle.xml` per LLD §20 without formatting modules; suppressions file `config/checkstyle/suppressions.xml` (empty, every future entry needs a reason comment).
- **Acceptance:** `./gradlew check` fails on a public method without Javadoc, a star import and a `System.out.println` (prove each in the PR with a temporary change, then revert); a Spotless-formatted file never triggers a Checkstyle violation; the existing build stays green.
- **Note:** implement after T0.6, before T0.3.

#### T0.8 PMD and CPD
- **Status:** done — PR #9
- **Goal:** local design and code-quality analysis until SonarQube Cloud is available (T7.7).
- **Depends on:** T0.1 · **Modules:** `build-logic`, `config/pmd` · **LLD refs:** §20, §21
- **Deliverables:** PMD 7 (latest stable) via the Gradle `pmd` plugin in the `testotter.java-library` convention, on main and test sources, wired into `check`, failing on any violation (`ignoreFailures = false`, console output on); curated rule set `config/pmd/ruleset.xml` per LLD §20 with every excluded rule commented; CPD over main sources (minimum 100 tokens) wired into `check`.
- **Acceptance:** `./gradlew check` fails on an unused private field, an empty `catch` block and a duplicated 100-token block (prove each in the PR with a temporary change, then revert); no rule in the set duplicates an Error Prone or Checkstyle check (list the overlaps removed in the PR); the existing build stays green.
- **Note:** implement after T0.7, before T0.3.

### M1 — Specs and Lint

#### T1.1 Front matter and spec discovery
- **Status:** done — PR #15
- **Depends on:** T0.4 · **Modules:** `testotter-core` (`.spec`) · **LLD refs:** §5.1, §5.2
- **Deliverables:** `SpecDiscovery.find(Path root, List<String> globs)`; `FrontMatterParser` (snakeyaml-engine) producing typed values + unknown keys.
- **Acceptance:** files without `testotter:` are ignored; missing required keys produce typed errors with line numbers; paths are repo-relative with `/` on Windows too.

#### T1.2 Clause parser
- **Status:** done — PR #16
- **Depends on:** T1.1 · **Modules:** `testotter-core` · **LLD refs:** §5.3
- **Deliverables:** `SpecParser.parse(Path) → Spec` using commonmark-java with GFM tables and source spans; step detection; `> impl:` notes; tables; rename and pending markers; front-matter `idPrefix`, `testClass`, `contextBodies`, `pending`; `lineRoles`.
- **Acceptance:** golden tests for: the HLD refund spec (unit), the integration spec, a spec with a table, a spec with headings inside fenced code (ignored), list-marker steps, `And` after `Then` mapped to `THEN` effective kind. Line numbers match the source exactly.

#### T1.3 Clause normalization and `clauseHash`
- **Status:** done — PR #17
- **Depends on:** T1.2 · **Modules:** `testotter-core` (`.hash`) · **LLD refs:** §5.4, §8
- **Deliverables:** `ClauseNormalizer`, `Hashes.sha256(String)`.
- **Acceptance:** whitespace reflow, `-`→`*` list marker swap, blank lines, table column alignment → same hash; changing a number, a word or step order → different hash.

#### T1.4 Linter rules
- **Status:** done — PR #18
- **Depends on:** T1.2 · **Modules:** `testotter-core` (`.lint`) · **LLD refs:** §6
- **Deliverables:** `Linter`, one class per rule (TOL001–TOL013, TOL020; TOL013 added in LLD 2.10) implementing `LintRule`; `LintFinding`; JSON writer for `lint.json`.
- **Acceptance:** one positive and one negative fixture per rule. Rules needing data from later tasks use the lookup interfaces from LLD §6, stubbed in tests: `SymbolLookup` for TOL005/TOL006 (real implementation in T3.1), `LockLookup` for TOL007/TOL012 (T2.3), `SteeringLookup` for TOL011 (T2.2).

#### T1.5 Lint auto-fix (TOL001)
- **Status:** done — PR #19
- **Depends on:** T1.4 · **LLD refs:** §6
- **Deliverables:** `LintFixer` assigning the next free ID (prefix from `idPrefix`, else the dominant prefix, else the file name; LLD §6); removal of completed `renamed-from` markers (TOL012, via a stubbed `LockLookup`); byte-preserving rewrite.
- **Acceptance:** after fix, file differs only in the fixed lines; running twice is idempotent; a spec with no IDs and no `idPrefix` gets a prefix derived from its file name; an underivable prefix leaves TOL001 unfixed.

### M2 — Steering, Hashing, Lock

#### T2.1 Steering file parser
- **Status:** done — PR #22
- **Depends on:** T1.1 · **Modules:** `testotter-core` (`.steering`) · **LLD refs:** §7.1
- **Deliverables:** `RuleSet`, `SteeringRule`, `LintCheck` (sealed: `ForbidImport`, `ForbidCall`, `ForbidAnnotation`, `RequireImport`, `MaxTimeoutSeconds`).
- **Acceptance:** parses the `assertj` example from the LLD; unknown lint check type → error with file:line.

#### T2.2 Steering resolution and built-in steering sources
- **Status:** done — PR #23
- **Depends on:** T2.1, T0.5 · **Modules:** `testotter-core` · **LLD refs:** §7.2, §23.5
- **Deliverables:** `SteeringResolver.resolve(sources, spec, clause) → EffectiveSteering`, `steeringHash`, `SteeringLookup` implementation for lint TOL011 (LLD §6); built-in `SteeringSource` implementations for JAR packs and directories.
- **Acceptance:** tests for layer precedence, `overrides`, `appliesTo` filtering, clause impl notes appended, `order()` within a layer; hash stable across runs and changes when any rule text changes; built-in sources pass `SteeringSourceContract`.

#### T2.3 Lock store
- **Status:** done — PR #24
- **Depends on:** T1.3 · **Modules:** `testotter-core` (`.lock`) · **LLD refs:** §11.1
- **Deliverables:** `LockFile`, `LockEntry`, `Provenance` records; `LockStore.read/write` (Jackson, sorted keys, 2-space indent, trailing newline); path mapping `specs/a/b.md → testotter/locks/specs/a/b.md.lock.json`; `LockLookup` implementation for lint TOL007/TOL012 (LLD §6).
- **Acceptance:** write → read round-trip equality; TOL007/TOL012 fixtures from T1.4 pass against real lock files; output byte-identical on repeated writes; schema version mismatch → `TestotterException` with hint.

#### T2.4 Baseline store and `inputsHash`
- **Status:** done — PR #25
- **Depends on:** T2.2, T2.3 · **LLD refs:** §8, §11.2
- **Deliverables:** `BaselineStore`; `InputsHash.of(steeringHash, subjectHash, supportHash, templateId, pendingFlag)` with `pendingFlag` derived from the effective pending (LLD §8, §5.5) and `templateId` empty for manual lock entries (LLD §11.1).
- **Acceptance:** deterministic ordering in baseline file; `inputsHash` changes when any component changes; adding or removing a clause pending marker, or a front-matter `pending`, changes it only while `verify.pending.enabled` is true; toggling `verify.pending.enabled` changes it only for effectively pending clauses.

### M3 — Java Adapter (deterministic parts)

#### T3.1 Java subject model
- **Status:** done — PR #27
- **Depends on:** T0.5 · **Modules:** `testotter-lang-java` · **LLD refs:** §9.1, §9.4
- **Deliverables:** `JavaLanguageAdapter` (registered via `ServiceLoader`; methods not yet implemented throw `UnsupportedOperationException`), `describeSubject` (signatures + Javadoc, bodies replaced by `;`), `subjectHash`; `SymbolLookup` implementation for lint TOL005; `promptTemplate(level)` returning IDs `junit-unit@1` / `junit-integration@1` (resource text is a placeholder until T9.3 / T10.2, allowed because no ID is released before 0.2).
- **Acceptance:** fixture class → canonical text matches golden file; changing a method body does **not** change `subjectHash`; changing a signature or Javadoc does.

#### T3.2 `testotter-junit` annotations
- **Status:** done — PR #28
- **Depends on:** T0.1 · **Modules:** `testotter-junit` · **LLD refs:** §15
- **Deliverables:** the seven annotations; compiled for Java 21 (LLD O3); only `junit-jupiter-api` 5.10.x (oldest supported API, LLD O3) as `compileOnly` (assert in a build check).
- **Acceptance:** compiled class version is 65; `@TestotterClause` methods carry tag `testotter`; `@TestotterPending` methods carry tag `testotter-pending`.

#### T3.3 Test discovery
- **Status:** done — PR #30
- **Depends on:** T3.1, T3.2 · **LLD refs:** §9.2
- **Deliverables:** `discoverTests` returning `DiscoveredTest` for managed and hand-written source sets; exempt and pending parsing.
- **Acceptance:** fixtures cover all five test annotations, nested classes, qualified annotation names, `@TestotterExempt` with empty reason (reported), `@TestotterPending` with invalid date (reported).

#### T3.4 `testHash`, support index, `LanguageAdapterContract`
- **Status:** done — PR #31
- **Depends on:** T3.3 · **LLD refs:** §9.3, §10.2 (support index), §8, §29
- **Deliverables:** `testHash`, `fixtureHash`, `indexSupport`, `supportHash`; `LanguageAdapterContract` in `testotter-tck` with the shared fixture project; the Java adapter passes it.
- **Acceptance:** reformatting a method, changing comments or `@DisplayName` → same hash; changing a literal, an assertion or a used import → different hash. Editing a field, a lifecycle method or a helper changes `fixtureHash` and no `testHash`. Support index includes `@TestotterDriver`/`@TestotterProbe`/`@TestotterSupport` classes and `.support` package statics.

### M4 — Verifier and Baseline

#### T4.1 Verifier state machine
- **Status:** done — PR #32
- **Depends on:** T2.3, T2.4, T3.4 · **Modules:** `testotter-core` (`.verify`) · **LLD refs:** §12.2
- **Deliverables:** `Verifier.verify(VerifyInput) → VerifyResult` with per-clause and per-test states; test identity and `fixtureHash` checks; rename detection (`RENAME_PENDING`).
- **Acceptance:** table-driven test with one fixture per state (`IN_SYNC, MISSING_TEST, SPEC_CHANGED, INPUTS_CHANGED, TEST_EDITED, CLAUSE_REMOVED, RENAME_PENDING, DUPLICATE_TEST, ORPHAN_BASELINE, ORPHAN_NEW, EXEMPT, PENDING`), plus precedence test (edited test + changed spec → `TEST_EDITED`), a moved test class → `TEST_EDITED`, and an edited `@BeforeEach` → `TEST_EDITED` for every clause of the class.

#### T4.4 Deterministic pipeline integration tests
- **Status:** done — PR #33
- **Note:** implement right after T4.1, before T4.2: from T4.1 on, every stage of the deterministic path exists, so it can be tested end to end.
- **Depends on:** T4.1 · **Modules:** `testotter-core` (new `integrationTest` source set; `testotter-lang-java` as an `integrationTestImplementation` dependency) · **LLD refs:** §20, §12.2
- **Deliverables:** an `integrationTest` source set and task in `testotter-core`, wired into `check` (the JaCoCo gate stays measured on `test`); a fixture project under `src/integrationTest/resources/projects/` with specs, steering, a lock file, managed and hand-written tests and main sources, laid out so T6.4, T6.5 and T7.x can reuse it; in-process tests that run spec parsing → lint → steering resolution → discovery → hashes → verify on a copy of the fixture project, with the real Java adapter.
- **Acceptance:** the unchanged fixture project yields the golden `VerifyResult` (every clause state as expected, no lint findings); each of these mutations of the copy flips exactly the expected states: editing a clause (`SPEC_CHANGED`), editing a steering rule (`INPUTS_CHANGED`), editing a managed test body (`TEST_EDITED`), deleting a managed test (`MISSING_TEST`), deleting a lock entry (`TEST_EDITED`: a test without a lock entry was never locked, LLD §12.2), adding a hand-written test outside the baseline (`ORPHAN_NEW`); tests copy the fixture into a `@TempDir` and never modify the resources.
#### T4.2 Policies and reporting
- **Status:** done — PR #34
- **Depends on:** T4.1 · **LLD refs:** §12.3, §12.4
- **Deliverables:** `VerifyPolicy`, console formatter with fix hints (format from HLD), `verify.json` writer.
- **Acceptance:** golden console output; policy overrides (e.g. `INPUTS_CHANGED=FAIL`) change the outcome; pending expires correctly using an injected `Clock` (passes on the `until` date, fails the next UTC day).

#### T4.3 Baseline creation
- **Status:** done — PR #35
- **Depends on:** T4.1 · **LLD refs:** §11.2
- **Deliverables:** `BaselineService.create(discoveredTests)` and "baseline can shrink" info.
- **Acceptance:** creating a baseline then verifying the same project yields zero `ORPHAN_NEW`; adding a hand-written test yields exactly one.

### M5 — Coverage and Reports

#### T5.1 Test result parsing
- **Status:** done — PR #37
- **Depends on:** T4.1 · **Modules:** `testotter-core` (`.coverage`) · **LLD refs:** §13
- **Deliverables:** `TestResultReader` mapping Open Test Reporting nodes to test IDs; parameterized aggregation.
- **Acceptance:** fixtures from real Gradle output (passed, failed, skipped, parameterized with one failing invocation → FAILED); a display name does not change the test ID.

#### T5.2 Coverage engine and JSON
- **Status:** done — PR #38
- **Depends on:** T5.1 · **LLD refs:** §13, §11.3
- **Deliverables:** `CoverageEngine` (L0–L3 rules for Phase 1), `coverage.json` writer, thresholds.
- **Acceptance:** one fixture per level; ratios computed correctly; threshold breach → typed failure.

#### T5.3 Cobertura writer
- **Status:** done — PR #39
- **Depends on:** T5.2 · **LLD refs:** §11.4
- **Deliverables:** `CoberturaWriter`.
- **Acceptance:** output validates against `coverage-04.dtd`; golden comparison; prose lines omitted; `Then` lines carry condition coverage derived from `assertedThenSteps`; inserting lines above a clause does not change its conditions.

#### T5.4 HTML report
- **Status:** done — PR #40
- **Depends on:** T5.2 · **LLD refs:** §11.5
- **Deliverables:** `HtmlReportWriter` (index + one page per spec, inline CSS, no JS).
- **Acceptance:** snapshot test of generated HTML for the refund fixture; opens without network access.

#### T5.5 Built-in report sinks
- **Status:** done — PR #43
- **Depends on:** T5.3, T5.4, T0.5 · **LLD refs:** §23.6
- **Deliverables:** JSON, Cobertura and HTML writers exposed as built-in `ReportSink`s (`testotter-core`, `.report`); `ReportPublisher` isolating sink failures; `ReportSinkContract` completed in `testotter-tck`.
- **Acceptance:** built-in sinks pass the contract; a failing test sink does not change a verify/coverage outcome.

### M6 — Engine, Configuration, CLI, Governance

#### T6.1 `testotter.yaml` model, loader and resolution
- **Status:** done — PR #44
- **Depends on:** T0.5 · **Modules:** `testotter-engine` · **LLD refs:** §26
- **Deliverables:** `TestotterConfig` (typed, immutable), YAML loader with schema validation and line-numbered errors, merge of defaults → file → front-end overrides, `EffectiveConfig` with the source of every value.
- **Acceptance:** golden tests for the full LLD §26.1 example; unknown keys and wrong types reported with file:line; override precedence tested per property.

#### T6.2 Extension discovery, enablement and versioning
- **Status:** done — PR #45
- **Depends on:** T6.1 · **LLD refs:** §24
- **Deliverables:** `ExtensionRegistry` (ServiceLoader over supplied class loaders), enablement via `extensions.enabled` / `disabled`, `spiRange` compatibility check, settings passed to `init`, ordering by `order()`.
- **Acceptance:** an extension on the class path but not enabled never runs; enabled but missing → configuration error; incompatible `spiRange` → error naming extension and versions; built-in `default` context policy and built-in guardrails cannot be disabled.

#### T6.3 Credentials, policy and audit
- **Status:** done — PR #47
- **Depends on:** T6.2 · **LLD refs:** §23.7, §28
- **Deliverables:** credential provider chain and the built-in `env` `CredentialProvider` (the `aws` provider is T8.5); `PolicyEnforcer` chain with `checkConfig` and `checkAgentCall` hooks; `AuditRecord` and built-in `audit-file` audit sink (`build/testotter/audit/audit.jsonl`); `required` sink handling; `PolicyEnforcerContract`, `AuditSinkContract`, `CredentialProviderContract` completed in `testotter-tck`.
- **Acceptance:** a test enforcer denying a model stops the operation with `TOE-401`; audit records contain no credentials and no prompt bodies; a failing `required` audit sink stops the operation; built-ins pass their contracts.

#### T6.4 `TestotterEngine` deterministic operations
- **Status:** done — PR #48
- **Depends on:** T6.2, T4.3, T5.5, T1.5 · **LLD refs:** §25
- **Deliverables:** `TestotterEngine.create`, `lint`, `verify`, `coverage`, `baseline`, `lock` (manual lock, `provenance.agent = "manual"`, empty `templateId`), `impact` (Phase 1: list `INPUTS_CHANGED` by cause), `effectiveConfig`; results routed through `ReportSink`s; `checkConfig` applied before every operation.
- **Acceptance:** engine API tests on fixture projects reproduce the verifier/coverage golden outputs; `lock` refuses clauses without a test; no class in `testotter-engine` references generation (ArchUnit).

#### T6.5 CLI
- **Status:** done — PR #49
- **Depends on:** T6.4 · **Modules:** `testotter-cli` · **LLD refs:** §27
- **Deliverables:** picocli commands `lint [--fix]`, `verify`, `coverage`, `baseline`, `lock`, `impact`, `config` with common options; text and JSON output; exit codes per LLD; distribution zip/tar (`bin/`, `lib/`, empty `lib/generate/`).
- **Acceptance:** CLI tests on the same fixtures as T6.4 produce identical JSON and the documented exit codes; `testotter config` prints the source of each value.

#### T6.6 Engine/CLI hardening
- **Status:** done — PR #51
- **Depends on:** T6.5
- **Deliverables:** error codes `TOE-xxx` with hints documented in `docs/errors.md`; `--project-dir`, `--classpath`, `--extensions-dir` handling; Windows path tests.
- **Acceptance:** every `TestotterException` code in the codebase is documented; CLI passes on Windows in CI (add `windows-latest` to the matrix).

### M7 — Gradle Plugin and Release 0.1

#### T7.1 Plugin skeleton, source sets, configurations
- **Status:** done — PR #57
- **Depends on:** T3.2, T6.4 · **Modules:** `testotter-gradle-plugin` · **LLD refs:** §16.1, §16.2
- **Deliverables:** `TestotterPlugin` registering `testotterSupport`, `testotterTest`, `testotterIntegrationTest`, configurations (`testotterSteering`, `testotterGenerator`, `testotterExtensions`), `testotter-junit` dependency, `testotterTest`/`testotterIntegrationTest` test tasks excluding tag `testotter-pending`, `testotterPendingTest` (`ignoreFailures`); Open Test Reporting on all three test tasks (LLD §16.4); `functionalTest` source set with Gradle TestKit.
- **Acceptance:** TestKit project applies the plugin, compiles a support class and a managed test, runs `testotterTest`; configuration cache reused on second run.

#### T7.2 DSL and configuration merge
- **Status:** done — PR #58
- **Depends on:** T7.1, T6.1 · **LLD refs:** §16.3, §26.2
- **Deliverables:** `TestotterExtension` DSL mirroring `testotter.yaml` one to one; `configFile` property; mapping of DSL values onto `TestotterConfig` overrides; `testotterConfig` task.
- **Acceptance:** a project with only `testotter.yaml`, one with only DSL, and one with both produce the expected `EffectiveConfig` (DSL wins per property).

#### T7.3 `testotterLint` and `testotterVerify`
- **Status:** done — PR #60
- **Depends on:** T7.2 · **LLD refs:** §16.4
- **Deliverables:** cacheable tasks calling the engine, wired into `check`.
- **Acceptance:** TestKit scenarios: in-sync project passes; edited managed test fails with the `TEST_EDITED` hint; UP-TO-DATE on re-run; FROM-CACHE after `clean` with build cache; with pending enabled, moving the evaluation date past `until` re-executes `testotterVerify` (neither UP-TO-DATE nor FROM-CACHE) and fails; with pending disabled the task has no date input; output identical to `testotter verify` on the same project.

#### T7.4 `testotterCoverage`, `testotterBaseline`, `testotterImpact`
- **Status:** done — PR #61
- **Depends on:** T7.3 · **LLD refs:** §16.4
- **Deliverables:** tasks calling the engine; `testotterCoverage` wired into `check` after `testotterTest`.
- **Acceptance:** TestKit project produces `coverage.json`, `cobertura.xml`, HTML; `testotterBaseline` writes the file and a following `check` passes.

#### T7.5 `testotterLock`
- **Status:** done — PR #62
- **Depends on:** T7.3 · **LLD refs:** §11.1, §12.2, §16.4
- **Deliverables:** `testotterLock --spec <path> [--clause <id>]` calling `engine.lock`, including rename migration (LLD §12.5).
- **Acceptance:** TestKit: handwritten managed test → `testotterVerify` fails (`TEST_EDITED`, no lock) → `testotterLock` → `testotterVerify` passes; editing the test afterwards fails again; a renamed clause goes `RENAME_PENDING` → `testotterLock` → `IN_SYNC` with `previousIds` recorded.

#### T7.6 Release 0.1
- **Status:** done — PR #10; `v0.1.0` released 2026-12-28 on Maven Central, the Gradle Plugin Portal (approved 2026-12-28) and GitHub Releases. The `Smoke test` job of the Release run (the acceptance test against the published plugin, libraries and CLI) passed on its re-run after the approval.
- **Depends on:** T7.4, T7.5, T6.6, T0.2
- **Deliverables:** publishing to Maven Central (`testotter-model`, `testotter-spi`, `testotter-tck`, `testotter-core`, `testotter-engine`, `testotter-lang-java`, `testotter-junit`), Gradle Plugin Portal (`io.github.testotter`), CLI distribution on GitHub Releases of the `Testotter` organization (github.com/Testotter); release workflow `.github/workflows/release.yml` on tag `v*`; `docs/getting-started.md` (0.1 manual workflow, Gradle and CLI); `docs/extensions.md` (how to write and test an extension with the TCK); `CHANGELOG.md`.
- **Acceptance:** a fresh sample project consumes the published plugin and runs `check`; the same project passes `testotter verify` with the downloaded CLI.
- **Prerequisites (repository owner):** repository public (see T7.7); a Maven Central (Sonatype Central Portal) account with the `io.github.testotter` namespace verified, a user token and a GPG signing key; a Gradle Plugin Portal account with API key and secret; repository secrets for all of them, used only by `release.yml`. The implementer stops and asks if any are missing, and never publishes or tags a release without the owner's go-ahead.

#### T7.7 SonarQube Cloud
- **Status:** done — PR #5
- **Goal:** continuous static analysis, dashboard and a quality gate on every PR, once the repository is public.
- **Depends on:** T0.6, T0.8, repository made public (needed for release 0.1 anyway; SonarQube Cloud is free only for public projects) · **Modules:** root build, `.github/workflows`, `config/pmd` · **LLD refs:** §20, §21
- **Prerequisites (repository owner):** repository public; a SonarQube Cloud organization bound to the GitHub organization `Testotter`, project key `Testotter_testotter`, automatic analysis off, and a repository secret `SONAR_TOKEN`. The implementer stops and asks if any are missing.
- **Deliverables:** `org.sonarqube` Gradle plugin on the root project (organization, project key, JaCoCo XML report paths); a CI job running `./gradlew build sonar` on PRs from this repository and on `main`, skipped when `SONAR_TOKEN` is unavailable (fork PRs); README badge for the quality gate; review of PMD rules duplicated by Sonar (keep PMD as the offline gate, drop only duplicates, documented in the PR).
- **Acceptance:** a PR from this repository shows the SonarQube Cloud analysis and quality-gate check with coverage populated; the `main` analysis appears on the dashboard; a fork PR skips the job without failing CI; `./gradlew build` without a token never contacts SonarQube.
- **Note:** start as soon as the repository is public, before or together with T7.6.

### M8 — Agent Adapters

#### T8.1 Agent contract and retry helper
- **Status:** done — PR #1
- **Depends on:** T0.5 · **Modules:** `testotter-spi`, `testotter-tck` · **LLD refs:** §14, §14.2
- **Deliverables:** complete `AgentAdapterContract` (usage, timeout, resource closing, no credentials in logs); transport retry helper (429/5xx, backoff 1s/4s/16s).
- **Acceptance:** contract runs against a trivial in-test adapter.

#### T8.2 Scripted adapter
- **Status:** done — PR #2
- **Depends on:** T8.1 · **Modules:** `testotter-agent-scripted`
- **Deliverables:** adapter replaying canned responses keyed by `metadata["clauseIds"]` + attempt number.
- **Acceptance:** passes the contract; missing script → clear error naming the expected file.

#### T8.3 Anthropic adapter
- **Status:** done — PR #4
- **Depends on:** T8.1, T6.3 · **Modules:** `testotter-agent-anthropic` · **LLD refs:** §14.1, §23.7
- **Deliverables:** Messages API client over `java.net.http`, credentials via `CredentialProvider`, usage + cost (price table resource), JSON extraction.
- **Acceptance:** tests against a local stub HTTP server; passes the contract; `@Tag("live")` smoke test documented.

#### T8.4 Amazon Bedrock adapter
- **Status:** done — PR #6
- **Depends on:** T8.1, T8.5 · **Modules:** `testotter-agent-bedrock` · **LLD refs:** §14.1, §23.7
- **Deliverables:** `BedrockRuntimeClient.converse` wrapper, region setting, credentials via `CredentialProvider`, usage + cost.
- **Acceptance:** unit tests with a mocked client; passes the contract; `@Tag("live")` smoke test documented.

#### T8.5 AWS credential provider
- **Status:** done — PR #3
- **Depends on:** T6.3 · **Modules:** `testotter-credentials-aws` · **LLD refs:** §3.1, §23.7, §25.3
- **Deliverables:** built-in `aws` `CredentialProvider` over the AWS SDK v2 default credential chain (`aws.default`, plus named profiles via `aws.profile.<name>`); registered via `ServiceLoader`, enabled by default, shipped on the generation class path only (`testotterGenerator`, CLI `lib/generate/`).
- **Acceptance:** passes `CredentialProviderContract`; unknown names return empty; credential values never appear in `toString()` or logs; ArchUnit (T0.3) still passes, and `testotter verify` never loads `software.amazon.awssdk` classes (class-loading listener).

### M9 — Generation Pipeline and Release 0.2

#### T9.1 Planner
- **Status:** done — PR #15
- **Depends on:** T4.1 · **Modules:** `testotter-generate` · **LLD refs:** §10.1
- **Acceptance:** given verifier fixtures, selects exactly the documented states; `TEST_EDITED` skipped unless `--force`; deterministic order.

#### T9.2 Context builder and context policies
- **Status:** done — PR #18
- **Depends on:** T9.1, T2.2, T3.4, T6.2 · **LLD refs:** §10.2, §23.3, §18
- **Deliverables:** `ContextBuilder` running the `ContextPolicy` chain; built-in `default` policy (secret patterns, `generate.redact`, `generate.contextAllowlist`); `ContextPolicyContract` completed.
- **Acceptance:** redaction tests for each built-in pattern; files outside the allowlist never appear in the context; a `BLOCK` from a test policy stops the unit with `blocked_by_policy`; method bodies absent unless `contextBodies: true`; built-in policy passes the contract.

#### T9.3 Prompt templates and response parsing
- **Status:** done — PR #20
- **Depends on:** T9.2 · **Modules:** `testotter-generate`, `testotter-lang-java` (template resource) · **LLD refs:** §9.1, §10.3, O5
- **Deliverables:** `prompts/junit-unit@1.md` in `testotter-lang-java` resources; template checksum manifest test (text of a released ID is immutable); `PromptRenderer` reading templates through `LanguageAdapter.promptTemplate`; `ResponseParser` with JSON schema validation.
- **Acceptance:** golden rendered prompt for the refund fixture; editing the text of a template without bumping its `@n` fails the build; bumping the ID makes locked generated clauses `INPUTS_CHANGED` and leaves manual entries `IN_SYNC`; malformed responses produce feedback text usable for a retry.

#### T9.4 Guardrail rules G001–G012
- **Status:** done — PR #19
- **Depends on:** T3.4, T2.1, T0.5 · **Modules:** `testotter-lang-java`, `testotter-tck` · **LLD refs:** §10.4, §23.4
- **Deliverables:** G001–G012 as built-in `GuardrailRule`s; `GuardrailRuleContract` completed; rule runner merging built-in and extension rules.
- **Acceptance:** one violating and one clean fixture per rule; steering lint checks from the `assertj` example enforced; an extension rule (`X-TEST-001`) participates; all built-ins pass the contract.

#### T9.5 Compile and run in-process
- **Status:** done — PR #16
- **Depends on:** T3.1 · **Modules:** `testotter-lang-java` · **LLD refs:** §9.5
- **Acceptance:** compile errors mapped to file/line; passing and failing tests reported correctly; class loader closed after run (no file locks on Windows).

#### T9.6 Orchestrator and validation loop
- **Status:** done — PR #26
- **Depends on:** T9.3, T9.4, T9.5, T8.2, T6.3 · **LLD refs:** §10.5, §10.8, §28
- **Deliverables:** orchestrator with every agent call wrapped by `PolicyEnforcer.checkAgentCall` and `AuditSink.record`.
- **Acceptance:** scripted scenarios — good first answer; guardrail violation then fix; compile error then fix; three failures → `failed`; ambiguity → questions recorded; budget stop; TDD mode generates red only for pending clauses; policy denial → `denied` audit record and no agent call.
- **Note:** the loop validates in memory; writing comes with T9.7, so the checks that need it (no file written, `@TestotterPending` added, pending marker removal) moved there.

#### T9.7 Merge, write, lock update, report
- **Status:** done — PR #27
- **Depends on:** T9.6, T2.3 · **LLD refs:** §10.6, §10.7
- **Acceptance:** regenerating one clause leaves all other methods byte-identical; ambiguity → no file written; TDD mode adds `@TestotterPending` from the spec to the accepted red test; removing a pending marker leads to annotation removal and relock without an agent call; an agent change to fixture code updates `fixtureHash` and runs all clauses of the class; rename migration happens before the merge without an agent call; the formatter version is pinned; `CLAUSE_REMOVED` deletes method/file; lock entries written with provenance; `report.md/json` produced.

#### T9.8 `GenerationService` and engine integration
- **Status:** done — PR #28
- **Depends on:** T9.7, T6.4 · **Modules:** `testotter-generate`, `testotter-engine`, `testotter-cli` · **LLD refs:** §23.9, §25.3, §27
- **Deliverables:** `GenerationService` implementation; `engine.generate` using the isolated class loader; `testotter generate` loading `lib/generate/` only for that command; CLI exit code 3 for policy denial.
- **Acceptance:** `testotter verify` never opens `lib/generate/` (asserted with a class-loading listener); `testotter generate` with the scripted adapter then `testotter verify` passes end to end.

#### T9.9 `testotterGenerate` task + release 0.2
- **Status:** done — PR #35; `v0.2.0` released 2026-12-31 on Maven Central, the Gradle Plugin Portal and GitHub Releases. The `Smoke test` job of the Release run failed on a test bug (its generation scenario required the staging repository); with the fix it passed locally against the published plugin, libraries and CLI
- **Depends on:** T9.8, T7.2, T8.3, T8.4 · **Modules:** `testotter-gradle-plugin` · **LLD refs:** §16.4, §16.5
- **Deliverables:** `TestotterGenerateTask` with options; Worker API `processIsolation` over `testotterGenerator`, with the formatter's `jdk.compiler` exports as `jvmArgs` (LLD §10.6, §16.5; the merge formats in process); publish `testotter-generate`, `testotter-agent-*`, `testotter-credentials-aws`; CLI distribution with `lib/generate/`; `docs/generating-tests.md`.
- **Acceptance:** TestKit with scripted adapter: `testotterGenerate` then `check` passes (the worker JVM has the formatter flags, no `TOE-907`); `./gradlew check` alone never resolves `testotterGenerator` (configuration resolution listener).

### M10 — Integration Level, CLI Agent, Packs, Examples, Release 0.3
- **After the release:** done: `version` is `0.3.0-SNAPSHOT`; README, getting started, extensions guide and `examples/getting-started` use `0.2.0`.

#### T10.1 Integration level in parser, lint and context
- **Status:** done — PR #33
- **Depends on:** T9.2 · **Modules:** `testotter-core`, `testotter-generate` (tests) · **LLD refs:** §5.2, §6 (TOL006), §10.2
- **Note:** parsing, TOL006, the integration `subjectHash` and the context came with T1.1, T1.4, T3.4 and T9.2; T10.1 adds the end-to-end tests with the real Java adapter (`shipments` fixture), TOL014 and the duplicate-probe check of TOL006.
- **Acceptance:** driver/probe APIs appear in context; unknown driver → TOL006; `subjectHash` for integration = driver + probe signatures.

#### T10.2 Integration prompt template and generation
- **Status:** done — PR #37
- **Depends on:** T10.1, T9.6 · **LLD refs:** §10.3, §9.5
- **Deliverables:** `prompts/junit-integration@1.md` in `testotter-lang-java` resources (added to the checksum manifest); managed output to `src/testotterIntegrationTest/java`; compile-only by default.
- **Fixtures (owner decision 2026-12-30):** known-good test data (IDs, addresses, accounts that work against the real services) lives in engineer-owned Java classes in `src/testotterSupport/java`, next to drivers and probes:
  - The class is annotated `@TestotterFixtures("<name>")` (in `testotter-junit`, like `@TestotterDriver` and `@TestotterProbe`).
  - An integration spec names the fixtures it uses in its front matter: `fixtures: [<name>, …]`. Lint reports an unknown or duplicate name, like TOL006 does for drivers and probes.
  - The full source of a named fixtures class goes into the context and into `subjectHash`, because its values matter; drivers and probes contribute signatures only. Changing a fixture value makes the clauses that use it `INPUTS_CHANGED`.
  - Generated tests reference fixture constants and never copy their values. G010 allows the fixtures types, and the prompt says to use only the listed fixtures.
  - Values may depend on the environment (system properties, environment variables). Secrets stay in credential providers, and redaction applies to fixtures.
  - Data that belongs to a single scenario stays in the clause (Given/When/Then tables).
  - Update LLD §5.2 (front matter), §6 (lint), §9.4 (subject hash), §10.2/§10.3 (context and prompt) and the `testotter-junit` annotations.
- **Default class name (owner decision 2026-12-31):** an integration spec without `testClass` gets `<generate.integrationPackage>[.<spec directories below the spec root>].<PascalCase file name>SpecTest` (new `testotter.yaml` key, no default); no package, or names that are not valid Java, is `TOE-303` and lint TOL015, never the default package. Moving a spec renames its class (LLD §9.1).
- **G010 types (owner decision 2026-12-31):** `SubjectModel.types` and `SupportIndex.types` list the types their signatures refer to, and G010 allows them (LLD §9.4, §10.5).
- **Acceptance:** scripted scenario generating an Awaitility-based test using a probe; G005 enforced; a test that uses a fixture references its constant; changing a fixture value makes its clauses `INPUTS_CHANGED`, and changing a fixture used by no spec changes nothing.

#### T10.3 Claude Code CLI adapter
- **Status:** done — PR #17
- **Depends on:** T8.1 · **Modules:** `testotter-agent-claude-code` · **LLD refs:** §14.1, §18
- **Deliverables:** process runner with temp working copy containing only allowlisted files; reads only `expectedOutputFile`; timeout and kill; pinned CLI flags verified against a fake `claude` script on PATH.
- **Acceptance:** passes the contract with the fake script; documented `@Tag("live")` test.

#### T10.4 Steering packs
- **Status:** done — PR #14
- **Depends on:** T2.2 · **Modules:** `testotter-steering/*`
- **Deliverables:** `junit-core` (naming `@DisplayName` with clause ID and title, AAA layout, one behaviour per test, no logic in tests), `assertj`, `awaitility` (eventual outcomes, bounded waits, poll intervals), `aws-integration` (driver/probe usage, idempotent setup, no shared mutable state).
- **Acceptance:** each pack has lint counterparts where applicable and a test that loads it through the resolver.

#### T10.5 Example projects
- **Status:** done — PR #40
- **Depends on:** T10.2, T10.4
- **Deliverables:** `examples/payments-unit` and `examples/payments-integration` (LocalStack via Testcontainers, SQS probe) with specs, support code, scripted responses so CI runs them without real LLMs; `payments-unit` enables the sample extension of T10.6 in its `testotter.yaml`.
- **Acceptance:** CI builds both examples; integration example runs in a separate CI job with Docker.

#### T10.6 Sample private extension
- **Status:** done — PR #34
- **Depends on:** T6.3, T9.4 · **Modules:** `examples/sample-extension` (Gradle project `:sample-extension`)
- **Deliverables:** `examples/sample-extension` for a fictional organization ("Acme"): a `PolicyEnforcer` allowing one model, an `AuditSink` writing to a custom location, a `ContextPolicy` with an extra redaction pattern, a `GuardrailRule`, and a `SteeringSource`; each runs its TCK contract.
- **Acceptance:** the example extension is built as a separate artifact, enabled via `testotter.yaml` in a sample project of its tests (in `payments-unit` with T10.5), and changes behaviour as documented (denied model → exit 3, extra redaction visible in the audit count).

#### T10.7 Documentation
- **Status:** done — PR #42
- **Depends on:** T10.5, T10.6
- **Deliverables:** `docs/` — getting started (Gradle and CLI), spec format reference, steering authoring guide, drivers & probes guide, configuration reference (`testotter.yaml`, generated from the schema), extension authoring guide with TCK, adopting Testotter in private environments, error codes, FAQ.
- **Acceptance:** every configuration property, SPI, lint and guardrail rule is documented; docs link-check passes.

#### T10.8 Release 0.3 (Phase 1 MVP)
- **Status:** released — PR #48; `v0.3.0` released 2027-01-02 on Maven Central (with the steering packs), the Gradle Plugin Portal and GitHub Releases; the smoke test against the published artifacts passed. Open until the owner's pilot run with a real model (acceptance)
- **After the release:** done: `version` is `0.4.0-SNAPSHOT`; README, getting started, extensions guide and the example projects use `0.3.0`
- **Next step — pilot run (owner, closes T10.8, M10 and Phase 1):**
  1. In a copy of `examples/payments-unit` (with `examples/sample-extension` built next to it), set `agent.generate.adapter: anthropic` and `settings: { model: "<model ID>" }` in `testotter.yaml`, and allow the same ID in `acme-model-policy` (`settings: { model: "<model ID>" }`); the Acme policy rejects every other model. Export `ANTHROPIC_API_KEY` (or use `bedrock` with AWS credentials, `region` and prices).
  2. Delete the managed test and its lock (`src/testotterTest/java/com/acme/payments/RefundPolicySpecTest.java`, `testotter/locks/specs/refund-policy.md.lock.json`) and run `./gradlew testotterGenerate`, then `./gradlew check`. Record the report (`build/testotter/generate/report.md`), the cost and the audit file.
  3. Run `check` in CI for the copy with the JaCoCo report uploaded to SonarQube Cloud (or GitLab coverage).
  4. Report UX friction as issues. Then mark T10.8 `done`, M10 `done <date>` and Phase 1 67/67. Alternatively, the owner accepts the scripted-agent examples as the evidence and records that decision here.
- **Depends on:** T10.3, T10.5, T10.6, T10.7
- **Note (T10.5):** the example projects pin the plugin and the steering packs at `0.2.0`; this release bumps them to `0.3.0`, the first version with the packs on Maven Central.
- **Acceptance:** pilot project (an External Consumer or an example project) adopts Testotter end to end: baseline, specs, generation with a real model, `check` in CI with coverage published to SonarQube or GitLab, private extensions loaded through SPIs without modifying the core.

#### T10.9 Quality gate green and README badges
- **Status:** done — PR #24, #45, #46. The quality gate of `main` passes and its issue list is empty (2027-01-02): S1845 fixed in #45, S8786 in `FilePlans` and `ReferencedTypes` fixed in #46, S8569 and the two S8786 marker-pattern findings (`SpecSyntax.MARKER`, `Markers.ATTRIBUTE`) accepted by the owner
- **Depends on:** T7.7 · **LLD refs:** §20
- **Deliverables:**
  - README badges: CI, SonarQube Cloud quality gate, coverage, reliability, security and maintainability ratings, Maven Central version, license, Java 21.
  - The quality gate of `main` passes. Code issues are fixed. Issues that need a decision are resolved in SonarQube Cloud with the reason from the docs:
    - S8569, no dependency lock file: accept it. Dependency verification is not used (LLD §20/§21), the same decision as S6474.
    - The two S8786 findings on `SpecSyntax.MARKER` and `Markers.ATTRIBUTE`: accept them, or parse the markers in code. Both patterns are proven equal to the ones they replaced (#23); the remaining cost is quadratic only for a spec line with thousands of unclosed markers.
- **Acceptance:** the quality gate badge of `main` shows "Passed"; the SonarQube Cloud issue list (Security and Reliability, Medium and higher, Open or Confirmed) is empty; every badge renders and links to its source.
- **Prerequisites (repository owner):** resolving issues in SonarQube Cloud needs the owner's login.

#### T10.10 Test method names from scenario names
- **Status:** done — PR #44 (#43 merged into its stack branch, not `main`)
- **Depends on:** T10.2 · **Modules:** `testotter-generate`, `testotter-lang-java` · **LLD refs:** §10.3, §10.4, §10.6, §23
- **Deliverables:** the method name of a clause test is derived from the clause title (lower camel case, e.g. `## REFUND-001 Full refund` → `fullRefund`) instead of being chosen by the agent; the prompt names the method and the response parser rejects another name; a rule for two clauses with the same title in one spec (lint finding or ID suffix, decided in the task); existing generated tests keep their names until their clause is regenerated. Unit and integration levels. Owner proposal 2026-12-31.
- **Decisions (owner, 2027-01-01):** the names come from a default method `LanguageAdapter.testMethodNames(Spec)` (no names: the agent chooses); the clause block of the prompt names the method, the templates stay `@1`; two clauses with the same name are lint error TOL016 and `TOE-909` before any agent call; a name that is no Java identifier gets the lower-case ID prefix (`refund30Days`), a title without letters or digits the ID (`refund003`).
- **Acceptance:** a generated test of `REFUND-001 Full refund` is named `fullRefund`; an answer with another method name is a parser problem and is retried; two clauses with the same title are handled by the chosen rule.

---

## 5. Phase 2 and 3 Epics (outline)

| Epic | Content | Main LLD hooks |
|------|---------|----------------|
| E2.1 Mutation strength | PIT integration, L3 for unit clauses, `StrengthCheck` implementation | §10.5, §13 |
| E2.2 Semantic reviewer | `testotterReview` / `testotter review`, `review` lock field, opt-in failing on cached verdicts | §11.1 |
| E2.3 Importers | `Importer` SPI; `openapi` (with `operationId` tags), `interface`, `implementation`, `adopt` | HLD Importers, D7 |
| E2.4 Impact preview | full `impact` with cause breakdown and batch planning | §16.4, §25 |
| E2.5 Flake handling | reruns, quarantine list, flaky state in coverage | — |
| E2.6 Maven plugin | thin wrapper over `TestotterEngine` | §25 |
| E2.7 IntelliJ plugin | gutter links spec ↔ test, state badges, quick actions | — |
| E2.8 More agents | Kiro CLI, Copilot CLI, Codex CLI, OpenAI, Ollama | §14 |
| E2.9 SPI 1.0 | freeze `testotter-spi` and `testotter-tck` at 1.0; strict semver from then on | §24 |
| E2.10 Cross-platform CI on every PR | first task after Phase 1 (Release 0.3): macOS and Windows builds on every pull request and push to `main` instead of once per milestone (AGENTS.md); Windows a required check, macOS not (runner capacity) | §20 |
| E3.1 Other languages | Python/pytest, TypeScript (Vitest/Jest), Rust adapters | §9.1 |
| E3.2 Native CLI | GraalVM native image for non-JVM builds | O1, §27 |
| E3.3 SpecGate join | combined endpoint/clause report | §11.3 |
| E3.4 JaCoCo per-clause join | "code no clause reaches" | — |
| E3.5 Authoring assistant | spec drafting for non-technical authors | — |

---

## 6. Testing Strategy (summary)

See LLD §20. Gates per PR: unit tests, ArchUnit, Spotless, Error Prone; TCK contracts for every built-in extension; functional tests (TestKit) for plugin tasks; CLI tests on shared fixtures; examples built in CI with the scripted adapter. Live-model tests are manual or nightly, never blocking.

Quality bars: ≥ 85% line coverage on `testotter-core` and `testotter-engine`, ≥ 80% on every other module with production code (JaCoCo, enforced in `check`); every line and branch a change adds is covered unless it is unreachable, justified in the PR (T0.6); every lint rule, guardrail rule and verifier state has at least one positive and one negative test; every SPI has a TCK contract.

---

## 7. Risks and Mitigations (implementation)

| Risk | Mitigation |
|------|------------|
| JavaParser symbol resolution gaps (generics, Lombok, generated sources) | Phase 1 resolves only signatures needed for subject/support; fallback to compiled class reflection via ASM if parsing fails |
| Gradle configuration-cache incompatibilities | TestKit tests always run with configuration cache on |
| SPI churn breaks early extension authors | SPIs marked pre-1.0 until E2.9; every change goes through the TCK and is listed in `CHANGELOG.md` |
| Gradle and CLI behaviour diverge | Both are thin wrappers over `TestotterEngine`; shared fixtures compare their JSON outputs |
| LLM output format drift | Strict JSON schema + retry feedback; scripted adapter keeps CI independent of providers |
| Claude Code CLI flag changes | Flags pinned in one class; contract test with a fake CLI; version check at startup |
| Merge of generated classes breaks formatting | google-java-format applied after merge; hash ignores formatting |
| Scope creep into Phase 2 | Task cards are the contract; Phase 2 items go to the epics list |

---

## 8. Distribution Plan

### 8.1 Packaging

| Artifact | Channel |
|----------|---------|
| `io.github.testotter:testotter-junit`, `testotter-model`, `testotter-spi`, `testotter-tck`, `testotter-core`, `testotter-engine`, `testotter-lang-java` (from 0.1); `testotter-generate`, `testotter-agent-*`, `testotter-credentials-aws` (from 0.2) | Maven Central |
| `io.github.testotter.steering:junit-core`, `assertj`, `awaitility`, `aws-integration` | Maven Central (resources-only JARs, from 0.3) |
| Gradle plugin `io.github.testotter` | Gradle Plugin Portal |
| CLI distribution (`testotter-<version>.zip` / `.tar.gz`) | GitHub Releases |

Group ID and plugin ID live only in `gradle.properties`; change before the first public release if a domain is acquired.

### 8.2 Versioning and channels
- SemVer for all artifacts. `testotter-spi` and `testotter-tck` are released together with the same version; strict semver applies from 1.0 (E2.9).
- Lock file, baseline, coverage JSON and `testotter.yaml` carry their own format versions; a format change is a minor version bump with an automatic migration, or a major bump without one.
- Channels: `-SNAPSHOT` from `main` (GitHub Packages), `-rc.N` tags, stable tags.
- Steering packs are versioned independently (they are content).

### 8.3 Documentation and onboarding
- `docs/getting-started.md` per release mode: 0.1 manual (`lock`), 0.2+ generation; Gradle and CLI variants.
- Onboarding recipe for an existing project: add `testotter.yaml` → apply plugin or install CLI → `baseline` → write first spec → `generate` → commit spec + tests + lock → enable `check` / `testotter verify` in CI.
- Extension authoring: `docs/extensions.md` and `examples/sample-extension`.

### 8.4 Adoption
1. Dogfood on the `examples/` projects.
2. Pilot with one real service (unit level first), including at least one private extension built against the SPIs.
3. Add integration level once drivers/probes exist for that service.
4. Publish a case study and the steering packs learned from the pilot.

---

## 9. Success Metrics

| Metric | Target after pilot |
|--------|--------------------|
| Generation acceptance rate (clauses accepted without human change to spec/steering) | ≥ 70% |
| Clauses at L2+ in pilot service | ≥ 90% |
| `TEST_EDITED` incidents per month (should trend down as steering matures) | decreasing |
| Median generation cost per clause | < $0.05 |
| `verify` time on a 500-clause module | < 5 s |
| Baseline size (orphan burn-down) | decreasing every sprint |
| Private extensions requiring a core fork | 0 |

---

## Appendix A: `AGENTS.md` content (created by T0.1)

```markdown
# Testotter — instructions for coding agents

## Before you start
- Read docs/HLD.md (why) and docs/LLD.md (what, normative).
- Work on exactly one task card from docs/implementation-plan.md. Branch: t<id>-<slug>.
- Check that every "Depends on" task is merged.

## Rules
- The LLD is normative. If a task conflicts with it, stop and explain in the PR.
- Stay inside the modules listed in the task card.
- The deterministic path (testotter-core, testotter-engine, testotter-lang-java) must never depend on testotter-generate, testotter-agent-*, testotter-credentials-aws, java.net.http, the AWS SDK or any AI SDK (ArchUnit enforces this).
- Environment-specific behaviour goes behind an SPI in testotter-spi; the core never contains organization-specific names, endpoints or conventions.
- Every built-in extension must pass its TCK contract from testotter-tck.
- Never weaken or disable a test, never lower a threshold, never add @Disabled.
- Public API, SPI, file format, testotter.yaml, DSL or CLI changes must update the LLD in the same PR.
- Use Java 21 for every module (LLD O3), records for data, no Lombok.
- Tests: JUnit Jupiter 6 + AssertJ. Golden files live in src/test/resources/golden/.

## Definition of done
- ./gradlew build passes (and ./gradlew functionalTest when the task touches the plugin).
- Every acceptance criterion in the task card has a test that would fail without the change.
- Every line and branch you add is covered; the JaCoCo gate (≥85% line on testotter-core and testotter-engine, ≥80% elsewhere) passes.
- Checkstyle, PMD and CPD pass locally (and, once T7.7 is done, the SonarQube Cloud quality gate on the PR).
- PR description lists: task ID, LLD sections implemented, acceptance criteria → test names.
```

## Appendix B: Requirement → Task Traceability

| Req | Tasks |
|-----|-------|
| R1, R4, R15 | T2.1, T2.2, T10.4 |
| R2, R14 | T1.1–T1.5 |
| R3 | T9.1–T9.9 |
| R5, R6 | T2.3, T3.4, T4.1–T4.4, T6.4, T7.3 |
| R7 | T0.5, T8.1–T8.5, T10.3 |
| R8 | T5.1–T5.5, T7.4 |
| R9 | E2.3 |
| R10 | T9.4 |
| R11 | E2.1 (Phase 1: hook only) |
| R12 | T9.6 (TDD mode) |
| R13 | T9.3, T9.6 |
| R16 | T1.2 (tables), T9.3 |
| R17 | T2.3, T2.4, T9.7 |
| R19 | T9.6 |
| R20 | T9.2, T10.3 |
| R21 | T4.1, T4.3 |
| R22 | T0.5, T3.1 |
| R23 | T9.7 (working-tree diff; PR bot in CI) |
| R25 | T10.1, T10.2, T10.5 |
| R26 | E2.5 |
| R27 | T6.4 (Phase 1 cause listing), E2.4 |
| R28 | T0.5, T2.2, T5.5, T6.2, T6.3, T8.5, T9.2, T9.4, T10.6 |
| R29 | T6.1, T6.4, T6.5, T7.2 |
| R30 | T6.3, T9.6, T10.6 |

---

## Revision History

| Version | Date | Summary |
|---------|------|---------|
| 1.0 | 2026-12-19 | Initial plan: 45 task cards over 10 milestones, releases 0.1–0.3, distribution, metrics |
| 2.0 | 2026-12-20 | Aligned with HLD/LLD 2.0: SPI skeleton and TCK in M0; new milestone M6 (engine, `otter.yaml`, CLI, credentials, policy, audit); Gradle plugin as an engine wrapper; context policies and guardrails as SPIs; generation isolation via `GenerationService`; sample private extension; traceability for R28–R30 |
| 2.1 | 2026-12-20 | Product renamed Otter → Testotter ("Otter" is a registered trademark in software classes); Maven group and Gradle plugin ID `io.github.testotter`; package root `io.github.testotter`; module, task, configuration, annotation and file names prefixed `testotter`; lint rule codes OTL → TOL; error codes OTR → TOE |
| 2.2 | 2026-12-20 | Aligned with HLD/LLD 2.2 design review fixes: `fixtureHash` and test identity (T3.4, T4.1), pending clauses and `testotterPendingTest` (T1.2, T3.2, T7.1, T9.6), rename migration (T4.1, T7.5, T9.7), TOL001 prefix derivation and TOL012 (T1.4, T1.5), step-index coverage (T5.3) |
| 2.3 | 2026-12-25 | Aligned with HLD/LLD 2.3: new task T8.5 (AWS credential provider) and T6.3/T8.4 rewired; pending-expiry caching acceptance (T4.2, T7.3); `pendingFlag` in `InputsHash` (T2.4); lint lookups stubbed in T1.4/T1.5 and implemented in T2.2/T2.3; prompt templates in `testotter-lang-java` with checksum manifest (T3.1, T9.3, T10.2); manual lock entries with empty `templateId` (T2.4, T6.4) |
| 2.4 | 2026-12-25 | Java 21 for every module (LLD O3): T3.2 class version 65, Appendix A updated; JUnit Jupiter 6 for Testotter's own tests, `junit-jupiter-api` 5.10.x for `testotter-junit` (T0.1, T3.2, Appendix A) |
| 2.5 | 2026-12-25 | Rule 2.1.3 allows approved stacked PRs; task status line on every card (§2.2); T0.1 and T0.2 done; new tasks T0.6 (coverage gate), T0.7 (Checkstyle), T0.8 (PMD + CPD), all before T0.3; T7.7 (SonarQube Cloud) once the repository is public (LLD §20) |
| 2.6 | 2026-12-25 | T1.4 includes the new lint rule TOL013 (invalid spec syntax, LLD 2.10) |
| 2.7 | 2026-12-26 | New task T4.4 (deterministic pipeline integration tests, `integrationTest` source set in `testotter-core`) right after T4.1 (LLD 2.18 §20); T3.2 done |
| 2.8 | 2026-12-26 | T4.4 acceptance follows LLD §12.2: deleting a lock entry gives `TEST_EDITED`; deleting a managed test gives `MISSING_TEST` |
| 2.9 | 2026-12-26 | T5.1 reads Open Test Reporting XML instead of JUnit XML (LLD 2.25 §13); T7.1 enables it on the test tasks |
| 2.10 | 2026-12-26 | T5.5 names the module (`testotter-core`, `.report`) and `ReportPublisher` (LLD 2.29 §23.6) |
| 2.11 | 2026-12-27 | §2.2: PR numbers up to T7.5 refer to the archived original repository |
| 2.12 | 2026-12-28 | macOS/Windows builds once per milestone during Phase 1; E2.10 runs them on every PR afterwards |
| 2.13 | 2026-12-28 | §8.1: artifacts per release (0.1: seven modules and the plugin; no Maven Central plugin marker) |
| 2.14 | 2026-12-28 | Release 0.1 done, Plugin Portal approval pending (T7.6); 48/65 tasks; M9/M10 parallel streams and error-code ranges (§3) |
| 2.15 | 2026-12-28 | M9/M10 wave 1 done (T9.1–T9.5, T10.3, T10.4); 55/65 tasks; progress and pending items (§3) |
| 2.16 | 2026-12-28 | T10.9: green quality gate and README badges; 66 tasks |
| 2.17 | 2026-12-28 | T7.6: Plugin Portal approved, release smoke test passed; owner items updated (§3) |
| 2.18 | 2026-12-28 | T9.6: verification repositories deleted (T7.6, §3); T9.6 pending items done; the checks that need writing move from T9.6 to T9.7 |
| 2.19 | 2026-12-28 | T9.7: merge in the language adapter with google-java-format in process; T9.9 uses `processIsolation` with the formatter's JVM flags |
| 2.20 | 2026-12-28 | T9.8: pending items for the class paths of generation and the cross-drive follow-up updated |
| 2.21 | 2026-12-30 | T9.6–T9.8 done; 58/66 tasks; progress, next steps and pending items (§3); quality gate passes (T10.9); T10.2: `@TestotterFixtures` for integration test data |
| 2.22 | 2026-12-31 | T9.9, T10.1 and T10.6 done; M9 complete; 61/66 tasks; progress (§3) |
| 2.23 | 2026-12-31 | T10.2: owner decisions on the default class name of integration specs (`generate.integrationPackage`) and on G010 types; T10.2 pending items done (§3); new card T10.10 (method names from scenario names); 61/67 tasks |
| 2.24 | 2026-12-31 | T10.2 done; release 0.2.0; 62/67 tasks |
| 2.25 | 2026-12-31 | Release 0.2.0 published; M9 done; `0.3.0-SNAPSHOT`; release smoke test fix |
| 2.26 | 2026-12-31 | T10.5: in review; T10.5 pending items done (§3); T10.8 bumps the examples' pinned version (§3, card note); progress; owner decisions: release 0.2.1 or wait for 0.3, UX findings of T10.5 (§3) |
| 2.27 | 2026-12-31 | T10.5 done; 63/67 tasks; owner decisions: no 0.2.1 (examples work from 0.3), UX findings of T10.5 deferred (§3) |
| 2.28 | 2027-01-02 | T10.7 done; 64/67 tasks; T10.10 landed again on `main` (#43 merged into its stack branch) |
| 2.29 | 2027-01-02 | T10.10 done; 65/67 tasks; T10.9: Sonar `java:S1845` fixed (#45) |
| 2.30 | 2027-01-02 | T10.9: S8786 in `FilePlans` and `ReferencedTypes` fixed in code (#46); compact constructors of records in referenced types |
| 2.31 | 2027-01-02 | T10.9 done; 66/67 tasks; progress (§3); S8786 pending item resolved |
| 2.32 | 2027-01-02 | T10.8: in review; the steering packs are released with 0.3 |
| 2.33 | 2027-01-02 | Release 0.3.0 published; `0.4.0-SNAPSHOT`; examples pin 0.3.0; T10.8 open for the owner's pilot run (§3) |
