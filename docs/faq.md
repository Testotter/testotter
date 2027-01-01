# FAQ

## Does my build call an LLM?

No. `check`, `testotterVerify`, `testotter verify` and every other deterministic task read files and hashes only. An agent is called only when you run `testotterGenerate` or `testotter generate`. CI gates need no model access and no credentials.

## Do I need an agent at all?

No. In the [manual workflow](getting-started.md) you write the managed tests yourself and lock them with `testotterLock`. You still get drift detection and spec coverage. The `scripted` adapter replays canned answers, so you can try generation without a model.

## Can I edit a generated test?

Yes, but `verify` then reports `TEST_EDITED`, because the test no longer matches its lock. Review the change and run `./gradlew testotterLock --spec=<spec>`; the lock then records the test as manual. Prefer changing the spec, the steering or the support code and regenerating: that keeps the reason for the change in a reviewed input.

## What happens when I change production code?

- A change to the **subject's public API** (signatures, annotations, Javadoc) or to the support code, the steering or the prompt template makes the clauses `INPUTS_CHANGED`: a warning by default, a failure with `verify.inputsChanged: fail`. Regenerate or review and relock.
- A change to **method bodies** changes no input. The managed tests run in `testotterTest` like any other tests, so a behaviour change shows up as a failing test.

## Will regeneration rewrite all my tests?

No. Generation plans only clauses that are missing, changed or drifted; up-to-date clauses are `SKIPPED` unless you pass `--force`. Inside a managed class, only the methods of the regenerated clauses change; the other methods stay byte-identical.

## How do I keep the cost under control?

`agent.budget` caps each run by cost (`maxCostUsd`, default 5 USD), tokens and clauses; a call that could exceed the budget is not made. `--spec` and `--clause` limit a run, `--plan` (Gradle) or `--dry-run` (CLI) shows what would be generated without calling an agent, and `report.md` lists tokens and cost per clause.

## Why is it `--plan` in Gradle and `--dry-run` in the CLI?

Gradle reads `--dry-run` anywhere on the command line as its own option and skips every task. The Gradle option therefore has another name.

## A clause ended `AMBIGUOUS` or `FAILED`. What now?

`build/testotter/generate/report.md` lists the agent's questions (`AMBIGUOUS`) or the last problems it could not fix (`FAILED`). Answer the questions in the spec, make the clause more precise, add a support helper or an `> impl:` note, then generate again. Without `--strict` these clauses do not fail the build, so one run makes progress on many specs; use `--strict` in bots. Nothing is written for a clause that was not accepted.

## What do L0–L3 mean?

Coverage levels per clause: **L0** no managed test; **L1** a test exists but is not in sync, not run, failing or pending; **L2** in sync (or only `INPUTS_CHANGED`) and passed in this build; **L3** L2 and the test's strength verified. In Phase 1 integration clauses reach L3 when the test asserts every `Then` step; unit clauses stop at L2. `coverage.minPassing` and `coverage.minStrong` turn the shares into gates.

## What about my existing tests?

Hand-written tests in `src/test/java` stay as they are. Record them once with `./gradlew testotterBaseline`; after that, `verify` fails only for a new hand-written test that claims no clause, so tests either trace to a spec or are consciously left out (`verify.orphans.exclude`, `@TestotterExempt("reason")`).

## Which versions do I need?

JDK 21 or newer. Gradle 8.10 or newer, running on JDK 21 or newer. JUnit Jupiter 5.10 or newer, including 6.x. Output is identical on Linux, macOS and Windows, so lock files can be shared across machines.

## Maven, Bazel or another build tool?

Use the CLI (`testotter-<version>.zip` from the [GitHub releases](https://github.com/Testotter/testotter/releases)) and pass the layout and class paths explicitly: `--classpath` and `layout` in `testotter.yaml`. Add `io.github.testotter:testotter-junit` to your tests. Phase 1 has no Maven plugin.

## Other languages than Java?

Phase 1 supports Java with JUnit Jupiter. Other languages come through the `LanguageAdapter` SPI ([Writing an extension](extensions.md#languageadapter)).

## Can two specs share one test class?

No. Each spec has its own managed class; two specs that resolve to the same class fail generation with [`TOE-906`](errors.md#toe-906). Set `testClass` in one of them.

## How do I rename a clause ID?

Change the ID in the heading and add `<!-- testotter:renamed-from OLD-ID -->` to the clause, then run `testotterLock`. See [Spec format](spec-format.md#renames).

## Where are the reports?

Under `build/testotter/`: `lint/lint.json`, `verify/verify.json`, `coverage/` (`coverage.json`, `cobertura.xml`, `html/index.html`), `generate/` (`report.md`, `report.json`) and `audit/audit.jsonl`.

## Where do I report a problem?

In the [GitHub issues](https://github.com/Testotter/testotter/issues); see [SECURITY.md](../SECURITY.md) for vulnerabilities. Every error has a code and a hint, listed in [Error codes](errors.md).
