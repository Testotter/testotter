# Testotter — Low-Level Design

| Field | Value |
|-------|-------|
| Version | 2.70 |
| Status | Draft |
| Based on | HLD.md |
| Last Updated | 2027-01-02 |

---

## 1. Purpose and Scope

This document turns the Testotter HLD into a buildable design: modules, public interfaces, data formats, algorithms, Gradle wiring and test strategy. It is written so that a developer or a coding agent can implement Phase 1 (Java + JUnit Jupiter + Gradle) without further design decisions. Everything marked **Proposed decision** resolves an open item from the HLD and should be confirmed or changed before implementation starts.

Phase 1 scope (from HLD Phasing): spec format + lint, layered steering, Java adapter, unit and integration levels, `testotter-spi` + TCK, `TestotterEngine` + `testotter.yaml` + JVM CLI, Gradle plugin as a wrapper, policy enforcer + audit sink, lock + verifier + baseline, coverage (HTML / JSON / Cobertura), guardrails, agent adapters (Bedrock, Anthropic API, Claude Code CLI), budgets. Phase 2–3 items are referenced only where Phase 1 must leave room for them.

---

## 2. Resolved Open Items (Proposed decisions)

| # | HLD open item | Proposed decision | Rationale |
|---|---------------|-------------------|-----------|
| O1 | Core implementation language | **Java 21** for all modules; Gradle build scripts in Kotlin DSL. JVM CLI in Phase 1; GraalVM native-image CLI in Phase 3. | Same ecosystem as the Phase 1 target; JavaParser, PIT, JUnit Platform are Java libraries; one language for contributors and agents |
| O2 | Clause ID scheme | Author-assigned `PREFIX-NNN` (regex `^[A-Z][A-Z0-9]{1,15}-\d{3,5}$`). `testotter lint --fix` assigns the next free number for a prefix. Renames are explicit via `<!-- testotter:renamed-from OLD-ID -->` | Human-readable IDs in reports and test names; deterministic rename handling keeps the lock history |
| O3 | JUnit / Java baseline | User projects: **Java 21+** (the Gradle plugin and everything it loads run in the build JVM, so Gradle must also run on JDK 21+), **JUnit Jupiter 5.10+ or 6.x**. Generated code uses only JUnit APIs common to both. All Testotter artifacts compile for Java 21 | One Java level for every module, the Gradle daemon and generated tests; Java 21 is an LTS release; raising the minimum later is easy, lowering it is not |
| O4 | Guardrail rule set | Fixed set G001–G012 (§10.4); steering rules may declare additional lint counterparts using the same rule engine | Enforce the important rules deterministically |
| O5 | Prompt template versioning | Templates are text resources `prompts/<name>@<n>.md` of the language adapter, relative to the adapter's package (Java: `io/github/testotter/lang/java/prompts/`), exposed by `LanguageAdapter.promptTemplate` (§9.1); `<name>@<n>` is recorded in provenance and is part of `inputsHash` (empty for manual lock entries, §11.1); the text of a released ID never changes | Template changes trigger `INPUTS_CHANGED`, making regeneration explicit |
| O6 | Cobertura mapping | §11.4 | Standard tools render spec coverage on markdown |
| O7 | Distribution | Apache-2.0; Maven group **`io.github.testotter`** (namespace verified through the GitHub organization [github.com/Testotter](https://github.com/Testotter); no domain needed); Gradle plugin ID **`io.github.testotter`** | Change in one place (`gradle.properties`) before first publish |

---

## 3. Repository Layout

Monorepo, Gradle multi-project build, Kotlin DSL, version catalog.

```
testotter/
├── settings.gradle.kts
├── gradle/libs.versions.toml
├── build-logic/                             # convention plugins
│   └── src/main/kotlin/
│       ├── testotter.java-library.gradle.kts   # toolchain 21, spotless, errorprone
│       ├── testotter.maven-central.gradle.kts  # released modules: signed Maven Central upload
│       └── testotter.plugin-portal.gradle.kts  # the Gradle plugin: Plugin Portal upload
├── testotter-model/                         # pure data types, no dependencies
├── testotter-spi/                           # ALL extension interfaces (agent, language, steering source, context policy,
│                                            #   guardrail, policy enforcer, audit, credentials, report sink), versioned
├── testotter-core/                          # deterministic path (parser, lint, steering, lock, verifier, coverage, reporters)
├── testotter-engine/                        # TestotterEngine API, testotter.yaml loading, extension discovery, policy/audit plumbing
├── testotter-cli/                           # picocli front end over testotter-engine
├── testotter-tck/                           # compatibility kits (abstract contract tests) for every SPI
├── testotter-lang-java/                     # Java adapter (JavaParser, test discovery, AST hashing, guardrails, JUnit launcher, PIT)
├── testotter-agent-anthropic/
├── testotter-agent-bedrock/
├── testotter-agent-claude-code/
├── testotter-agent-scripted/                # deterministic fake adapter for tests and demos
├── testotter-credentials-aws/               # `aws` CredentialProvider (AWS SDK auth); generation class path only
├── testotter-generate/                      # AI path (planner, context builder, prompt renderer, orchestrator, validation loop)
├── testotter-junit/                         # runtime annotations for user projects (junit-jupiter-api, compileOnly)
├── testotter-gradle-plugin/
├── testotter-steering/                      # steering packs (resources only), one sub-project per pack
│   ├── junit-core/
│   ├── assertj/
│   ├── awaitility/
│   └── aws-integration/
├── examples/
│   ├── getting-started/                     # docs/getting-started.md sample, release smoke test
│   ├── sample-extension/                    # Acme private extension, Gradle project :sample-extension (§29)
│   ├── payments-unit/                       # end-to-end sample: unit level, Acme extension enabled (§20)
│   └── payments-integration/                # end-to-end sample: driver, probe, fixtures + LocalStack (§20)
└── docs/
```

### 3.1 Dependency rules

```
testotter-junit         → junit-jupiter-api 5.10.x, the oldest supported API (compileOnly)
testotter-model                     (no deps)
testotter-spi           → testotter-model
testotter-core          → testotter-model, testotter-spi, commonmark-java, snakeyaml-engine, jackson
testotter-lang-java     → testotter-spi, javaparser, google-java-format (formats managed classes in process, §10.6), junit-platform-launcher 1.10.x (compileOnly, the oldest supported API; §9.5), pitest (Phase 2)
testotter-engine        → testotter-core, testotter-spi (testotter-generate loaded only through an isolated class loader)
testotter-generate      → testotter-core, testotter-spi, jackson (agent answers, §10.3)
testotter-agent-*       → testotter-spi + own SDK (agent-scripted, agent-anthropic, agent-bedrock and agent-claude-code: + jackson, for their JSON; agent-bedrock: `bedrockruntime` without `netty-nio-client`, as it makes only synchronous calls)
testotter-credentials-aws → testotter-spi, AWS SDK v2 `auth` (runtime: `sts`, `sso`, `ssooidc` for web identity and IAM Identity Center)
testotter-cli           → testotter-engine, picocli
testotter-gradle-plugin → testotter-engine
testotter-tck           → testotter-spi, testotter-core (for `SteeringSourceContract`), junit-jupiter-api 5.10.x (oldest supported API), assertj
```

Enforced by ArchUnit tests (`DeterministicPathHasNoAiDependencyTest`): no class in `io.github.testotter.core..`, `io.github.testotter.engine..` or `io.github.testotter.lang..` may depend on `io.github.testotter.generate..`, `io.github.testotter.agent..` or `io.github.testotter.credentials.aws..`, and none may reference `java.net.http`, `software.amazon.awssdk..` or `com.anthropic..`. `testotter-engine` reaches generation only through the `GenerationService` interface in `testotter-spi`, loaded from a separate class loader (§25.3). This makes HLD decision D4 ("the build never calls an LLM") structural.

### 3.2 Java packages

| Module | Root package |
|--------|--------------|
| testotter-model | `io.github.testotter.model` |
| testotter-spi | `io.github.testotter.spi` (`.agent`, `.lang`, `.steering`, `.context`, `.guardrail`, `.policy`, `.audit`, `.credentials`, `.report`, `.generate`) |
| testotter-core | `io.github.testotter.core` (`.spec`, `.lint`, `.steering`, `.hash`, `.lock`, `.verify`, `.coverage`, `.report`, `.guardrail`, `.project`) |
| testotter-engine | `io.github.testotter.engine` |
| testotter-cli | `io.github.testotter.cli` |
| testotter-tck | `io.github.testotter.tck` |
| testotter-lang-java | `io.github.testotter.lang.java` |
| testotter-agent-* | `io.github.testotter.agent.<id>` |
| testotter-credentials-aws | `io.github.testotter.credentials.aws` |
| testotter-generate | `io.github.testotter.generate` |
| testotter-junit | `io.github.testotter.junit` |
| testotter-gradle-plugin | `io.github.testotter.gradle` |

---

## 4. Data Model (`testotter-model`)

All types are Java records, immutable, with `List.copyOf` in compact constructors.

```java
public record SourceRange(int startLine, int endLine) {}

public enum Level { UNIT, INTEGRATION }

public record Spec(
    Path path,                      // repo-relative, forward slashes
    int formatVersion,              // front matter `testotter:`
    Level level,
    Optional<String> subject,       // FQCN, unit level
    Optional<String> driver,        // integration level
    List<String> probes,
    List<String> fixtures,          // `@TestotterFixtures` names, integration level (T10.2)
    List<String> steering,          // extra steering rule-set IDs
    List<String> tags,
    Optional<String> environment,
    Optional<String> idPrefix,      // front matter `idPrefix` (lint TOL001)
    Optional<String> testClass,     // front matter `testClass`, overrides the generated class name
    boolean contextBodies,          // front matter `contextBodies` (D9 opt-in), default false
    Optional<Pending> pending,      // front matter `pending`, applies to every clause of the spec
    List<Clause> clauses) {}

public record Clause(
    ClauseId id,
    String title,
    List<Step> steps,
    Optional<ExampleTable> table,
    List<String> implNotes,
    Optional<ClauseId> renamedFrom,
    Optional<Pending> pending,      // clause pending marker; overrides the spec-level value (§5.5)
    SourceRange range,              // heading line .. last line of the clause
    Map<Integer, LineRole> lineRoles) {}   // per source line: HEADING, GIVEN, WHEN, THEN, AND, TABLE_ROW, NOTE, PROSE

public record ClauseId(String value) {}   // validated by regex in O2
public record Step(StepKind kind, String text, int line) {}
public enum StepKind { GIVEN, WHEN, THEN, AND, BUT, PROSE }
public record ExampleTable(List<String> header, List<List<String>> rows, int firstLine) {}
public record Pending(String ticket, LocalDate until) {}   // §5.5
```

`AND`/`BUT` inherit the role of the preceding keyword for coverage purposes (`effectiveKind`). A step's **index** is its 0-based position in `Clause.steps`; locks and agent responses refer to steps by index, never by file line (§10.3).

---

## 5. Spec Format (normative)

### 5.1 File discovery
- Default root `specs/`, glob `**/*.md`. Files without front matter key `testotter:` are ignored (allows README files).
- Spec path in lock files and reports is repo-relative with `/` separators.
- `SpecDiscovery.find(Path root, List<String> globs) → List<SpecFile(path, file, text, frontMatter)>`, sorted by path. Globs are relative to the project root with `/` separators; each `specs` root `r` (§26.1) becomes the glob `r/**/*.md` (default `specs/**/*.md`). `*` and `?` stay within one directory; a `**` segment matches zero or more directories. Absolute globs and `.`, `..`, `\` or empty segments are rejected. Only the literal directory prefix of each glob is walked; overlapping globs yield each file once. Files are read as UTF-8; invalid bytes are replaced, never fatal.

### 5.2 Front matter (YAML, between `---` lines at file start)

| Key | Type | Required | Notes |
|-----|------|----------|-------|
| `testotter` | int | yes | format version, currently `1` |
| `level` | `unit` \| `integration` | yes | |
| `subject` | string (FQCN) | unit: yes | class or interface under test |
| `driver` | string | integration: yes | name of an `@TestotterDriver` |
| `probes` | list<string> | no | names of `@TestotterProbe` classes |
| `fixtures` | list<string> | no | names of `@TestotterFixtures` classes: known-good test data for an integration spec (§10.2) |
| `steering` | list<string> | no | rule-set IDs added for this spec |
| `tags` | list<string> | no | used for filtering and reports |
| `environment` | string | no | free text; CI uses it to select specs |
| `testClass` | string (FQCN) | no | override of the generated class name; an integration spec without it needs `generate.integrationPackage` (§9.1) |
| `idPrefix` | string | no | clause ID prefix for new clauses (TOL001 auto-fix), e.g. `REFUND` |
| `contextBodies` | boolean | no | default `false`; `true` sends the subject's method bodies to the agent (D9 opt-in, recorded in provenance) |
| `pending` | map `{ticket, until}` | no | marks every clause of the spec as pending (§5.5) |

Unknown keys → lint warning `TOL010`. Keys that have no effect at the spec's level → lint warning `TOL014`: `driver`, `probes` and `fixtures` on a unit spec, `subject` and `contextBodies` on an integration spec (T10.1, T10.2).

`FrontMatterParser.parse(String text) → Optional<FrontMatterResult>`:
- Front matter is the text between a first line `---` and the next line `---` (a byte-order mark, CRLF and trailing spaces on the delimiter lines are accepted). It is YAML 1.2, core schema.
- Empty result (not a spec): no front matter, or front matter that is not a mapping with the key `testotter`. If the YAML is malformed or unterminated, a top-level line starting with `testotter:` makes the file a spec, so it is reported instead of skipped.
- `Parsed(FrontMatter, bodyLine)` holds the typed values of the table above, plus `unknownKeys` (`UnknownKey(key, line)`; nested keys dotted, e.g. `pending.owner`) and the line of every top-level key. `bodyLine` is the first line after the closing `---`.
- `Invalid(errors, bodyLine)` lists every `FrontMatterError(kind, key, line, message)`, ordered by line. Kinds: `UNTERMINATED`, `MALFORMED_YAML` (also non-string keys), `DUPLICATE_KEY`, `MISSING_KEY`, `WRONG_TYPE`, `INVALID_VALUE`. Lines are 1-based file lines; a missing top-level key reports line 1, a missing `subject` / `driver` the line of `level`, a missing `pending` field the line of `pending`.
- Required: `testotter` (decimal integer, must be 1), `level`, and `subject` for unit or `driver` for integration specs. A key with a YAML null value counts as absent. Strings accept any non-null scalar; lists must contain only such scalars; `contextBodies` must be a YAML boolean; `pending.until` must be an ISO date (`YYYY-MM-DD`). An empty `pending.ticket` is parsed and left to lint (TOL020).

### 5.3 Clauses
- A clause starts at a level-2 heading matching `^##\s+(?<id>[A-Z][A-Z0-9]{1,15}-\d{3,5})\s+(?<title>.+)$` and ends before the next level-1 or level-2 heading or EOF.
- Level-2 headings that do not match are lint error `TOL001` (missing ID) unless they are inside a fenced code block.
- Step lines: a line whose first word (case-insensitive) is `Given|When|Then|And|But`, optionally prefixed by a list marker (`-`, `*`, `1.`). The keyword must not be followed by a letter, digit, `_` or `-` (`Given-like` is prose; `Then,` is a step). Other non-empty lines inside a clause are `PROSE`.
- Implementation notes: blockquote lines starting with `> impl:`; multiple allowed; each becomes one `implNotes` entry.
- Example table: the first GFM table inside a clause. Header row = parameter names. Each data row becomes one invocation of a `@ParameterizedTest`. As in any CommonMark document, a table directly after a list item or paragraph line continues that paragraph; leave a blank line before it.
- Rename marker: HTML comment `<!-- testotter:renamed-from OLD-ID -->` anywhere inside the clause (§12.5).
- Pending marker: HTML comment `<!-- testotter:pending ticket=PAY-123 until=2027-01-31 -->` anywhere inside the clause (§5.5).

Parsing uses `commonmark-java` with the GFM tables extension and source spans enabled (`IncludeSourceSpans.BLOCKS_AND_INLINES`) to get exact line numbers.

`SpecParser.parse(SpecFile) → ParsedSpec(file, clauses, unidentifiedHeadings, markerErrors)` (with `path()`, `frontMatter()` from the file); `ParsedSpec.spec()` returns the `Spec` when the front matter is valid. Clauses are parsed even when it is not, so lint can report both. Details:
- **Lines.** All line numbers are 1-based lines of the file, front matter included. Front matter lines are blanked before Markdown parsing, so they never become blocks.
- **Headings.** ATX (`## …`, optional closing `#`s) and setext headings both count. The ID regex is applied to the heading text. A level-2 heading that does not match becomes `UnidentifiedHeading(line, text)` and still ends the previous clause. Level-3+ headings stay inside the clause as `PROSE` lines.
- **Range.** `range` runs from the heading to the last non-blank line before the next level-1/2 heading or EOF.
- **Steps.** Paragraph and list lines become steps. A line whose first word is a keyword gets that `StepKind`, and its `text` has the list marker and keyword removed. Every other such line is a `PROSE` step with the list marker removed. Fenced and indented code, table rows, blockquotes, HTML blocks, sub-headings and lines outside any block (thematic breaks, link definitions) are not steps.
- **Effective kind.** `Steps.effectiveKinds(steps)`: `AND`/`BUT` take the kind of the nearest preceding `GIVEN`/`WHEN`/`THEN`; `PROSE` steps are skipped. A leading `AND`/`BUT` keeps its own kind.
- **`lineRoles`.** Every non-blank clause line gets one role:
  - `HEADING`: the clause heading;
  - `GIVEN`, `WHEN`, `THEN`: step lines, by their effective kind (`AND` only for a leading `And`/`But`);
  - `TABLE_ROW`: lines of any table, including the delimiter row;
  - `NOTE`: `> impl:` lines and marker-only lines;
  - `PROSE`: everything else.
- **Tables.** `ExampleTable.firstLine` is the header line. Cell text is the cell's literal text: inline markup is dropped and `\|` becomes `|`.
- **Markers** may appear on any non-code line and are removed from the step text.
  - `renamed-from` takes exactly one clause ID.
  - `pending` takes exactly `ticket=…` and `until=YYYY-MM-DD`, and values may be double-quoted. An empty ticket is accepted here and reported by lint (TOL020).
  - A malformed, unknown (`testotter:<other>`) or repeated marker becomes a `MarkerError(line, marker, message)`, and the clause keeps the first valid value.

### 5.4 Normalization for `clauseHash`
Input: the clause's source lines excluding the heading's ID token, rename and pending markers, and blank lines.
1. Strip list markers and leading/trailing whitespace from every line.
2. Collapse internal whitespace runs to one space.
3. Lowercase the step keyword only (`Given` → `given`); keep the rest case-sensitive.
4. Tables: trim each cell, rebuild as `|a|b|` without alignment rows.
5. Join with `\n`, UTF-8, SHA-256 → `sha256:<hex>`.

Consequence: reflowing whitespace or switching `-` to `*` does not cause drift; changing a value or a word does. Renaming a clause ID or adding/removing a pending marker does not change `clauseHash`.

`ClauseNormalizer.normalize(specText, clause)` / `clauseHash(specText, clause)` read the clause's lines from the spec text by `range` and `lineRoles`:
- the heading line becomes the title alone (no `#`s and no ID);
- marker-only lines disappear, and markers inside a line are removed;
- only step lines (`GIVEN`/`WHEN`/`THEN`/`AND` roles) have their keyword lowercased;
- table rows are split on unescaped `|`, outer pipes are optional, and the delimiter row is dropped;
- every other line, code included, keeps its text after steps 1–2.

Normalization works line by line, so "whitespace reflow" means spacing within lines: indentation, runs of spaces or tabs, trailing spaces and blank lines. Re-wrapping a paragraph onto different lines changes the hash. `Hashes.sha256(text)` hashes UTF-8 text as `sha256:<hex>`.

### 5.5 Pending clauses (TDD)
A clause is **pending** when its behaviour is specified but not yet implemented. Pending is declared in the spec, not only in test code, so it can exist before any test does.
- **Sources:** the clause marker (§5.3) or spec front matter `pending:`; the clause marker wins. `ticket` is free text and must not be empty; `until` is an ISO date.
- **Scope:** effective only when `verify.pending.enabled` is true. Otherwise the verifier ignores pending (lint still validates the syntax, TOL020).
- **Generation (§10.5):** with `--tdd`, a pending clause may be generated as a test that is expected to fail against the current implementation. The accepted method is annotated `@TestotterPending(ticket, until)`, copied from the spec.
- **Execution:** `@TestotterPending` carries the JUnit tag `testotter-pending`. The Gradle plugin excludes that tag from `testotterTest` and `testotterIntegrationTest` and runs those tests in `testotterPendingTest`, which is not a gate (§16.4). A red pending test therefore never breaks `check`.
- **Verification (§12.2):** state `PENDING` (with or without a test) through `until` (inclusive), then fail. The evaluation date is the current UTC date from the engine clock (`EngineEnvironment`, §25.1), so every machine and time zone agrees on the boundary; the Gradle task declares it as an input (§16.4).
- **Resolution:** the pending flag is part of `inputsHash` (§8) and is set only while pending is enabled. Removing the marker (or disabling `verify.pending.enabled`) makes the clause `INPUTS_CHANGED`; `generate` then removes `@TestotterPending` without an agent call, runs the test and relocks it if it passes. If it fails, the clause goes through the normal generation loop.

---

## 6. Lint (`io.github.testotter.core.lint`)

`Linter.lint(SpecSet) → List<LintFinding(ruleId, severity, path, line, message, Optional<Fix>)>`

Rules that need data from other components read it through lookup interfaces in `io.github.testotter.core.lint`, so lint does not depend on how that data is produced:

| Lookup | Answers | Used by | Implemented by |
|--------|---------|---------|----------------|
| `SymbolLookup` (in `testotter-spi`, `io.github.testotter.spi.lang`) | does a subject class / driver / probe / fixtures class exist? | TOL005, TOL006 | language adapter: `LanguageAdapter.symbols(layout)` (§9.1) |
| `LockLookup` | lock keys of a spec and the `previousIds` of each entry | TOL007, TOL012 (and its fix) | lock store (§11.1) |
| `SteeringLookup` | rule-set IDs defined by any steering layer | TOL011 | steering resolver (§7.2) |
| `TestClassLookup` | why the managed test class of a spec cannot be named | TOL015 | language adapter: `TestClassLookup.planned(adapter, FilePlanSettings)` reports the message of the error that `planFile` throws (§9.1) |
| `TestMethodLookup` | the test method name of each clause of a spec | TOL016 | language adapter: `TestMethodLookup.of(adapter)` is `testMethodNames` (§9.1); `TestMethodLookup.NONE` has no names |

| Rule | Severity | Check | Auto-fix |
|------|----------|-------|----------|
| TOL001 | error | level-2 heading without clause ID | assign the next free ID; prefix from front matter `idPrefix`, else the dominant prefix of the spec's existing clauses, else derived from the file name (uppercased, non-alphanumerics removed, truncated to 16 characters: `refund.md` → `REFUND`); if no valid prefix results, no auto-fix |
| TOL002 | error | duplicate clause ID in the module | — |
| TOL003 | error | clause has no `Then` step and no table | — |
| TOL004 | warn | vague timing words (`quickly`, `soon`, `eventually`) without a bound | — |
| TOL005 | error | unit spec without `subject`, or subject class not found (via language adapter) | — |
| TOL006 | error | integration spec references unknown driver/probe/fixtures, or lists a probe or fixtures name more than once | — |
| TOL007 | error | `renamed-from` points to an ID that is neither a lock key nor in any entry's `previousIds` (§12.5) | — |
| TOL008 | warn | clause longer than 25 steps (split it) | — |
| TOL009 | error | table header names not valid identifiers | — |
| TOL010 | warn | unknown front matter key | — |
| TOL011 | error | spec `steering:` references a rule-set ID that no layer defines | — |
| TOL012 | warn | `renamed-from` marker whose migration is complete (old ID already in the entry's `previousIds`) | remove the marker |
| TOL013 | error | invalid front matter (YAML syntax, unterminated, missing `testotter`/`level`, wrong types or values) or an unknown `testotter:` marker, unless a rule above or TOL020 covers the key or marker | — |
| TOL014 | warn | front matter key that has no effect at the spec's level (§5.2) | — |
| TOL015 | error | integration spec whose managed test class cannot be named: no `testClass` and no `generate.integrationPackage`, or a spec directory or file name that gives no valid class name (§9.1) | — |
| TOL016 | error | two clauses of a spec whose titles give the same test method name (§9.1, T10.10) | — |
| TOL020 | error | `@TestotterExempt` with an empty reason; `@TestotterPending`, a pending marker or front-matter `pending` with an empty ticket or an invalid `until` date | — |

`--fix` writes changes in place, preserving all other bytes.

Auto-fix details:
- **API.** `LintFixer.apply(text, List<Fix>) → String` rewrites only the fixed lines; every other line keeps its bytes and its own terminator (`\n`, `\r\n`, `\r`), and a deleted line loses its terminator too. Two fixes for one line, or a fix for a line that does not exist, throw `IllegalArgumentException`. `LintFixer.fix(SpecSet, findings) → List<String>` applies each spec's fixes, writes the changed files (UTF-8) and returns their paths.
- **TOL001 numbers.** The next free number for a prefix is one more than the highest number used with that prefix by any clause of the module, any lock key of the module's specs, or any of their `previousIds`. Several headings in one run get successive numbers, in path and line order, formatted with at least three digits. No fix is offered when the heading text is empty or is itself a clause ID, when the prefix does not match `[A-Z][A-Z0-9]{1,15}` (for example `1.md`, `a.md`), or when the number would exceed five digits. Ties for the dominant prefix go to the alphabetically first prefix. The ID is inserted after `## ` (ATX) or after the leading spaces of a setext heading's text line.
- **TOL012 fix.** Removes the `renamed-from` marker from its line; trailing whitespace left behind is stripped, and the line is deleted if nothing else remains.
- **Idempotency.** Fixed specs produce no fixable findings, so a second `--fix` changes nothing.

API and rule details:
- **Linter.** `new Linter(LintContext(SymbolLookup, LockLookup, SteeringLookup, TestClassLookup, TestMethodLookup)[, rules])` (a constructor without the `TestMethodLookup` uses `NONE`); `.lint(SpecSet(List<ParsedSpec>)) → List<LintFinding>`. Findings are ordered by path, line, rule ID and message.
- **Rules.** `LintRule { id(); severity(); check(SpecSet, LintContext) }`; `Severity { ERROR, WARN }`; `Fix(line, Optional<String> replacement)`, where an empty replacement deletes the line.
- **Lookups:**
  - `SymbolLookup.classExists(fqcn)`, `driverExists(name)`, `probeExists(name)`, `fixturesExists(name)`;
  - `LockLookup.keys(specPath)`, `previousIds(specPath, key)`;
  - `SteeringLookup.isDefined(ruleSetId)`;
  - `TestClassLookup.problem(spec) → Optional<String>`; the engine passes `planned(adapter, FilePlanSettings(specs, generate.integrationPackage))`.
- **Per-rule details:**
  - TOL002 reports every occurrence after the first in path order, naming the first `path:line`.
  - TOL004: a bound is a number with a time unit (`ms`, `s`, `seconds`, `min`, `h`, `days`, …) in the same step.
  - TOL005/TOL006 also report missing `subject`/`driver` and wrong types of those keys from the front matter parser. TOL006 reports at the `driver`/`probes`/`fixtures` line; a probe or fixtures name listed more than once is reported once (`probe <name> is listed more than once`, `fixtures <name> is listed more than once`), and only its first occurrence is looked up (`unknown probe: <name>`, `unknown fixtures: <name>`).
  - TOL007 also reports malformed `renamed-from` markers. It reads the spec's own lock (keys and every entry's `previousIds`).
  - TOL008 counts keyword steps, not prose.
  - TOL014 reports each such key at its line (`'<key>' has no effect on <level> specs`), only for valid front matter; the key's value is still parsed and type-checked.
  - TOL016 asks the lookup for every spec with valid front matter and reports each clause whose name an earlier clause (in spec order) already has, at the clause heading: `test method name <name> of <ID> is also the name of <first ID> (line <n>); give the clauses different titles`. A clause whose ID repeats an earlier one is TOL002's. An adapter without names gives no finding.
  - TOL015 asks the lookup for every integration spec with valid front matter and reports its problem at the `level` line, with the message of `TOE-303` (§9.1), such as `integration spec specs/a.md has no 'testClass' and generate.integrationPackage is not set`. Unit specs are not asked (TOL005 covers them).
  - TOL009: headers must match `[A-Za-z_][A-Za-z0-9_]*`.
  - TOL020 in lint covers the spec: front matter `pending` errors, pending-marker errors and empty tickets. The `@TestotterExempt`/`@TestotterPending` parts are checked on test code by the language adapter (§9).
- **Lines.** Findings on a front matter key use that key's line. Marker findings use the marker's line.
- **`lint.json`.** Written by `LintReport.toJson/write` (Jackson, pretty-printed):

```json
{ "format" : 1, "errors" : 1, "warnings" : 0,
  "findings" : [ { "ruleId" : "TOL001", "severity" : "error", "path" : "specs/refund.md",
                   "line" : 12, "message" : "…", "fixable" : true } ] }
```

---

## 7. Steering (`io.github.testotter.core.steering`)

### 7.1 Steering file format
Markdown with front matter; one file = one rule set.

```markdown
---
id: assertj
title: AssertJ assertions
appliesTo: [unit, integration]      # default: both
overrides: []                       # rule IDs from earlier layers this set replaces
rules:
  - id: assertj.no-hamcrest
    lint: { forbidImport: "org.hamcrest.*" }
  - id: assertj.no-junit-asserts
    lint: { forbidCall: "org.junit.jupiter.api.Assertions.assert*" }
---
Use AssertJ (`assertThat`) for all assertions. Prefer `assertThatThrownBy` for exceptions.
Use `extracting` and `satisfies` instead of multiple getters ...
```

- The markdown body is natural-language guidance for the agent.
- `rules[].lint` declares deterministic counterparts enforced by guardrails (§10.4). Supported Phase 1 checks: `forbidImport`, `forbidCall`, `forbidAnnotation`, `requireImport`, `maxTimeoutSeconds`.
- `optional: true` (default `false`) makes the set opt-in: it applies only to specs that name it in `steering:` (§7.2).

Parser (`SteeringParser.parse(RuleSetDocument) → RuleSet`):
- Types: `RuleSet(id, title, appliesTo, overrides, optional, rules, body, origin)`; `SteeringRule(id, Optional<LintCheck> lint)`; `LintCheck` is sealed (`ForbidImport`, `ForbidCall`, `ForbidAnnotation`, `RequireImport` with a non-blank `pattern`; `MaxTimeoutSeconds` with `seconds ≥ 1`). `check()` and `argument()` give the SPI `SteeringLint` values (§23.10).
- Keys: `id` (required), `title` (default: the ID), `appliesTo` (non-empty list of `unit`/`integration`, default both), `overrides` (list of rule IDs), `optional` (boolean), `rules` (list of `{id, lint}` mappings, `lint` optional). Rule-set and rule IDs are lower-case words joined by `.` or `-` (`[a-z0-9]+([.-][a-z0-9]+)*`); rule-set IDs starting with `clause.` are reserved for clause notes. `lint` holds exactly one check.
- Errors: missing front matter, YAML errors, unknown or duplicate keys, wrong types, invalid IDs, duplicate rule IDs and unknown lint checks are all collected and thrown together as `InvalidSteeringException` (`TOE-201`), each as `origin:line: message` with the file line.
- The body is the markdown after the closing `---`, with `\n` line breaks, leading blank lines removed and trailing whitespace stripped.

### 7.2 Layers and resolution
Order (later wins): packs → repo `testotter/steering/` → module `<module>/testotter/steering/` → spec front matter `steering:` → clause `> impl:` notes.

Algorithm (`LoadedSteering.load(sources, context)`, then `SteeringResolver.resolve(steering, spec, clause) → EffectiveSteering`; `resolve(steering, spec)` stops after step 4, for the prompt of a generation unit, §10.5):
1. Load the documents of every `SteeringSource` (§23.5), sorted by layer (packs, repo, module), then `order()`, then extension ID; within a source, in the order it returns them. Packs are resolved from the `testotterSteering` Gradle configuration (JARs containing `testotter-steering/*.md`). Every document is parsed (§7.1).
2. Replace by ID: a later rule set with the same `id` replaces the earlier one and takes its place at the end of the order.
3. Filter: keep the sets whose `appliesTo` contains the spec's level and that are not `optional`. Then append, in the order of the spec's `steering:` list, the named sets that exist and apply to the level, optional or not; a named set appears once, at its position in that list. Unknown names are skipped here and reported by lint TOL011 (error); `LoadedSteering` is the lint `SteeringLookup`, and optional sets count as defined.
4. Overrides: for each remaining set in order, its `overrides` remove the named rules from the sets before it. A set that was filtered out in step 3 overrides nothing.
5. Clause `implNotes` are appended as a synthetic rule set `clause.<ID>` (title `<ID> implementation notes`, body: the notes joined with `\n`, no rules).

`EffectiveSteering(List<RuleSet> sets, String renderedMarkdown, String hash)`, with `lints() → List<SteeringLint>` (rules with a lint check, in set and rule order) and `view() → EffectiveSteeringView` (§23.10).
- `renderedMarkdown`: per set `## <title>`, then a blank line and the body if it is not empty, each followed by `\n`; sets are separated by a blank line. Origins are not rendered, so moving a steering file does not change the hash.
- `hash` (`steeringHash`, §8) = `sha256(renderedMarkdown + "\n" + lintsJson)`, where `lintsJson` is the compact JSON array of `{"ruleId","check","argument"}` objects in `lints()` order.

### 7.3 Built-in packs (`testotter-steering/*`)

Each pack is a resources-only JAR with one rule set, `testotter-steering/<id>.md`; the rule-set ID is the module name. No pack is `optional`: adding it to `testotterSteering` (or `steering.packs`) opts in. Rules are declared only for lint checks (an `overrides` entry removes a rule, never body text), named `<pack ID>.<rule>`. Packs do not repeat the built-in guardrails (G002 `@Disabled`, G004 `Thread.sleep`, G005 timeout bounds), so a violation is reported once.

Lint patterns (shared with G012, §10.4) match the resolved fully qualified name: the imported type or member (static imports included), the annotation type, or `Type.method` for calls. `*` matches any characters, dots included; every other character matches exactly.

| Pack | `appliesTo` | Guidance | Lint rules |
|------|-------------|----------|------------|
| `junit-core` | unit, integration | `@DisplayName("<clause ID> <clause title>")`; arrange, act, assert; one behaviour per test; no logic in tests; independent tests | `junit-core.no-junit4-test` forbidImport `org.junit.Test`; `.no-junit4-assert` forbidImport `org.junit.Assert*`; `.no-junit4-runner` forbidImport `org.junit.runner.*`; `.no-junit3` forbidImport `junit.framework.*`; `.no-test-order` forbidAnnotation `org.junit.jupiter.api.Order`; `.no-method-order` forbidAnnotation `org.junit.jupiter.api.TestMethodOrder` |
| `assertj` | unit, integration | AssertJ only; exceptions, collections, objects, decimals, soft assertions | `assertj.no-hamcrest` forbidImport `org.hamcrest.*`; `assertj.no-junit-asserts` forbidCall `org.junit.jupiter.api.Assertions.assert*` |
| `awaitility` | unit, integration | eventual outcomes with `untilAsserted`; bounded waits (`atMost`, bound from the clause, within `generate.maxTimeoutSeconds`); poll intervals; `during` for "stays true" | `awaitility.no-forever` forbidCall `org.awaitility.core.ConditionFactory.forever` |
| `aws-integration` | integration | act only through the driver, observe only through probes inside bounded waits; idempotent setup with unique identifiers; no shared mutable state | `aws-integration.no-direct-sdk` forbidImport `software.amazon.awssdk.*` (support code may use the SDK; guardrails check only generated files) |

- **Timeouts.** Packs set no `maxTimeoutSeconds`; the configured `generate.maxTimeoutSeconds` (G005) is the only bound.
- **Versions.** Pack modules build with the project version until they are first published (0.3, plan §8.1); independent pack versions (plan §8.2) start with that release. From 0.3 they are released modules (`testotter.maven-central`, §20): Maven Central under `io.github.testotter.steering`, at the project version (`junit-core:0.3.0`), and the staging repository for the functional tests and the example projects.
- **Tests.** Each module's test loads its built JAR with `JarSteeringSource`, resolves a unit and an integration spec with `SteeringResolver` and compares the rendered markdown with `src/test/resources/golden/<id>.md` and the lints with the expected list; it also checks each lint pattern against one name it must match and one it must not. A text change of a pack changes `steeringHash` for every user, so it needs the golden update too.

---

## 8. Hashing (`io.github.testotter.core.hash`)

| Hash | Input | Computed by |
|------|-------|-------------|
| `clauseHash` | normalized clause text (§5.4) | core |
| `steeringHash` | effective steering (§7.2) | core |
| `subjectHash` | unit: public API signature of the subject (types, method signatures, annotations, Javadoc) as canonical text; integration: driver + probe signatures + full source of the spec's fixtures classes (§9.4) | language adapter |
| `supportHash` | canonical text of the support index (§10.2) | language adapter |
| `templateId` | prompt template ID `<name>@<n>` from `LanguageAdapter.promptTemplate(level)` (§9.1); empty for manual lock entries (§11.1) | language adapter |
| `inputsHash` | SHA-256 of `steeringHash + subjectHash + supportHash + templateId + pendingFlag` joined with `\n`; `pendingFlag` = `pending` if the clause is effectively pending (clause marker, else spec front matter, §5.5) **and** `verify.pending.enabled` is true, otherwise empty | core |
| `testHash` | normalized AST of the test method (§9.3) | language adapter |
| `fixtureHash` | normalized AST of the managed test class without its clause methods (§9.3) | language adapter |

All hashes are formatted `sha256:<64 hex>`.

`InputsHash` (`io.github.testotter.core.hash`):
- `of(steeringHash, subjectHash, supportHash, templateId, pendingFlag)` hashes the five components joined with `\n`.
- `effectivePending(spec, clause)`: the clause's pending marker, else the spec's front-matter `pending` (§5.5).
- `pendingFlag(spec, clause, pendingEnabled)`: `pending` when the clause is effectively pending and `verify.pending.enabled` is true, otherwise empty.
- `templateId(manualEntry, currentTemplateId)`: empty for lock entries with `provenance.agent = "manual"` (`Provenance.isManual()`, §11.1), otherwise the adapter's current template ID.

---

## 9. Language Adapter SPI (`testotter-spi`, package `io.github.testotter.spi.lang`) and Java Adapter

### 9.1 SPI

```java
public interface LanguageAdapter extends TestotterExtension {   // id() = "java"
    SubjectModel describeSubject(Spec spec, ProjectLayout layout);     // signatures, Javadoc; no bodies by default
    SymbolLookup symbols(ProjectLayout layout);                       // lint TOL005/TOL006 (§6)
    SupportIndex indexSupport(ProjectLayout layout);
    TestDiscovery discoverTests(ProjectLayout layout);       // managed + unmanaged, with TOL020 problems
    String testHash(DiscoveredTest test);
    String renameClause(DiscoveredTest test, ClauseId newId); // clause rename (§12.5): the file's new text
    String fixtureHash(Path testClassFile);                  // per managed test class (§9.3)
    GeneratedFilePlan planFile(Spec spec, FilePlanSettings settings);   // target path + class name
    default Map<ClauseId, String> testMethodNames(Spec spec) { return Map.of(); }   // T10.10
    PromptTemplate promptTemplate(Level level);              // current template; verify reads only id(), generate renders text()
    List<GuardrailRule> guardrailRules();                    // built-in rules of this language (§10.4)
    CompileResult compile(List<GeneratedFile> files, ProjectLayout layout);
    TestRunResult run(List<String> testIds, ProjectLayout layout, Duration timeout);   // timeout per test (§9.5)
    MergeResult merge(MergeRequest request);                 // generation only: merge + format (§10.6)
}

public record PromptTemplate(String id,                // "junit-unit@1"
                             String text) {}           // markdown template rendered by testotter-generate (§10.3)

public record FilePlanSettings(List<String> specRoots,          // `specs` (§26.1), with /
                               Optional<String> integrationPackage) {}   // generate.integrationPackage

public record ProjectLayout(Path projectDir, List<Path> mainSources, List<Path> supportSources,
                            List<Path> managedTestSources, List<Path> handWrittenTestSources,
                            List<Path> compileClasspath, List<Path> testRuntimeClasspath,
                            List<Path> integrationCompileClasspath, List<Path> integrationRuntimeClasspath,
                            Path outputDir) {    // compile output of generated classes (§9.5)
    Path managedRoot(Level level);                 // managedTestSources: unit root first, then integration
    ProjectLayout forLevel(Level level); }         // the class paths that compile and run a level's tests

public record DiscoveredTest(String id,            // "com.acme.FooSpecTest#bar"
                             Path file, SourceRange range,
                             boolean managed,       // located in managed sources
                             Optional<ClauseId> clause,  // from @TestotterClause
                             Optional<String> specPath,  // from @TestotterSpec on the class
                             Optional<String> exemptReason,
                             Optional<Pending> pending) {}
```

`planFile` (Java, T9.3, T10.2): the class is front matter `testClass`, else `<subject FQCN>SpecTest` for a unit spec (no `subject` is `TOE-301`); `path` is the class's file relative to the managed test source root of the spec's level (`com/acme/RefundServiceSpecTest.java`). An integration spec without `testClass` gets `<generate.integrationPackage>[.<directories below the spec root>].<file name in PascalCase>SpecTest`:
- The spec root is the longest root of `specs` that contains the spec path (trailing `/` ignored); each directory below it is one package segment as written. The file name without `.md` is split at every character that is not a letter or digit, and each word starts with an upper-case letter: `specs/shipments/shipment-api.md` with `integrationPackage: org.myservice.integ` gives `org.myservice.integ.shipments.ShipmentApiSpecTest`, under the integration managed root (Gradle source set `testotterIntegrationTest`, or `layout.managedTests.integration` in the CLI).
- `TOE-303` (lint TOL015), and the default package is never used: `generate.integrationPackage` is unset or not a Java package name (keywords included), the spec is below no spec root, a directory is not a Java identifier (`my-dir`, `new`, `v1.2`), or the file name gives no Java identifier (`2fa.md`, `-.md`). `generate` plans every spec before any agent call (§25.2), so one such spec stops it.
- Moving or renaming the spec file renames its class. The existing managed class then has another name than the planned one, and generation skips the unit with the class-mismatch message (§10.5) until the class is renamed or `testClass` is set to the old name.
- `FilePlanSettings` holds the spec roots and the setting; the engine, the orchestrator and lint (TOL015) pass the effective configuration's values.

`testMethodNames` (T10.10) names the test method of every clause of a spec; the default, no names, lets the agent choose as before. The prompt names the method of each target clause (§10.3), the response parser rejects another name, the Java adapter's G007 checks the source (§10.4), lint TOL016 reports two clauses with the same name (§6), and `generate` refuses such a spec before any agent call (`TOE-909`, §25.2). Only regenerated clauses get the name: the methods of other clauses keep theirs, so a managed class may mix names until every clause has been regenerated; a kept method that already has a regenerated clause's name is a merge problem (§10.6). Java (`MethodNames`): the title is split into words at every character that is not a letter or digit (`Character.isLetterOrDigit`); the first word is lower-cased (entirely if it is all capitals, else its first character), every other word starts with an upper-case character and keeps the rest (`## PAYINT-001 A captured payment publishes a PaymentCaptured event` → `aCapturedPaymentPublishesAPaymentCapturedEvent`, `HTTP error returns 404` → `httpErrorReturns404`). A name that is not a Java identifier of release 21 (`SourceVersion.isName`: a leading digit, a keyword or literal) or is `yield` gets the ID prefix in lower case in front, with its first character upper-cased (`REFUND-003 30 days after delivery` → `refund30DaysAfterDelivery`, `New` → `refundNew`); since the prefix starts with a letter and the rest with a digit or capital, the result is always valid. A title without letters or digits gives the ID in lower case without its hyphen (`refund003`).

`managedTestSources` lists the unit root first and the integration root second; `managedRoot(level)` returns the root of a level (`IllegalStateException` if the layout has none). The engine and the plugin build them in that order.

Class paths per level (T10.5): `compileClasspath` and `testRuntimeClasspath` compile and run unit tests; `integrationCompileClasspath` and `integrationRuntimeClasspath` integration tests. The constructors without the integration class paths use the unit ones for both levels, so the CLI and the engine's configured layout keep one pair. `forLevel(UNIT)` returns the layout itself; `forLevel(INTEGRATION)` a copy whose `compileClasspath` and `testRuntimeClasspath` are the integration class paths. The orchestrator passes `forLevel(<spec level>)` to `compile` and `run` (§9.5, §10.5).

`outputDir` is where `compile` writes the generated classes (§9.5). A constructor without it uses `ProjectLayout.DEFAULT_OUTPUT_DIR`, `build/testotter/generate/classes` in the project directory; the front ends set it for generation (T9.8, T9.9).

Discovered via `ServiceLoader<LanguageAdapter>` and selected by `language` in `testotter.yaml` (§24). `guardrailRules` returns the adapter's built-in `GuardrailRule` set (§10.4); the adapter does not evaluate rules itself. The remaining value types are listed in §23.10.

### 9.2 Java adapter: test discovery
- Parse every `.java` file in managed and hand-written test source sets with JavaParser (language level 21).
- A test method = method annotated with `@Test`, `@ParameterizedTest`, `@RepeatedTest`, `@TestFactory` or `@TestTemplate` (simple or qualified name).
- `@TestotterClause("ID")` on the method, `@TestotterSpec("path")` on the enclosing top-level class.
- `@TestotterExempt(reason)` on class or method; empty reason → guardrail/lint error `TOL020`.
- Nested classes: id uses `Outer$Inner#method`.

Details (T3.3):
- `discoverTests` returns `TestDiscovery(tests, problems)` (§23.10): the managed source roots first, then the hand-written ones; within a root, files sorted by relative path (`/`), methods in source order with nested classes where they are declared. A missing root has no tests; non-`.java` files are ignored.
- Annotations match by simple name, so `@Test` and `@org.junit.jupiter.api.Test` are the same. `range` covers the method from its first annotation to its closing brace.
- Attribute values are read only from string literals. `@TestotterSpec` and `@TestotterClause` identify the test, so a non-literal value or an invalid clause ID fails with `TOE-302` (with file and line).
- `@TestotterExempt` applies to the method, else the nearest enclosing class that has it. A blank or non-literal `reason` is still exempt (`exemptReason` = the text read, possibly empty) and adds a `TOL020` problem at the annotation.
- `@TestotterPending`: a blank or non-literal `ticket` keeps the marker and adds a `TOL020` problem; an `until` that is not a valid `YYYY-MM-DD` date adds a `TOL020` problem and leaves `pending` empty.
- An unreadable root or file, or an unparseable file, fails with `TOE-302`.

### 9.3 Java adapter: `testHash` and `fixtureHash`
`testHash` (per clause method):
1. Clone the method's AST node.
2. Remove all comments (including Javadoc) and the `@DisplayName` annotation.
3. Print with `DefaultPrettyPrinter` (fixed config: 4 spaces, no comments).
4. Prepend the class-level imports actually used by the method (sorted), so an import change that alters semantics is detected.
5. SHA-256.

`fixtureHash` (per managed test class) covers everything in the class that can change a test's behaviour but is not a clause method:
1. Clone the top-level class, including nested classes.
2. Remove every method annotated `@TestotterClause` (each has its own `testHash`), all comments and all `@DisplayName` annotations.
3. What remains is hashed: class annotations (`@TestotterSpec`, `@ExtendWith`, …), fields, initializers, constructors, lifecycle methods (`@BeforeEach`, `@AfterAll`, …), helper methods and nested types.
4. Print as above, prepend all imports (sorted), SHA-256.

Formatting-only edits change neither hash; any token change does. A hand edit to shared fixture code fails every clause of that class (§12.2), because it can change all of them.

Details (T3.4):
- `testHash` finds the method in `test.file()` by its name and the start line of `test.range()`; if the file changed since discovery and the method is no longer there, it fails with `TOE-302`.
- "Imports used by the method": an import is used if its last name segment is an identifier anywhere in the method (types, calls, annotations, names); wildcard imports always count. Each import is printed as `import [static ]a.b.C;` and the sorted lines are prepended.
- `fixtureHash` covers every top-level type of the file (the package line is not part of it), with `@DisplayName` removed at any depth.
- Both hashes are `sha256:` over the UTF-8 text printed with `\n` line breaks.

### 9.4 Java adapter: subject model (D9)
- Resolve the subject FQCN in main sources (JavaParser + `JavaParserTypeSolver` over main sources and `JarTypeSolver` over the compile classpath).
- Emit canonical text: package, type declaration line, public/protected constructors, methods, and fields with their annotations and Javadoc; **method bodies replaced by `;`**.
- Front matter `contextBodies: true` (`Spec.contextBodies`, §5.2) switches to full source; provenance records it.

Details (T3.1):
- Lookup: the subject FQCN maps to a file in a main source root; nested types use `.` (`com.acme.Outer.Inner` is looked up in `com/acme/Outer.java`, then `com/acme/Outer/Inner.java`). Only the main sources are searched, because the canonical text needs the source.
- Canonical text: `package`, the imports as written, then the type: Javadoc (re-indented, other comments dropped), annotations and declaration line, then its API members in source order, separated by blank lines: public and protected members (every non-private member of interfaces and annotation types), fields with initializers, methods and constructors with the body replaced by `;`, enum constants without class bodies, nested API types recursively. Private and package-private members and initializer blocks are omitted. Printed with JavaParser (4 spaces, `\n` line breaks, comments off), so reformatting, comments and bodies do not change it; signatures, annotations, Javadoc text, constant values and imports do.
- `contextBodies: true`: the full source file with `\n` line breaks.
- `subjectHash` = `sha256(canonicalText)`. Integration subjects (T3.4): the canonical text of the `@TestotterDriver` type named by `driver`, then a blank line and the canonical text of each `@TestotterProbe` type in `probes` order, all from the support index (§10.2), then a blank line and the full source of each `@TestotterFixtures` type in `fixtures` order (T10.2): its whole file with `\n` line breaks, because the values matter. Changing a fixture value therefore makes the clauses of every spec that names it `INPUTS_CHANGED`; a fixtures class that no spec names is in no input. A missing `driver`, or an unknown driver, probe or fixtures name, fails with `TOE-301` (hint: lint TOL006); like an unknown unit subject, it stops `verify`, `lock` and `coverage` for the whole project. `contextBodies` has no effect on integration specs (lint TOL014): drivers and probes are always signatures only, because their bodies hold environment details (endpoints, credentials) (T10.1).
- Errors: no `subject`, or the subject is not in the main sources → `TOE-301` (lint TOL005 reports it first); unreadable or unparseable source → `TOE-302`.
- `symbols(layout).classExists(fqcn)`: the type is in the main sources, or `a/b/Outer$Inner.class` exists in a class-path directory or JAR. `driverExists`/`probeExists`/`fixturesExists` are true if a support type carries `@TestotterDriver(name)` / `@TestotterProbe(name)` / `@TestotterFixtures(name)` (§10.2).
- `types` of `SubjectModel` and `SupportIndex` (§23.10, T10.2): each canonical text (each entry of an integration subject or of the index, a fixtures class's full source) is parsed and its references are resolved as G010 resolves a generated file (§10.4): type names, annotation names and type-qualified names, from the file's imports, its package and its on-demand imports, keeping every candidate of an ambiguous simple name. Names in the JDK and the test libraries of G010 and the types the text declares are left out. Imports alone do not count, so a type that only a method body uses (and the canonical text omits) is not listed. The canonical text prints constructors without a body (`public RefundPolicy(int windowDays);`, and `public Refund;` for the compact constructor of a record), which Java does not allow, so they get an empty body before parsing (T10.5, T10.9). The text is read line by line in linear time, without a regular expression, as the canonical text prints each constructor on one line. Without that, a subject or support class with a public constructor listed no types. `RefundDriver` with `public ApiResponse<Refund> create(…)`, `import com.acme.api.ApiResponse` and package `com.acme.support` lists `com.acme.api.ApiResponse` and `com.acme.support.Refund`.

### 9.5 Java adapter: compile and run (used only by `testotter-generate`)
- Compile: `javax.tools.JavaCompiler` in-process, sources = generated files + support sources, classpath = `testotterTestCompileClasspath`; diagnostics mapped to `CompileResult(errors: [file, line, message])`.
- Run: JUnit Platform `LauncherFactory` with a `URLClassLoader` over compiled output + `testotterTestRuntimeClasspath`; select by `MethodSelector`; collect results with a `TestExecutionListener` (status, duration, failure message, stack trace truncated to 40 lines).
- Integration-level clauses are compiled but **not run** during generation unless `testotter.generate.runIntegration = true` (environment is the developer's responsibility, D8).

Details (T9.5):
- **Class paths.** `compile` uses `ProjectLayout.compileClasspath` and `run` uses `ProjectLayout.testRuntimeClasspath`. For generation they are `testotterTestCompileClasspath` and `testotterTestRuntimeClasspath` for unit specs and `testotterIntegrationTestCompileClasspath` and `testotterIntegrationTestRuntimeClasspath` for integration specs (`ProjectLayout.forLevel`, §9.1, T10.5), which the front ends fill (T9.8, T9.9); deterministic operations pass the main compile class path and no runtime class path. Classes go to `ProjectLayout.outputDir()` (default `build/testotter/generate/classes`), which `compile` deletes and creates empty first, and which `run` puts in front of the runtime class path. A directory that cannot be cleaned or created fails with `TOE-922`.
- **Compile.** The system compiler of the running JDK (`ToolProvider.getSystemJavaCompiler()`; none, on a JRE, is `TOE-920`). Generated files are compiled from their `source` in memory and are not written; every `.java` file of the support roots (a missing root is skipped; files sorted by path) is compiled with them. Options: `-encoding UTF-8 -proc:none -g -implicit:none -Xlint:none`, no `--release`, because the same JVM runs the classes. Only `ERROR` diagnostics become `CompileError`s: `file` is the `GeneratedFile.path` as given or the support file, `projectDir` for a diagnostic without source; `line` is 0 without position; the message is `getMessage(Locale.ROOT)` with `\n` line breaks. Errors are sorted by file (with `/`), then line. The file manager is closed after the call.
- **Run class loader.** A `URLClassLoader` over `outputDir` + the runtime class path, parent = the platform class loader, so no Testotter, Gradle or CLI class is visible to the tests. The launcher, the engines and the tests all come from this loader, so the launcher always matches the user's JUnit release (5.10+ or 6.x, O3; the plugin adds `junit-platform-launcher` to that class path, §16.2). The adapter compiles its `LauncherBridge` against the oldest launcher API (`junit-platform-launcher` 1.10, `compileOnly`, §3.1) and defines it, with its nested classes, inside the run loader from its own class files; the bridge exchanges only JDK types (`List<String>` in, `List<Map<String,String>>` out). The run loader is the thread context class loader during the run and is closed afterwards (try-with-resources), as is the `LauncherSession`, so no JAR or class file stays open (Windows file locks). A runtime class path on which `LauncherFactory` cannot be loaded, or on which the JUnit Platform fails (e.g. no engine), is `TOE-921`.
- **Selection.** A test ID `a.b.C#m` (nested: `a.b.Outer$Inner#m`) is resolved to the class and its declared method named `m` (one per clause, G007) and selected with `selectMethod(Class, Method)`, so parameterized, repeated and factory methods are found without parameter types. IDs that are not found are not selected; if none is found, no engine runs.
- **Configuration.** Every run sets `junit.jupiter.execution.timeout.default` to the `timeout` argument in milliseconds (the orchestrator passes `generate.maxTimeoutSeconds`, default 30 s, the bound of G005) and `junit.jupiter.execution.timeout.thread.mode.default = SEPARATE_THREAD`, so a hanging generated test fails instead of blocking generation; an explicit `@Timeout` (bounded by G005) wins. The user's `junit-platform.properties` on the runtime class path applies otherwise.
- **Outcomes.** One `TestOutcome` per requested ID, in request order (duplicates repeated). The method's node and every node below it (invocations, dynamic tests) count: `FAILED` if any failed, else `SKIPPED` if any was skipped or aborted (assumption), else `PASSED`; a failing container above it (e.g. `@BeforeAll`) fails it, a skipped one skips it. `duration` is the method node's run time. `failureMessage` is the first failure's `toString()` (the abort's for `SKIPPED`); `stackTrace` is its `printStackTrace` with `\n` line breaks, the first 40 lines. An ID whose class or method does not exist is `FAILED` with `test not found: <id>`; a method that the engine does not run (not a test) is `FAILED` with `test did not run: <id>`, so the validation loop (§10.5) can feed both back to the agent.
- **Scope.** `run` does not know clause levels: the orchestrator (T9.6) leaves integration-level tests out unless `runIntegration` is set. Standard output of the tests is not captured, and `System.exit` is not intercepted.

---

## 10. Generation (`testotter-generate`)

### 10.1 Planner
Input: specs, lock, discovered tests, `--clause`/`--spec` filters, `--force`.
1. Run the verifier (§12) in-memory.
2. Select clauses in states `MISSING_TEST`, `SPEC_CHANGED`, `INPUTS_CHANGED`, `TEST_EDITED` (only with `--force`, otherwise reported and skipped), `CLAUSE_REMOVED` (deletion only, no agent call).
3. Group by spec file → one `GenerationUnit` per spec (one test class per spec).
4. Order deterministically by spec path, then clause ID.

Details (T9.1, `io.github.testotter.generate.plan`):

```java
public final class Planner { public static Plan plan(PlanInput input); }
public record PlanInput(VerifyInput verify, List<String> specs, List<ClauseId> clauses,
                        boolean force, boolean tdd) {}       // --spec, --clause, --force, --tdd
public record Plan(List<GenerationUnit> units, List<ClauseResult> skipped) {}   // skipped: SKIPPED + reason
public record GenerationUnit(String specPath, Spec spec, List<PlannedClause> targets,
                             List<PlannedRemoval> removals, List<PlannedRename> renames,
                             Optional<Path> existingClass) { boolean needsAgent(); }   // targets not empty
public record PlannedClause(Clause clause, VerifyState state, Optional<DiscoveredTest> test,
                            Optional<Pending> pending) {}
public record PlannedRemoval(ClauseId clause, DiscoveredTest test) {}
public record PlannedRename(ClauseId from, ClauseId to) {}
```

- **Verifier.** `plan` runs `Verifier.verify(input.verify())`; the caller builds the `VerifyInput` as the engine does for `verify` (§25.2).
- **Selection** per clause verdict: `MISSING_TEST`, `SPEC_CHANGED` and `INPUTS_CHANGED` are targets. `TEST_EDITED` is a target with `force`, else skipped (`the test was edited by hand; --force regenerates it`). `PENDING` without a test (pending enabled, §5.5) is a target with `tdd`, else skipped (`the clause is pending; --tdd generates a failing test for it`); `PENDING` with its `@TestotterPending` test needs no work. `DUPLICATE_TEST` is skipped (`several managed tests claim the clause: <ids>`). `RENAME_PENDING` is a rename (`renamedFrom` → clause ID), migrated without an agent call (§12.5). `CLAUSE_REMOVED` test verdicts are removals of their spec. `IN_SYNC` needs no work. A clause whose pending marker was removed arrives as `INPUTS_CHANGED` with its test; the orchestrator removes the annotation first (§5.5, T9.6).
- **Filters.** `specs` are exact spec paths with `/`; empty means all. `clauses` limit targets, skipped clauses, removals (by removed clause ID) and renames (by old or new ID); empty means all. Both filters together select the clauses of the named specs that are listed. A spec path that is not a parsed spec, or a clause ID that is no clause, old ID or removed clause of the selected specs, is `TOE-901`.
- **Units.** One per spec with at least one target, removal or rename. `existingClass` is the file of the spec's managed test class, chosen as the verifier chooses K (§12.2): the lock's `testClass`, else the first class in discovery order.
- **Order.** Units by spec path; targets by clause ID; removals by clause ID, then test ID; renames by new clause ID; skipped clauses by spec path, then clause ID. IDs compare as strings.

### 10.2 Context Builder
`GenerationContext(Spec spec, List<Clause> targets, EffectiveSteering steering, SubjectModel subject, SupportIndex support, Optional<String> existingClassSource, Budget budget)`

Support index (Java): all classes in `src/testotterSupport/java` annotated `@TestotterSupport`, `@TestotterDriver`, `@TestotterProbe`, plus public static methods of classes in packages ending `.support`. Canonical form = same signature-only text as §9.4. Classes annotated `@TestotterFixtures` are not in the index (T10.2).

Details (T3.4): the support source roots of the layout are scanned in order, files by relative path (`/`), top-level types in source order. An annotated type is printed like a subject (§9.4). Any other top-level type in a package `support` or `*.support` contributes only its methods declared `public static`; a type without any is left out. Entries are joined with a blank line; `supportHash` = `sha256(canonicalText)`, so an empty index hashes the empty string. Driver, probe and fixtures names are the string-literal `value` of the annotation (otherwise `TOE-302`); if two types share a name, the first one wins.

Details (T10.1), integration specs: the context's `subject` is the integration subject of §9.4 (the driver, then each probe in `probes` order, signatures and Javadoc only), and its files are admitted as `SUBJECT`, before the support files. The support index is the same for both levels, so the driver and probe entries appear in it again; `supportHash` covers the whole index. The main sources are not part of an integration spec's inputs: a change there changes neither `subjectHash` nor `supportHash` of the spec.

Details (T10.2), fixtures: known-good test data that works against the real services (IDs, addresses, accounts) lives in engineer-owned classes of the support sources annotated `@TestotterFixtures("<name>")` (§15), next to drivers and probes. An integration spec names the ones it uses in `fixtures` (§5.2; lint TOL006 reports unknown and repeated names, TOL014 the key on a unit spec).
- The full source of each named class follows the driver and probes in the context's `subject` (§9.4), so its files are admitted as `SUBJECT` and its text passes the `SOURCE_FILE` transform: redaction applies to fixtures. Values may depend on the environment (system properties, environment variables); secrets stay in credential providers (§23.7).
- Fixtures classes are not in the support index, so a fixtures class enters the inputs only of the specs that name it: changing a value makes their clauses `INPUTS_CHANGED`, and a fixtures class that no spec names changes nothing.
- Generated tests reference the fixture constants and never copy their values; G010 allows the fixtures types (they are subject files, §10.5), and the integration template tells the agent to use only the listed fixtures (§10.3). Data that belongs to a single scenario stays in the clause (Given/When/Then tables).

Redaction and context control (R20) run as a chain of `ContextPolicy` extensions (§23.3) over every file read and every string leaving the process. The built-in `default` policy is always first:
- regexes for AWS keys (`AKIA[0-9A-Z]{16}`), generic secrets (`(?i)(secret|password|token)\s*[:=]\s*\S+`), private key blocks;
- `generate.redact` (config) adds user patterns;
- `generate.contextAllowlist` (globs) limits which source files may be read at all. Default: the main and support sources, `[src/main/java/**, src/testotterSupport/java/**]` (§26.1).

Organization policies are appended in the order of `extensions.enabled`. A policy may also **reject** a file or the whole context (e.g. data classification); rejection stops the unit with status `blocked_by_policy`.

Details (T9.2, `io.github.testotter.generate.context`):

```java
public final class DefaultContextPolicy implements ContextPolicy {   // ID "default"
    public DefaultContextPolicy(List<String> redact, List<String> allowlist);
    public static DefaultContextPolicy of(EffectiveConfigView config); }   // generate.redact, generate.contextAllowlist
public final class ContextPolicyChain {
    public ContextPolicyChain(DefaultContextPolicy builtIn, List<ContextPolicy> extensions);
    FileDecision admit(Path file, ContextPurpose purpose); Redacted transform(String content, ContentOrigin origin);
    ContextDecision review(GenerationContextView context); }
public record Redacted(String text, int redactions) {}
public final class ContextBuilder {
    public ContextBuilder(LanguageAdapter adapter, ProjectLayout layout, ContextPolicyChain chain);
    public ContextResult build(GenerationUnit unit, EffectiveSteering steering, Budget budget); }
public sealed interface ContextResult { record Built(GenerationContext context); record Blocked(String reason) {
    List<ClauseResult> results(GenerationUnit unit); } }   // every target BLOCKED_BY_POLICY with the reason
public record GenerationContext(Spec spec, List<Clause> targets, EffectiveSteering steering, SubjectModel subject,
        SupportIndex support, Optional<String> existingClassSource, Budget budget,
        List<Path> files, int redactions) { long contentChars(); }
public record Budget(BigDecimal maxCostUsd, long maxTokens, int maxClauses) {}   // io.github.testotter.generate, §10.8
```

- **`default` policy.** Constructed by `testotter-generate` from the effective configuration (`EffectiveConfigView.list`, §26.3), not discovered; it is always first in the chain. `transform` replaces, in this order, private key blocks (`-----BEGIN [A-Z0-9 ]*PRIVATE KEY-----` to the matching `END` line), AWS access keys and the values of generic secrets with `[REDACTED]`; a generic secret keeps its key and separator (`password: [REDACTED]`), so a second pass changes nothing. Each `generate.redact` entry is a Java regular expression whose whole match becomes `[REDACTED]`; it should not match inside `[REDACTED]`. `admitFile` allows a file whose project-relative path (with `/`) matches an allowlist glob (the `Glob` syntax of §5.1) and denies any other with `<path> is not in generate.contextAllowlist`; the managed test class (`MANAGED_TEST`) is always allowed. `review` always allows. An invalid pattern or glob is `TOE-901`.
- **Chain.** `admit` asks every policy in order; the first denial wins. `transform` runs every policy in order; `redactions` counts the policy transforms that changed the text, summed over the context (it goes to `AuditRecord.redactions`, §28.2). `review` returns the first block. Denial and block reasons are prefixed `context policy <id>: `.
- **Builder.** `describeSubject` and `indexSupport` of the language adapter, then every file of `SubjectModel.files` (`SUBJECT`), `SupportIndex.files` (`SUPPORT`) and the unit's existing managed class (`MANAGED_TEST`) is admitted, in that order; any denial stops the unit (`Blocked` with the reason), so a file outside the allowlist never reaches the agent. The managed class is read as UTF-8 with `\n` line breaks; an unreadable file is `TOE-902`. The steering text (`STEERING`), the subject and support text and the managed class (`SOURCE_FILE`) are transformed; clause text and the final prompt are transformed by the prompt renderer (§10.3). The context keeps the original hashes. `review` then sees `GenerationContextView(specPath, target IDs, files, contentChars)`, where `contentChars` is the length of the steering, subject, support and managed class texts; a block stops the unit. `files` lists the admitted files, project-relative, in reading order without duplicates.

### 10.3 Prompt and response contract
Templates are plain text resources of the language adapter, not of `testotter-generate`: the Java adapter ships `prompts/junit-unit@1.md` and `prompts/junit-integration@1.md` (package-relative, `io/github/testotter/lang/java/prompts/`, so adapters on one class path cannot collide) and returns them from `promptTemplate(level)` (§9.1). This keeps the current template ID visible to the deterministic path (verify computes `inputsHash`, §8) without loading generation code. Once released, the text of an ID is immutable; any change ships as `<name>@<n+1>` (enforced by a checksum manifest test in the adapter). Each template has the sections: role, rules (non-negotiable guardrails), steering (rendered), subject or driver/probe API (with the fixtures), support index, existing class (if any), clauses to implement, output contract.

Required agent output: a single JSON object (model adapters) or a file written to a given path (CLI agents), validated against this schema:

```json
{
  "status": "ok | ambiguous | cannot_implement",
  "testClass": "com.acme.payment.RefundServiceSpecTest",
  "source": "<complete Java source of the test class>",
  "clauses": [
    { "id": "REFUND-003", "method": "refundRejectedAfter30Days", "assertedThenSteps": [2, 3] }
  ],
  "questions": [ { "clause": "REFUND-004", "question": "Which error code applies when ...?" } ],
  "notes": "optional free text"
}
```

- The agent always returns the **whole class**; Testotter merges at method level (§10.6).
- `assertedThenSteps` lists the 0-based indexes (§4) of the clause's `Then`/`And-after-Then` steps that the test asserts; used by guardrail G009 and coverage conditions. Indexes are relative to the clause, so edits elsewhere in the spec do not invalidate them. The prompt shows each step with its index.

Details (T9.3):

- **Template format.** Markdown with `{{name}}` placeholders. A first line that is an HTML comment (`<!-- … -->`) is the template's header and is not sent. The line `<!-- testotter:user -->` separates the system prompt (above: role, rules, output contract) from the user prompt (below: steering, subject, support, existing class, clauses). Placeholders: `testClass`, `specPath` (with `/`), `maxTimeoutSeconds` (`generate.maxTimeoutSeconds`), `output`, `steering` (rendered, or `None.`), `subject` (a `java` code block), `support` (a `java` code block, or `None.`), `existingClass` (a `java` code block, or `None: create the class.`), `clauses`. They are replaced in one pass, so project text is never scanned for placeholders. A template without the marker or with another placeholder is `TOE-903`. CR and CRLF line breaks are read as `\n`.
- **Output instruction.** `{{output}}` is `Reply with only the JSON object: no Markdown fence, no text before or after it.` for a `MODEL` agent, and ``Write the JSON object, and nothing else, to the file `<file>`. Do not print it, and change no other file.`` for a `CLI_AGENT`, with `<file>` = `AgentRequest.expectedOutputFile` as the agent sees it. The template renders this instruction; the CLI adapter adds none (T10.3). The orchestrator (T9.6) gives the CLI agent an empty work directory and reads the answer from `expectedOutputFile` with the same parser (§10.5).
- **Clauses.** Each target clause: `## <ID> <title>`, a blank line, one `- [<index>] <Keyword> <text>` line per step (prose steps without a keyword), the example table as a GFM table after `Examples:`, implementation notes as a list after `Implementation notes:`, and `` Steps to assert (`assertedThenSteps`): <indexes> `` (the `Then` steps by effective kind, or `none`), then `` Test method: `<name>` `` when the language adapter names the clause's method (§9.1, T10.10; the templates are unchanged, so the template IDs stay). Clauses are separated by a blank line, in target order.
- **Feedback.** On a retry, the problems of the previous attempt (parser problems, guardrail violations, compile errors, test failures) are appended to the user prompt under `# Feedback on your previous answer` as a numbered list, outside the template, so the template ID does not change between attempts.
- **Redaction.** The clause text passes the `SPEC` transform, then the system and the user prompt each pass the `PROMPT` transform of the context policy chain (§10.2); their redaction counts add to the context's.
- **API** (`io.github.testotter.generate.prompt`): `PromptRenderer(ContextPolicyChain).render(PromptTemplate, GenerationContext, PromptOptions) → RenderedPrompt(templateId, systemPrompt, userPrompt, redactions)`; `PromptOptions(testClass, AgentKind agentKind, Optional<String> outputFile, int maxTimeoutSeconds, List<String> feedback)` (a CLI agent needs `outputFile`); `ResponseParser.parse(String text, ResponseExpectation(testClass, targets)) → ParsedResponse` = `Valid(AgentAnswer)` or `Invalid(List<String> problems)`; `AgentAnswer(AnswerStatus status, Optional<String> testClass, Optional<String> source, List<ClauseAnswer> clauses, List<Question> questions, Optional<String> notes)`, `ClauseAnswer(ClauseId id, String method, List<Integer> assertedThenSteps)`, `Question(ClauseId clause, String question)`, `AnswerStatus { OK, AMBIGUOUS, CANNOT_IMPLEMENT }`.
- **Method names** (T10.10). `PromptOptions.methodNames` and `ResponseExpectation.methodNames` hold the names of the targets (`UnitFrame.methodNames`, from `testMethodNames`); both records keep a constructor without them. A `clauses[i].method` other than the clause's name is the problem `clauses[i].method: must be <name>, not <method>`.
- **Parsing.** The trimmed text must be exactly one JSON object, optionally inside one Markdown code fence; anything else, trailing content and duplicate keys are a single problem `answer: not a single JSON object…`. The keys are those of the schema above; any other key is a problem, at the top level and inside `clauses` and `questions` entries. `status` is required. `ok` requires `testClass` (equal to the planned class), a non-blank `source` and `clauses`: one entry per target clause (missing, unknown, invalid and repeated IDs are problems), a non-blank `method`, and `assertedThenSteps` with only `Then` step indexes of that clause (whether every one is listed is G009's check, §10.4). `ambiguous` requires at least one valid question naming a target clause. `cannot_implement` requires `notes`. Strings must not be blank. Every problem is one line `<JSON path>: <message>` (e.g. `clauses[0].assertedThenSteps[1]: must be a step index`), in the order found; the orchestrator sends the list back as `PromptOptions.feedback`.
- **Manifest.** `testotter-lang-java/src/test/resources/prompt-templates.sha256` lists every released template as `<id> sha256:<hex>` of its UTF-8 text. A test fails if a listed text changes, or if a template resource is neither listed nor in the test's not-released-yet set (empty since T10.2, which released `junit-integration@1`).
- **`junit-integration@1`** (T10.2) has the placeholders and sections of `junit-unit@1`; its subject section is headed `Driver, probes and fixtures`. Its rules add to the unit rules: act only through the driver and observe only through the probes; take environment data only from the listed fixtures, reference their constants by name and never copy their values, use no other fixtures, keep scenario data in the test; assert later outcomes with Awaitility `await().atMost(…).untilAsserted(…)` with literal bounds of at most `{{maxTimeoutSeconds}}` seconds (G005); keep tests independent. Integration tests are compiled but not run during generation unless `generate.runIntegration` (§9.5, §10.5).

### 10.4 Guardrails (deterministic, `GuardrailRule` SPI)

G001–G012 are built-in `GuardrailRule` implementations shipped by the language adapter (`testotter-lang-java`). Extensions add further rules through the same SPI (§23.4); all rules run on every generated file and their violations are merged into one feedback list.

| Rule | Check |
|------|-------|
| G001 | Output only touches the planned file under managed sources |
| G002 | No `@Disabled`, `@Ignore`, `assumeTrue/assumeFalse` |
| G003 | No empty `catch` blocks; no `catch (Throwable|Exception)` without rethrow or assertion |
| G004 | No `Thread.sleep` |
| G005 | Awaitility / `@Timeout` bounds ≤ `generate.maxTimeoutSeconds` (default 30) |
| G006 | Every test method has ≥ 1 assertion call (AssertJ, JUnit `Assertions`, Awaitility `untilAsserted`, Mockito `verify`) |
| G007 | Each target clause has exactly one method with `@TestotterClause(id)`, named after the clause (§9.1); class has `@TestotterSpec(path)` |
| G008 | No reflection on production classes (`setAccessible`, `getDeclaredField`) |
| G009 | Every `Then`/`And-after-Then` step index is listed in `assertedThenSteps` |
| G010 | No new production-code references beyond the subject/driver/probe/support API (unknown symbol → violation) |
| G011 | Header comment present: `// Generated by Testotter … DO NOT EDIT.` |
| G012 | Steering lint rules (`forbidImport`, `forbidCall`, `forbidAnnotation`, `requireImport`, `maxTimeoutSeconds`) |

Violations are fed back to the agent on retry as a numbered list.

Details (T9.4):
- **Rules.** `JavaGuardrails.rules()` (package `io.github.testotter.lang.java.guardrail`) creates G001–G012; `guardrailRules()` returns them. Extension IDs are `java-g001` … `java-g012`, `spiRange` `[0.1,1.0)`, and every rule applies to both levels. They are not registered with `ServiceLoader`, so they never pass through the extension registry and cannot be disabled (§24).
- **Name resolution.** The rules parse the source with JavaParser (level 21) and resolve names from the file alone, without a class path, so a result depends only on the source text. A simple type name is the type of a single-type import, a type or type parameter declared in the file, a public `java.lang` type of Java 21 (a fixed list), or else in the file's package or a package imported on demand: every candidate is kept, and a check that finds any matching candidate counts it. A dotted name that starts with an upper-case name is a type, resolved as above; one that starts with a lower-case name that is not a variable, field or parameter of the file is a qualified name up to its first upper-case name. The owner of an unqualified call is the type it is statically imported from (a single static import wins over on-demand ones), and none if the file declares a method of that name. A call on a variable or expression has no owner. Annotations match by simple name (§9.2) unless said otherwise.
- **Unparseable source.** G001 reports `the source does not parse: <problem>` at the problem's line; the other rules report nothing for that file.
- **G001.** `path` must be relative, below `managedRoot` (after normalising `.` and `..`), end in `.java` and equal `plannedPath`; the package must match the directories below `managedRoot` (none: the default package) and a top-level type must have the file's name.
- **G002.** Annotations `@Ignore`, `@Disabled*` and `@Enabled*` (the JUnit conditions); calls named `assume*` or `assuming*` whose owner is in `org.junit.` or `org.assertj.`.
- **G003.** An empty `catch` block (comments do not count); a `catch` of `Throwable`, `Exception` or `RuntimeException` (also in a multi-catch) whose block has no `throw` and no assertion call (G006).
- **G004.** `sleep` calls owned by `java.lang.Thread` or by a `java.util.concurrent.TimeUnit` constant.
- **G005.** Bounds: `@Timeout(n)` or `@Timeout(value = n, unit = …)` (default seconds); `assertTimeout` and `assertTimeoutPreemptively` of `org.junit.jupiter.api.Assertions`; `atMost`, `timeout`, `waitAtMost` and `setDefaultTimeout` with arguments, owned by `org.awaitility.` or `org.mockito.` or called on a chain that starts with such a call (`await().atMost(…)`). A bound is `(n, TimeUnit.X)`, a `Duration.ofNanos/ofMillis/ofSeconds/ofMinutes/ofHours/ofDays(n)` or `Duration.of(n, ChronoUnit.X)`, or for `timeout(n)` milliseconds (Mockito); `n` is an `int` or `long` literal. Any other bound cannot be verified and is a violation. The limit is the setting `maxTimeoutSeconds` (default 30), which the rule runner passes (§23.4). With a steering `maxTimeoutSeconds` lint (G012), the smaller limit applies in effect.
- **G006.** In the test methods (§9.2) of the file, at least one call in the method's own body (lambdas included, helper methods not) whose name starts with `assert` or is `fail`, `verify`, `verifyNoInteractions`, `verifyNoMoreInteractions`, `then`, `until` or `untilAsserted`. A test method without a body fails.
- **G007.** Exactly one method carries `@TestotterClause` with the target clause's ID as a string literal, it is a test method, and its name is `MethodNames.name(id, title)` (`the test method of <ID> must be named <name>, not <method>`, T10.10); a top-level type carries `@TestotterSpec` with the clause's `specPath` as a string literal.
- **G008.** Calls named `setAccessible`, `trySetAccessible`, `getDeclaredField(s)`, `getDeclaredMethod(s)` or `getDeclaredConstructor(s)` on any receiver, and imports from `java.lang.reflect` or `java.lang.invoke`.
- **G009.** `assertedThenSteps` lists every step whose effective kind is `THEN` (`Then`, and `And`/`But` whose nearest preceding `Given`/`When`/`Then` is a `Then`; prose steps do not count) exactly once, and nothing else. These violations have no line.
- **G010.** Imports (the type of a static import), type names, annotation names and type-qualified names (call scopes and field accesses) must resolve to an allowed name: one in `java.`, `javax.`, `org.junit.`, `org.opentest4j.`, `org.assertj.`, `org.mockito.`, `org.awaitility.`, `org.hamcrest.` or `io.github.testotter.junit.`, a type declared in the file, or an entry of `ClauseView.allowedTypes` or a member or nested type of one. An on-demand import of another package is a violation. Each unknown name is reported once, at its first use. `ClauseView.allowedTypes` includes the types the subject and support texts refer to (§10.5), resolved the same way (§9.4).
- **G011.** The first non-blank line, stripped, matches `^// Generated by Testotter( .*)? DO NOT EDIT\.$`; the prompt templates ask for `// Generated by Testotter from <spec path>. DO NOT EDIT.`
- **G012.** Each lint of the effective steering. A pattern matches a resolved fully qualified name; `*` matches any characters, dots included; every other character must match exactly. `forbidImport`: an import name (`a.b.C`, `a.b.C.member`, `a.b.*`) matches. `requireImport`: no import matches (violation without a line). `forbidAnnotation`: the annotation name matches. `forbidCall`: `<owner>.<method>` matches for an owner of the call. `maxTimeoutSeconds`: a literal bound (G005) exceeds the argument. Every violation has rule ID `G012`, and its message names the steering rule, such as `steering rule assertj.no-hamcrest forbids the import org.hamcrest.Matchers`.

### 10.5 Validation loop (per GenerationUnit)

```
attempt = 1
loop:
  resp = agent.generate(request)                  # budget checked before call
  if resp.status == ambiguous      → record questions; stop (no file written)
  if resp.status == cannot_implement → record notes; stop
  v = schema check + guardrails
  if v.nonEmpty → feedback = v; goto retry
  c = compile
  if c.errors   → feedback = c.errors; goto retry
  r = run (unit only; integration only if enabled)
  expected: PASS, or FAIL when mode == TDD and the clause is pending (§5.5)
  if mismatch  → feedback = r.failures; goto retry
  accept → merge, write file, update lock
retry:
  attempt++; if attempt > maxAttempts (default 3) → record failure; stop
```

PIT strength (R11) is Phase 2; the loop has a no-op `StrengthCheck` hook in Phase 1.

Details (T9.6, `io.github.testotter.generate.orchestrate`):

```java
public record GenerationSettings(List<String> specRoots, boolean pendingEnabled, Optional<String> adapter,
        Map<String, String> agentSettings, Budget budget, int maxAttempts, int maxTimeoutSeconds,
        boolean runIntegration, Optional<String> integrationPackage) {
    static GenerationSettings of(EffectiveConfigView config); FilePlanSettings filePlans(); }   // §9.1
public final class Orchestrator {
    public Orchestrator(GenerationEnvironment env);
    public ProjectSnapshot snapshot(GenerationSettings settings);                  // core.project, §25.2
    public Plan plan(GenerateRequest request, GenerationSettings settings, ProjectSnapshot snapshot);
    public OrchestrationResult run(GenerateRequest request, GenerationSettings settings,
                                   ProjectSnapshot snapshot, Plan plan,
                                   Consumer<UnitOutcome> done); }          // done: write the unit (§10.6)
public record OrchestrationResult(List<UnitOutcome> units, List<ClauseResult> skipped, Usage usage) {
    List<ClauseResult> clauses(); }                                               // by spec path, clause ID
public record UnitOutcome(GenerationUnit unit, List<ClauseResult> results, Optional<AcceptedUnit> accepted,
        List<Question> questions, List<String> feedback, int attempts, Usage usage, Timings timings,
        Optional<MergedFile> write, List<ClauseId> resolved) {}   // write: the class to write (§10.6)
public record AcceptedUnit(MergedFile file, AgentAnswer answer, String adapterId, String modelId,
        String templateId, List<TestOutcome> outcomes, boolean ran) {}
public record MergedFile(Path file, Optional<String> source,       // empty: delete the file
        boolean fixtureChanged, Map<ClauseId, String> tests) {}    // test ID per clause method
public record Timings(Duration context, Duration agent, Duration compile, Duration run) {}   // §19
```

- **Input.** The project is read as a `ProjectSnapshot` (§25.2) with `specs`, the environment's steering sources and `verify.pending.enabled`; the planner (§10.1) gets its verifier input without a baseline (orphans do not affect the plan). A key missing from the configuration view has its default (§26.1).
- **Units** run in plan order; each outcome goes to `done` before the next unit runs, which writes it (§10.6). A unit first gets its deterministic edits (§10.6) and needs no agent if no target is left. With `dryRun` every target is `SKIPPED` (`dry run`), no agent is created and nothing is edited; with `debugPrompts` as well, the first prompt of each unit is rendered for a `MODEL` agent and written (§10.7). A unit whose existing managed class (§10.1) has another name than `planFile(spec).className()` is `SKIPPED` (`the managed class <A> does not match the planned test class <B>; rename the class or change testClass in the spec`).
- **Agent.** The adapter of `agent.generate.adapter` is created from `agents` with `agent.generate.settings` on the first call and closed after the run; no adapter configured, or one that is not among `agents`, is `TOE-904`. Each request has `metadata` `clauseIds` and `attempt` (§14), `timeout` 10 minutes and `maxOutputTokens` 32 000, lowered to the tokens the budget has left. A `MODEL` agent gets the project directory as `workDir`; a `CLI_AGENT` gets `build/testotter/generate/work`, empty, and writes `answer.json` in it (`expectedOutputFile`; the prompt names `answer.json`). The prompt holds every admitted, redacted text, so no project file is copied (no method bodies, D9); the directory is emptied before and deleted after each call. The answer is the text of `AgentResponse.outputFile` if set, else `rawText`.
- **Policy and audit.** Before each call the gate checks `AgentCallView("generate", adapter, agent.generate.settings.model or "", agent.generate.settings, context files with /, prompt chars)` with the unit's clause IDs and the redactions of context and prompt; a denial stops the whole run with `TOE-401` (§28.1) and no call is made. After the call it records the outcome: `accepted`; `retry` when validation fails and another attempt follows; `ambiguous`; `failed` for the last failed attempt, `cannot_implement`, a rejected pending test, or an `AgentException` (with zero usage).
- **Prompt.** The steering section is the spec's steering without clause notes (`SteeringResolver.resolve(steering, spec)`); each clause's `> impl:` notes are shown with the clause (§10.3). Guardrails get each clause's own steering, notes included (§7.2), which is also the clause's `steeringHash`.
- **Validation** of an `ok` answer: guardrails (§10.4) on the agent's class at the planned path (`managedRoot(level)` resolved with `planFile(spec).path()`), with `ClauseView.allowedTypes` = the spec's `subject`, the type of every subject and support file (its path below a main or support root, without extension, `/` as `.`) and the `types` of the subject and of the support index (§9.4, T10.2), so types that the signatures expose from the main sources (`ApiResponse<Refund>`) are allowed; then the merge into the managed class (§10.6), whose problems are feedback; then compile the merged class at the managed file (the existing one, else the planned path); then run the target tests (the merged class's tests of the targets) with the timeout `generate.maxTimeoutSeconds`, or every clause test of the class when the agent changed fixture code, except the tests of pending clauses while pending is enabled. Integration clauses are compiled but not run unless `generate.runIntegration` (accepted with the detail `compiled, not run (generate.runIntegration is false)`). A target test must pass; in TDD mode a `PENDING` target must fail. Feedback entries: the parser's problems; `<rule> (line <n>): <message>` per violation; `compile error <file>:<line>: <message>`; `<test ID> <status>: <failure>` with the stack trace indented. A pending target whose test passes fails the unit at once, without retry: that clause `the pending clause already passes; remove its pending marker`, the others `not written: <ID> failed`.
- **Outcomes.** `ambiguous`: every target `AMBIGUOUS`, its detail the clause's questions or `the agent asked about other clauses of the unit`. `cannot_implement`: `FAILED`, `the agent cannot implement it: <notes>`. An `AgentException`: `FAILED`, `agent call failed: <message>`, no further attempt. Attempts exhausted: `FAILED`, `failed after <n> attempt(s): <first line of the first problem>`, and `UnitOutcome.feedback` keeps the last problems.
- **Budget** (§10.8): before each call the input tokens are estimated as ⌈(system + user prompt chars) / 3.5⌉. The run stops when the spent cost reaches `maxCostUsd` or the spent tokens plus the estimate exceed `maxTokens`: a unit stopped before its first call is `SKIPPED`, one stopped before a retry `FAILED` (`<reason>; <last problem>`), and every later unit `SKIPPED`. Reasons: `budget: agent.budget.maxCostUsd <n> reached`, `budget: agent.budget.maxTokens <n> would be exceeded`. `maxClauses` counts the targets given to units: a unit takes the targets that still fit, in clause order, and the others are `SKIPPED` (`budget: agent.budget.maxClauses <n> reached`).
- **Errors.** Errors of the language adapter (`TOE-920` to `TOE-922`) and of a required audit sink stop the run. A work directory that cannot be prepared is `TOE-908`.

TDD mode (`--tdd`): only pending clauses (§5.5) may be generated red; a non-pending clause must pass. The accepted method gets `@TestotterPending(ticket, until)` from the spec (`MergeRequest.pending`). A clause whose pending marker was removed is handled without an agent call first (§5.5, Resolution; §10.6).

### 10.6 Merge and write
- Rename migration (§12.5) runs first, without an agent call; then the project is read and planned again. A migrated clause that is not a target of the new plan is `ACCEPTED` (`renamed from <old ID>`).
- Parse the existing managed class and the generated class.
- For each target clause: replace (or add) the method carrying `@TestotterClause(id)`; methods of non-target clauses keep their AST, and therefore their `testHash`, unchanged.
- Non-clause members (fixture code) are taken from the generated class only if the agent changed them. Such a change updates `fixtureHash`, is listed in the report, and makes the validation loop run every clause of the class, not only the targets.
- Imports: union, sorted; unused imports removed.
- Format with `google-java-format` at the version pinned in the Testotter release (default style). Managed files are always written in that format, so untouched methods stay byte-identical. A formatter upgrade is announced in the release notes; it may reformat files but changes no hash (§9.3).
- `CLAUSE_REMOVED`: delete the method; delete the file if no methods remain.
- Write lock entries (§11.1) for every accepted clause with fresh `testHash`, the class `fixtureHash` and provenance.

Details (T9.7):

```java
// io.github.testotter.spi.lang
public record MergeRequest(Path file, Optional<String> existing, Optional<String> generated,
        List<ClauseId> targets, List<ClauseId> removals,
        Map<ClauseId, Pending> pending,        // targets that get @TestotterPending (TDD)
        List<ClauseId> resolved) {}            // clauses that lose @TestotterPending (§5.5)
public record MergeResult(Optional<String> source,  // formatted; empty: no clause method left
        boolean fixtureChanged, Map<ClauseId, String> tests, List<String> problems) {}

// io.github.testotter.generate
public final class Generator { public Generator(GenerationEnvironment env);
    public GenerateResult generate(GenerateRequest request); }   // renames, plan, units, writes, report
```

- **Java merge** (`JavaLanguageAdapter.merge`). The edits splice text, so every kept member keeps its text: the base is the existing class, or the generated class when the agent changed fixture code (compared as normalized syntax trees without clause methods, comments and `@DisplayName`, like `fixtureHash`). Target methods come from the generated class; non-target clause methods from the existing class (a non-target clause method only the agent wrote is dropped); methods of removed clauses are deleted; new methods are appended to the class. A `@TestotterPending(ticket = "…", until = "<date>")` is added before the method's annotations, or replaces the agent's; a resolved clause's is deleted. Then `Formatter.formatSourceAndFixImports` sorts the imports, removes unused ones and formats. Problems for the agent: the generated class does not parse; it has another name than the managed class; a target has no method with its `@TestotterClause`; two clause methods have the same name; the formatter rejects the merged class.
- **Formatter JVM flags.** google-java-format uses internal `jdk.compiler` packages, so every JVM that merges needs `--add-exports=jdk.compiler/com.sun.tools.javac.<package>=ALL-UNNAMED` for `api`, `code`, `file`, `parser`, `tree` and `util`. The `testotter` start scripts (Linux, macOS, Windows) set them (`applicationDefaultJvmArgs`), the `testotterGenerate` worker gets them through `processIsolation` (§16.5), and the build gives them to the test JVMs of the modules whose tests merge (`testotter.formatter-exports`). An application that embeds the engine and runs `generate` must start its JVM with them. Without them the merge fails with `TOE-907`, naming the flags that are missing.
- **Deterministic edits**, before the unit's agent call: the methods of the unit's removals are deleted, and a target whose pending marker was removed (`INPUTS_CHANGED`, its managed test still has `@TestotterPending`, the spec has no active marker, and its lock entry's `inputsHash` equals the current inputs with the pending flag set) loses its annotation; the merged class is compiled and those tests run (integration tests only with `generate.runIntegration`). A passing one is `ACCEPTED` (`pending marker removed; the test passes`, or `pending marker removed; compiled, not run (generate.runIntegration is false)`) and relocked: fresh `inputsHash` and `testHash`, provenance and `assertedThenSteps` kept, `review` dropped. A failing one stays a target and keeps its annotation until the agent's method replaces it. The agent's class is merged into the class after these edits; if the agent's class is not accepted, the edits alone are written.
- **Writing.** Right after each unit (not in a dry run), its `write` is written to the managed file, UTF-8 with `\n`, or the file is deleted; then the project is read again and the lock entries are updated: accepted clauses get `clauseHash`, `inputsHash` (current template), `test`, `testHash`, the answer's `assertedThenSteps`, the old entry's `previousIds` and `Provenance(adapter, modelId, templateId, steeringHash, subjectHash, supportHash, spec contextBodies, the clock's instant in whole seconds, testotterVersion)`; removed clauses lose their entry; `testClass` and `fixtureHash` are those of the written class. With no entry or no file left, the lock file is deleted (`LockStore.delete`). A file that cannot be written is `TOE-908`.

### 10.7 Outputs of `testotterGenerate`
- Changed files in the working tree (no git operations in Phase 1; CI-bot mode simply commits what the task produced).
- `build/testotter/generate/report.md` + `report.json`: per clause → accepted / ambiguous (with questions) / failed (with last feedback) / skipped; tokens and cost.
- Exit: success even when some clauses are ambiguous or failed; `--strict` makes them fail the task.

Details (T9.7, `io.github.testotter.generate.write`): `GenerateResult.report` is `report.json`, which the engine publishes as `GENERATE` (§23.6); generation writes `report.md` itself, also in a dry run. Rows are sorted by spec path, then clause ID.

```json
{
  "format" : 1,
  "dryRun" : false,
  "clauses" : [ { "spec" : "specs/refund.md", "clause" : "REFUND-001", "status" : "ACCEPTED", "detail" : null,
                  "attempts" : 1, "questions" : [ ], "feedback" : [ ], "fixtureChanged" : false } ],
  "usage" : { "inputTokens" : 100, "outputTokens" : 50, "costUsd" : "0.01" },
  "timingsMs" : { "context" : 3, "agent" : 1200, "compile" : 400, "run" : 300 }
}
```

`questions` holds the agent's questions about the clause, `feedback` the unit's last problems for a `FAILED` clause, `fixtureChanged` whether the agent changed the fixture code of an accepted clause's class. `report.md` starts with `# Testotter generate`, a dry-run note if any, the summary line `<a> accepted, <m> ambiguous, <f> failed, <s> skipped, <b> blocked; <tokens> tokens, $<cost>`, then a `Spec | Clause | Status | Detail` table (`|` escaped, line breaks as spaces) and a section per clause with questions, feedback or a fixture change; with no clause it says `Nothing to generate.`.

With `GenerateRequest.debugPrompts`, every attempt writes `build/testotter/generate/prompts/<spec path>/<attempt>.system.md`, `<attempt>.user.md` (as sent, after the context policies) and `<attempt>.response.txt` (the answer).

### 10.8 Budget (R19)
`Budget(maxCostUsd, maxTokens, maxClauses)`; adapters report `Usage(inputTokens, outputTokens, costUsd)` per call using a price table in `testotter-agent-*` resources (overridable). Before each call the orchestrator estimates `inputTokens ≈ chars/3.5`; if the estimate would exceed the remaining budget, it stops and reports.

---

## 11. Persistent Files

### 11.1 Lock file — `testotter/locks/<spec path>.lock.json`
One file per spec, keys sorted, 2-space indent, trailing newline.

```json
{
  "clauses": {
    "REFUND-003": {
      "assertedThenSteps": [2, 3],
      "clauseHash": "sha256:…",
      "inputsHash": "sha256:…",
      "previousIds": [],
      "provenance": {
        "agent": "anthropic",
        "contextBodies": false,
        "generatedAt": "2026-12-19T10:40:00Z",
        "model": "…",
        "steeringHash": "sha256:…",
        "subjectHash": "sha256:…",
        "supportHash": "sha256:…",
        "templateId": "junit-unit@1",
        "testotterVersion": "0.2.0"
      },
      "review": null,
      "test": "com.acme.payment.RefundServiceSpecTest#refundRejectedAfter30Days",
      "testHash": "sha256:…"
    }
  },
  "fixtureHash": "sha256:…",
  "spec": "specs/payment/refund.md",
  "testClass": "com.acme.payment.RefundServiceSpecTest",
  "testotterLock": 1
}
```

`fixtureHash` is per class (one managed class per spec, §10.1). Entries created by `lock` (`provenance.agent = "manual"`) have `templateId: ""`; verify then uses an empty template component in `inputsHash` (§8), so hand-written locked tests still react to steering, subject, support and pending changes but not to template upgrades. `previousIds` lists clause IDs this entry was migrated from (§12.5).

`review` (Phase 2): `{ "verdict": "consistent|inconsistent|unsure", "clauseHash": "…", "testHash": "…", "reason": "…" }` — valid only while both hashes match.

Store (`io.github.testotter.core.lock`):
- Records: `LockFile(spec, testClass, fixtureHash, SortedMap<ClauseId, LockEntry> clauses)` (sorted by ID; `LockFile.FORMAT = 1`); `LockEntry(clauseHash, inputsHash, test, testHash, List<Integer> assertedThenSteps, List<ClauseId> previousIds, Provenance provenance, Optional<Review> review)`; `Provenance(agent, model, templateId, steeringHash, subjectHash, supportHash, boolean contextBodies, Instant generatedAt, testotterVersion)`; `Review(Verdict verdict, clauseHash, testHash, reason)`.
- `LockStore(projectDir).read(specPath) → Optional<LockFile>` (empty when the file does not exist) and `write(LockFile)` (creates directories), `delete(specPath)` (if it exists; T9.7). `LockStore.lockPath("specs/a/b.md")` is `testotter/locks/specs/a/b.md.lock.json`.
- Format: all keys sorted alphabetically (so `testotterLock` comes last), `"key": value`, arrays on one line (`[2, 3]`, `[]`), `\n` line breaks on every OS, UTF-8, trailing newline. Equal lock files are written byte-identically.
- Errors: a missing or different `testotterLock` → `TOE-101` with the hint to run `testotterGenerate --relock` (Phase 2) or delete the lock file (§17); invalid JSON, missing fields, wrong types, invalid clause IDs, instants or verdicts → `TOE-102` naming the field path (e.g. `clauses.REFUND-003.provenance.generatedAt`); I/O errors → `TOE-103`.
- `LockFileLookup(LockStore)` is the lint `LockLookup` (TOL007, TOL012); it reads each lock file once.

### 11.2 Baseline — `testotter/baseline.json`

```json
{
  "createdAt": "2026-12-19T10:00:00Z",
  "testotterBaseline": 1,
  "tests": ["com.acme.LegacyTest#foo", "…"]
}
```

`Baseline(Instant createdAt, SortedSet<String> tests)` (sorted, without duplicates; `contains(testId)`); `BaselineStore(file, name).read() → Optional<Baseline>` (empty when the file does not exist) and `write(Baseline)`. The path is configurable (`orphans.baseline`, §16.3, §26.1; default `testotter/baseline.json`). Same JSON format and error codes as lock files (§11.1); a format mismatch hints to recreate the baseline with `testotterBaseline`.

Creation (T4.3): `new BaselineService(clock).create(discoveredTests)` returns a `Baseline` with every hand-written test that is not `@TestotterExempt` (managed tests are never in it) and `createdAt` = the clock's instant truncated to seconds. Verifying the same project right after reports no `ORPHAN_NEW`; a hand-written test added later is the only one. Entries whose test is gone are reported by the verifier (`VerifyResult.baselineCanShrink`, §12.4) and shrink on the next `testotterBaseline`.

### 11.3 Coverage JSON — `build/testotter/coverage/coverage.json`

```json
{
  "testotterCoverage": 1,
  "summary": { "clauses": 42, "L0": 2, "L1": 3, "L2": 30, "L3": 7, "strongRatio": 0.17, "passingRatio": 0.88 },
  "specs": [ {
    "path": "specs/payment/refund.md",
    "clauses": [ { "id": "REFUND-003", "level": "L2", "state": "IN_SYNC", "tests": [ { "test": "…", "file": "…" } ], "result": "PASSED", "assertedThenLines": [ 43 ],
                   "lines": { "40": "HEADING", "41": "GIVEN", "43": "THEN" } } ]
  } ]
}
```

- **Order and layout.** Written by `CoverageJson` (T5.2), pretty-printed with `\n` line breaks. Specs appear in the order of their first clause in `verify.json` (by path); clauses keep spec order.
- **Ratios.** `passingRatio = (L2 + L3) / clauses` and `strongRatio = L3 / clauses`, both `1.0` without clauses. The JSON rounds them half up to two decimals; thresholds compare the exact ratios.
- **Self-contained.** The document carries everything the built-in Cobertura and HTML sinks need besides the spec sources (§23.6). `CoverageJson.read(json)` reads it back into the same `CoverageReport`; the summary is derived again. A malformed document or another format is `TOE-503`.
- **`tests`.** The managed tests of the clause, in the order of `verify.json`. Each is `{ "test": id, "file": repo-relative path or null }`. There are several only for `DUPLICATE_TEST`.
- **`assertedThenLines`.** The current lines of the `Then` steps the test asserts, mapped from the lock's `assertedThenSteps` as described in §11.4, ascending.
- **`result`.** The worst result of those tests, in the order `PASSED` < `SKIPPED` < `NOT_RUN` (in no test report) < `FAILED`. It is `null` without a test.
- **`lines`.** The clause's line roles (§4) by line number in ascending order. Prose lines are omitted, as in §11.4.

### 11.4 Cobertura mapping (O6)
`build/testotter/coverage/cobertura.xml`, DTD `coverage-04`:
- `<sources><source>` = project directory.
- One `<package name="specs.payment">` per spec directory; one `<class name="refund" filename="specs/payment/refund.md">` per spec.
- `<line number="N" hits="H" branch="B">` for each clause line with role ≠ PROSE:
  - `hits` = 1 if the clause is L2 or L3, else 0.
  - `Then` lines: `branch="true"` and `condition-coverage="100% (1/1)"` if the step's index is in `assertedThenSteps` (mapped to the current source line by the parser) and the clause passed, else `0% (0/1)`.
- Line-rate / branch-rate computed from the above. Prose lines are omitted (neither covered nor uncovered).

API (T5.3, T5.5): `CoberturaWriter.toXml(CoverageReport report, String source, Instant timestamp)` returns the document; `write(file, xml)` writes it as UTF-8.
- **Document.** Starts with the `coverage-04` `DOCTYPE` (`http://cobertura.sourceforge.net/xml/coverage-04.dtd`) and uses `\n` line breaks with two-space indentation. `version="testotter-1"`; `timestamp` is epoch milliseconds from the engine clock; every `complexity` is `0`; each class has an empty `<methods/>`.
- **Names.** The package name is the spec's directory with `.` for `/` (`""` for a spec at the project root). The class name is the file name without `.md`. Packages are sorted by name, classes by spec path, lines by number.
- **Then lines.** These are the lines whose role is `THEN`, so an `And`/`But` after `Then` counts as well (§4). The coverage engine maps each index in `assertedThenSteps` to `Clause.steps[index].line` in the current spec and stores the result as `ClauseCoverage.assertedThenLines`. Indexes out of range and indexes of steps that are not Then lines are ignored. A clause "passed" when it is L2 or L3, the same rule as `hits`. A spec without a lock has no covered condition.
- **Rates.** `covered / valid`, written with `Double.toString`; `1.0` when there is nothing to count.

### 11.5 HTML report
`build/testotter/coverage/html/index.html`: single self-contained page per spec (inline CSS), rendered markdown with a left gutter coloured by line hit, clause badges (state + level), link to test source path. Generated with a small template engine (JTE or plain StringBuilder; no JS required).

API (T5.4): `HtmlReportWriter.render(CoverageReport report, Map<String, String> sources, String projectRoot)` returns the pages by relative path: `index.html` and `<spec path>.html` (for example `specs/payment/refund.md.html`). `write(directory, pages)` writes them as UTF-8.
- **Inputs.** `sources` holds the source text of each spec; a missing source is an `IllegalArgumentException`. A test of the report without a file is shown without a link. `projectRoot` is the project directory relative to the report directory, for example `../../../../`.
- **Index.** Totals as in §11.3 (`passing` and `strong` as whole percentages), then one row per spec, in report order, with its level counts and a link to its page.
- **Spec page.** One table row per source line, so the gutter matches the file exactly. The gutter is green (`hit`) for clause lines of L2/L3 clauses, red (`miss`) for clause lines of other clauses, and neutral for prose and lines outside clauses (§11.4).
  - Block syntax is recognised per line: front matter, fenced code, headings, list items, table rows and quotes.
  - Heading, list item, quote and paragraph text is rendered inline by commonmark, with raw HTML escaped and URLs sanitized. Text that commonmark reads as another block (`***`) stays escaped text.
  - The heading line of each clause carries the level and state badges and the test links.
- **Self-contained.** Every page has inline CSS and no script, no external stylesheet, image or font, so it opens without network access. Links are relative.

---

## 12. Verifier (`io.github.testotter.core.verify`)

### 12.1 Inputs
Specs, locks, baseline, discovered tests (from language adapter), current `inputsHash` per clause, configuration.

`Verifier.verify(VerifyInput) → VerifyResult` (T4.1) is a pure function: it reads no files and calls no adapter, so the caller (engine, §25) computes every hash first.

```java
public record VerifyInput(Path projectDir, List<CurrentSpec> specs, Map<String, LockFile> locks,   // locks by spec path
                          Optional<Baseline> baseline, List<DiscoveredTest> tests,                 // discovery order
                          Map<String, String> testHashes,      // testHash of every managed test, by test ID
                          Map<Path, String> fixtureHashes,     // fixtureHash of every managed test file
                          List<String> orphanExcludes,         // orphans.exclude globs, relative to projectDir
                          boolean pendingEnabled) {}           // verify.pending.enabled
public record CurrentSpec(Spec spec, Map<ClauseId, String> clauseHashes,
                          Map<ClauseId, String> inputsHashes) { public String path(); }   // path with "/"
```

`inputsHashes` follow §8, including the empty template ID for manual lock entries. Exclude globs use the `Glob` syntax of spec discovery (§5.1); an invalid glob is an `IllegalArgumentException`.

### 12.2 Algorithm

```
for each spec S:
    K  = managed test class with @TestotterSpec(S.path)
    LS = lock[S]
    fixtureEdited = K exists and LS exists and fixtureHash(K) != LS.fixtureHash

    for each clause C in S:
        P  = active pending of C (clause marker, else spec front matter; only if pending-enabled)
        L  = LS.clauses[C.id]
        Ts = methods in K with @TestotterClause(C.id)
        if L is missing and C.renamedFrom = O and LS.clauses[O] exists:
                                                   state = RENAME_PENDING   # §12.5
        elif |Ts| > 1:                             state = DUPLICATE_TEST
        elif Ts is empty:                          state = PENDING if P else MISSING_TEST
        else, with T = the single method in Ts:
            if L is missing:                       state = TEST_EDITED      # never generated or locked by Testotter
            elif id(T) != L.test:                  state = TEST_EDITED      # class or method moved / renamed
            elif hash(T) != L.testHash:            state = TEST_EDITED
            elif fixtureEdited:                    state = TEST_EDITED      # shared fixture code edited by hand
            elif C.clauseHash != L.clauseHash:     state = SPEC_CHANGED
            elif inputsHash(C) != L.inputsHash:    state = INPUTS_CHANGED
            elif P and T has @TestotterPending:    state = PENDING
            else:                                  state = IN_SYNC

for each managed test whose clause ID exists in no spec
    (and is not the old ID of a RENAME_PENDING clause):   state = CLAUSE_REMOVED
for each managed test class without a valid @TestotterSpec: all its tests are TEST_EDITED
for each hand-written test H:
    if exempt(H):                state = EXEMPT
    elif H in baseline:          state = ORPHAN_BASELINE
    elif excluded by glob:       state = EXEMPT
    else:                        state = ORPHAN_NEW
for each baseline entry no longer present: report "baseline can shrink" (info)
```

Precedence: `RENAME_PENDING` and `DUPLICATE_TEST` come first, because the clause ↔ test mapping is ambiguous until they are resolved. Then `TEST_EDITED` wins over `SPEC_CHANGED`, so a human edit is never silently overwritten by regeneration.

Details (T4.1):
- Managed tests are grouped by top-level class (`a.Outer$Inner#m` belongs to `a.Outer`); a class's spec is the `@TestotterSpec` of its tests.
- K: if several managed classes name the same spec, K is the one named by `LS.testClass`, else the first in discovery order; the tests of the other classes are `TEST_EDITED`. A spec with no lock file has no `L`, so a test that claims a clause is `TEST_EDITED`.
- `fixtureEdited` compares `fixtureHashes[file of K]` with `LS.fixtureHash`.
- A managed test of K without `@TestotterClause` is `TEST_EDITED` (added by hand). `CLAUSE_REMOVED` means the test's clause ID is not a clause of K's spec (and not the old ID of a `RENAME_PENDING` clause of that spec).
- `PENDING` with a test requires `@TestotterPending` on the test (`DiscoveredTest.pending`); without it, an in-sync test of a pending clause is `IN_SYNC`.
- Exclude globs match the test file relative to `projectDir`, with `/`.

### 12.3 Policies (defaults)

| State | Default |
|-------|---------|
| IN_SYNC, EXEMPT, ORPHAN_BASELINE | pass (ORPHAN_BASELINE = warning) |
| INPUTS_CHANGED | warn |
| MISSING_TEST, SPEC_CHANGED, TEST_EDITED, CLAUSE_REMOVED, RENAME_PENDING, DUPLICATE_TEST, ORPHAN_NEW | fail |
| PENDING | pass through `until` (inclusive, UTC date, §5.5), then fail; only if `verify.pending.enabled` |

API (T4.2): `enum Outcome { PASS, WARN, FAIL }`; `VerifyPolicy(Map<VerifyState, Outcome>)` needs an outcome for every state; `VerifyPolicy.defaults()` is the table above; `with(state, outcome)` returns a copy, so the engine maps `verify.inputsChanged: fail` to `with(INPUTS_CHANGED, FAIL)` and `orphans.failOnNew: false` to `with(ORPHAN_NEW, WARN)` (§26). `VerifyReport.judge(result, policy, clock)` gives each verdict its outcome (`JudgedClause(verdict, outcome, expired)`, `JudgedTest(verdict, outcome)`): the evaluation date is the UTC date of `clock.instant()`, whatever the clock's zone, and a `PENDING` verdict whose `until` is before that date is `expired` and fails. `failed()` is true if any verdict fails; `counts(outcome)` counts verdicts by state (for the `TestotterVerificationException` message, §16).

### 12.4 Output

```java
public enum VerifyState { IN_SYNC, MISSING_TEST, SPEC_CHANGED, INPUTS_CHANGED, TEST_EDITED, CLAUSE_REMOVED,
                          RENAME_PENDING, DUPLICATE_TEST, ORPHAN_BASELINE, ORPHAN_NEW, EXEMPT, PENDING }
public record VerifyResult(List<ClauseVerdict> clauses,      // specs by path, clauses in spec order
                           List<TestVerdict> tests,          // tests not reported through a clause, discovery order
                           List<String> baselineCanShrink) {}   // baseline entries without a test, sorted (info)
public record ClauseVerdict(String spec, ClauseId clause, VerifyState state,
                            List<String> tests,              // managed tests claiming the clause
                            Optional<Pending> pending) {}    // active pending, for the expiry policy (§12.3)
public record TestVerdict(String test, VerifyState state, boolean managed,
                          Optional<String> spec, Optional<ClauseId> clause) {}
```

- Console: grouped by state, each line with the fix (format in HLD).
- `build/testotter/verify/verify.json` (machine-readable, consumed by coverage).

Console (T4.2, `ConsoleReport(FixCommands).format(report)`): a header `Testotter: <n> problem(s), <m> warning(s)` (each part only if non-zero; `Testotter: no problems` otherwise), then the failing verdicts and then the warnings, each sorted by state in enum order. A line is two spaces, the state padded to the longest printed state plus two, and the subject: `Class#method (CLAUSE-ID)` without the package when one test claims the clause or for a test verdict, `<spec> <CLAUSE-ID>` otherwise; the next line is indented under the subject and starts with `→ ` and the fix. `FixCommands(generate, lock, adopt, baseline)` names the commands, so the Gradle plugin (`FixCommands.GRADLE`, `./gradlew testotter…`) and the CLI print their own. Each baseline entry without a test adds `  info: baseline entry <id> has no test; <baseline> shrinks the baseline`. Lines end with `\n`.

`verify.json` (T4.2, `VerifyJson.toJson(report)` / `write(file, report)`), keys in this order, pretty-printed with two-space indentation and `\n`:

```json
{
  "format" : 1,
  "evaluationDate" : "2027-01-15",
  "failed" : true,
  "failing" : { "TEST_EDITED" : 1 },            // counts by state, state order
  "warnings" : { "INPUTS_CHANGED" : 1 },
  "clauses" : [ { "spec" : "specs/refund.md", "clause" : "REFUND-001", "state" : "PENDING", "outcome" : "pass",
                  "tests" : [ ], "pending" : { "ticket" : "PAY-1", "until" : "2027-01-31", "expired" : false } } ],
  "tests" : [ { "test" : "com.acme.LegacyTest#a", "state" : "ORPHAN_NEW", "outcome" : "fail", "managed" : false,
                "spec" : null, "clause" : null } ],
  "baselineCanShrink" : [ ]
}
```

`pending` is `null` when the clause has no active pending marker. Outcomes are lower case.
- Exit: Gradle task fails with `TestotterVerificationException` listing counts per failing state.

### 12.5 Clause renames
1. The author changes the heading ID and adds `<!-- testotter:renamed-from OLD-ID -->` inside the clause.
2. `verify` reports `RENAME_PENDING` (fail, hint: run `testotter lock` or `testotter generate`). The test still annotated with `OLD-ID` is not reported as `CLAUSE_REMOVED`.
3. `lock` and `generate` migrate deterministically, without an agent call, as one step per spec: rewrite `@TestotterClause("OLD-ID")` to `NEW-ID` (and the ID prefix of `@DisplayName`) in the managed class, move the lock entry from `OLD-ID` to `NEW-ID`, append `OLD-ID` to `previousIds`, and recompute `testHash` (the annotation value is part of the method AST). `clauseHash` is unchanged because the ID token is not hashed (§5.4). The rewrite is `LanguageAdapter.renameClause(test, newId)` (§9.1), which returns the file's new text; the Java adapter replaces only the two string literals in the original text, so line endings, formatting and comments are kept, and the display name changes only if it starts with the old ID. The migrated entry keeps its provenance, hashes and `assertedThenSteps`; only `testHash` and `previousIds` change (T7.5). Both commands share `io.github.testotter.core.project.RenameMigration` (`rewrite(adapter, test, newId)`, `migrated(entry, oldId, testHash)`; T9.7).
4. After migration the marker is redundant: TOL012 (warn, auto-fixable) suggests removing it, and TOL007 stays quiet because `OLD-ID` is in `previousIds`.
5. If the clause text changed in the same edit, the migrated entry is then `SPEC_CHANGED` and regenerates normally.

---

## 13. Coverage Engine (`io.github.testotter.core.coverage`)

Level per clause:
- **L0** — no managed test (`MISSING_TEST`, or `PENDING` without a test).
- **L1** — a managed test exists but the clause is not L2: its state is neither `IN_SYNC` nor `INPUTS_CHANGED`, the test is pending (§5.5), or it was not run, failed or was skipped.
- **L2** — state ∈ {IN_SYNC, INPUTS_CHANGED} and test PASSED in the test reports of this build.
- **L3** — L2 and strength verified (Phase 2: PIT for unit; assertion lint for integration). In Phase 1, integration clauses reach L3 when G006 and G009 pass on the current source; unit clauses stop at L2.

Test results come from JUnit Platform Open Test Reporting XML, not from Gradle's JUnit XML. Gradle's JUnit XML names a test case by its display name (`REFUND-001 Full refund`, `[2] 2` for an invocation), so it cannot be mapped to a method. Each Open Test Reporting node carries a `java:methodSource` with the class and method name.

- **Report location.** The plugin writes the reports of each test task to `build/testotter/test-results/<task>/<n>/open-test-report.xml`, one directory per test JVM (§16.4).
- **Reader.** `TestResultReader.read(reportDirectories)` reads every `*.xml` file below the directories of `testotterTest`, `testotterIntegrationTest` and `testotterPendingTest`. It returns `TestResults(statuses, missingDirectories)`. `statuses` holds one `TestStatus` (§9.5) per test ID, sorted. A test that is in no report has no entry and counts as not run.
- **Test ID.** `className#methodName` of the `methodSource` of a `started` event. `className` is the binary name (`Outer$Inner`), as in §9.2. Display names never matter.
- **Aggregation.** Every node with a `methodSource` counts. This covers the method container, parameterized and repeated invocations and dynamic tests, across files and directories. A test is `FAILED` if any node is `FAILED` or `ERRORED`, or started without finishing. It is `PASSED` if every node is `SUCCESSFUL`, and `SKIPPED` otherwise (`SKIPPED`, `ABORTED`). Containers report `SUCCESSFUL` even when an invocation failed, which is why the invocations count too.
- **Skipped classes.** A test of a skipped (`@Disabled`) class has no node and is not run.
- **Errors.** A report that cannot be read or parsed, has an unknown status or misses an attribute raises `TOE-501`. A missing directory is listed in `missingDirectories` (§17).
- **Parsing.** Elements are matched by local name, so a newer schema version with the same names reads unchanged. DTDs and external entities are disabled.

API (T5.2):

```java
CoverageReport CoverageEngine.compute(CoverageInput input);
public record CoverageInput(List<Spec> specs, VerifyResult verify, TestResults results,   // §12.4
                            Set<String> strongTests, Map<String, LockFile> locks,          // locks by spec path
                            Map<String, String> testFiles) {}                              // repo-relative, by test ID
public record CoverageReport(List<ClauseCoverage> clauses) {                     // one per clause verdict
    int count(CoverageLevel level); double passingRatio(); double strongRatio(); }
public record ClauseCoverage(String spec, ClauseId clause, VerifyState state, List<CoveredTest> tests,
                             Optional<RunResult> result, CoverageLevel level, Map<Integer, LineRole> lines,
                             Set<Integer> assertedThenLines) {}
public record CoveredTest(String id, Optional<String> file) {}
public enum CoverageLevel { L0, L1, L2, L3; boolean passing(); }      // passing: L2 or L3
public enum RunResult { PASSED, SKIPPED, NOT_RUN, FAILED }                        // worst wins
public record CoverageThresholds(double minPassing, double minStrong) {          // 0..1, defaults 0 (§26)
    List<ThresholdBreach> breaches(CoverageReport report);
    void enforce(CoverageReport report); }                                         // TOE-502
```

- **Purity.** `compute` is pure. `strongTests` is computed by the caller (the engine): in Phase 1 it holds the integration tests whose source passes G006 and G009; unit tests are never in it; in Phase 2 PIT adds unit tests. A clause is L3 when it is L2 and every one of its tests is strong.
- **Consistency.** A verdict whose clause is not in `specs` is an `IllegalArgumentException`.

Thresholds: `coverage.minPassing` and `coverage.minStrong` (ratios); task fails below them. `CoverageThresholds.enforce` throws `TOE-502` and names every breached threshold, for example `coverage below threshold: coverage.minStrong 0.17 < 0.20`. A ratio equal to its threshold passes.

---

## 14. Agent SPI (`testotter-spi`, package `io.github.testotter.spi.agent`)

```java
public interface AgentAdapter extends AutoCloseable {
    String id();                                       // "anthropic", "bedrock", "claude-code", "scripted"
    AgentKind kind();                                  // MODEL or CLI_AGENT
    AgentResponse generate(AgentRequest request) throws AgentException;
    @Override void close();                            // releases resources; throws no checked exception
}

public record AgentRequest(String systemPrompt, String userPrompt, Path workDir,
                           Path expectedOutputFile, int maxOutputTokens, Duration timeout,
                           Map<String, String> metadata) {}

public record AgentResponse(String rawText, Optional<Path> outputFile, Usage usage, String modelId) {}
public record Usage(long inputTokens, long outputTokens, BigDecimal costUsd) {}

public interface AgentAdapterFactory extends TestotterExtension {   // ServiceLoader, see §24
    AgentAdapter create(Map<String, String> settings, CredentialProvider credentials);
}
```

`metadata` keys set by the orchestrator (§10.5): `clauseIds`, the unit's clause IDs separated by commas, and `attempt`, the validation attempt starting at 1. Adapters may ignore them; `scripted` uses them to find its response.

Adapters never read environment variables or credential files directly; they ask the `CredentialProvider` chain (§23.7). Every `generate` call is wrapped by the engine: `PolicyEnforcer.checkAgentCall` before, `AuditSink.record` after (§28).

### 14.1 Adapters (Phase 1)

| Adapter | Transport | Settings | Notes |
|---------|-----------|----------|-------|
| `anthropic` | `java.net.http` → Messages API | `model` (required), `credential` (default `anthropic.apiKey`), `baseUrl`, `maxTokens`, `effort`, `temperature`, `inputUsdPerMTok`, `outputUsdPerMTok` | no sampling parameters unless `temperature` is set (current models reject them); JSON extracted from the first fenced/raw JSON object. See below |
| `bedrock` | AWS SDK v2 `BedrockRuntimeClient.converse` | `model` (required), `region` (required), `credential` (default `aws.default`), `endpoint`, `temperature`, `inputUsdPerMTok` and `outputUsdPerMTok` (required) | AWS keys obtained through the provider chain for every call; no sampling parameters unless `temperature` is set. See below |
| `claude-code` | process: Claude Code CLI in non-interactive print mode | `model` (required), `command` (default `claude`), `allowedTools`, `bare`, `maxTurns`, `maxBudgetUsd`, `passEnv`, `credential`, `extraArgs` | runs in a temporary copy of `workDir`; the prompt (§10.3) tells it to write the JSON answer to `expectedOutputFile`; Testotter reads only that file. The CLI flags are pinned in the adapter and checked against a fake `claude`. See below |
| `scripted` | reads canned responses from `src/test/resources/scripted/*.json` | `dir` | deterministic; used by Testotter's own tests and the examples. See below |

**`scripted`** (T8.2, `ScriptedAgentAdapterFactory`, ID `scripted`, kind `MODEL`, registered in `META-INF/services`): `dir` defaults to `src/test/resources/scripted`; a relative `dir` is resolved against `request.workDir()`. The response of a request is the file `<clauseIds>.<attempt>.json`: the clause IDs of `metadata["clauseIds"]`, trimmed, sorted and joined with `+`, and `metadata["attempt"]`, e.g. `REFUND-003+REFUND-004.2.json`. The file is a UTF-8 JSON envelope `{"response": …, "usage": {"inputTokens": n, "outputTokens": n, "costUsd": d}, "modelId": "…"}`: a string `response` becomes `rawText` verbatim (so malformed answers can be scripted), an object or other JSON value is written as compact JSON; `usage` and its fields default to zero (`costUsd` may be a number or a string), `modelId` to `scripted`; `outputFile` is empty. Errors are `AgentException`s: a missing file `no scripted response: expected the file <absolute path, / separators>`, missing metadata `the scripted adapter needs metadata "<key>" to find the response`, an unreadable file `cannot read the scripted response <file>`, a malformed envelope `malformed scripted response <file>: <problem>`. Credentials are not used.

**`anthropic`** (T8.3, `AnthropicAgentAdapterFactory`, ID `anthropic`, kind `MODEL`, registered in `META-INF/services`):
- **Settings.** `model` is required. `baseUrl` (default `https://api.anthropic.com`, a trailing `/` is dropped) must be an `http` or `https` URL; `maxTokens` a positive whole number; `effort` one of `low`, `medium`, `high`, `xhigh`, `max`; `temperature` a number; `inputUsdPerMTok` and `outputUsdPerMTok` non-negative numbers, set together. A missing or invalid setting fails `create` with `TOE-801` (`the anthropic adapter <problem>`); a model that is neither in the built-in price table (`prices.properties` of the adapter, first-party USD per million tokens) nor priced by the two settings fails with `TOE-802`, so a budget (§10.8) never counts an unknown model as free.
- **Request.** `POST <baseUrl>/v1/messages` with headers `content-type: application/json`, `anthropic-version: 2026-10-21` and `x-api-key: <secret>`; body `{"model", "max_tokens": min(request.maxOutputTokens, maxTokens), "system" (left out when empty), "messages": [{"role": "user", "content": userPrompt}]}`, plus `"output_config": {"effort"}` and `"temperature"` only when set. No streaming, no tools, no server-side fallbacks (a fallback model would bypass a `PolicyEnforcer` model allowlist, §28). Each attempt's HTTP timeout is the time left until the deadline; redirects are not followed.
- **Credentials.** The `credential` name is resolved for every call; if no provider knows it, `generate` throws `AgentException` (`no credential <name> for the anthropic adapter: …`) before sending anything. The secret is sent only in `x-api-key`.
- **Response.** HTTP 200: `stop_reason` `end_turn` or `stop_sequence` is accepted; `max_tokens` (`the answer was cut off at max_tokens`), `refusal` (`the model refused the request (<category>)`) and any other reason fail with `AgentException`. The `text` blocks are joined in order (thinking blocks are skipped), and `rawText` is the first `{` that starts a complete valid JSON object, exactly as written, or the whole text if there is none. `modelId` is the response's `model`. `Usage`: input tokens are `input_tokens` + `cache_creation_input_tokens` + `cache_read_input_tokens`, output tokens `output_tokens`, cost = (input × input price + output × output price) / 10⁶. HTTP 429 and 5xx (including 529 overloaded) are retried (`RetryableStatusException`); other statuses fail with `the Messages API answered HTTP <status> <error.type>: <error.message>`.
- **Live test.** `AnthropicLiveTest` (`@Tag("live")`) calls the real API with `ANTHROPIC_API_KEY` and `-Dtestotter.live.anthropicModel` (default `claude-opus-5-6`); `live` tests run only with `-Ptestotter.live=true` (§14.2).

**`bedrock`** (T8.4, `BedrockAgentAdapterFactory`, ID `bedrock`, kind `MODEL`, registered in `META-INF/services`):
- **Settings.** `model` (a Bedrock model or inference-profile ID, e.g. `global.anthropic.claude-opus-5-6`) and `region` are required. `endpoint` (e.g. a VPC endpoint) must be an `http` or `https` URL with a host; `temperature` a number; `inputUsdPerMTok` and `outputUsdPerMTok` non-negative numbers, set together. Bedrock prices depend on the region and the inference profile, so the adapter ships no price table: without the two price settings `create` fails with `TOE-802`, whose hint names the model, the region and the [Amazon Bedrock pricing](https://aws.amazon.com/bedrock/pricing/) page (a settings example is in [errors.md](errors.md#toe-802)); a missing or invalid setting fails with `TOE-801` (`the bedrock adapter <problem>`).
- **Request.** `Converse` with `modelId` = `model`, one `user` message with `userPrompt`, the `system` block (left out when empty) and `inferenceConfig.maxTokens` = `request.maxOutputTokens`, plus `temperature` only when set. No streaming, no tools. The SDK client is built with the region, the optional endpoint override and `AwsRetryStrategy.doNotRetry()`, so only the retries above apply; each attempt's `apiCallTimeout` and `apiCallAttemptTimeout` are the time left until the deadline.
- **Credentials.** The `credential` name is resolved for every call, and again whenever the SDK signs a request, so refreshed temporary keys are used; the secret is the JSON form of §23.7. A missing credential (`no credential <name> for the bedrock adapter: …`) or a secret that is not that JSON (`credential <name> is not AWS keys: …`, without the secret or the parser's message) fails `generate` with `AgentException` before anything is sent.
- **Response.** Stop reason `end_turn` or `stop_sequence` is accepted; `max_tokens` (`the answer was cut off at max_tokens`) and any other reason (`unexpected stop reason "<reason>"`) fail with `AgentException`. `rawText` is the `text` content blocks joined in order (other blocks are skipped); `modelId` is the `model` setting. `Usage`: input tokens are `inputTokens` + `cacheReadInputTokens` + `cacheWriteInputTokens` (missing counts are zero), output tokens `outputTokens`, cost as for `anthropic`. A service error with HTTP 429 or 5xx (e.g. throttling) and an SDK client error (connection, attempt timeout) are retried; other service errors fail with `Amazon Bedrock answered HTTP <status> <error code>: <message>`.
- **Live test.** `BedrockLiveTest` (`@Tag("live")`) calls the real API with `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY`, `AWS_SESSION_TOKEN`, `AWS_REGION` and `-Dtestotter.live.bedrockModel` (default `global.anthropic.claude-opus-5-6`).

**`claude-code`** (T10.3, `ClaudeCodeAgentAdapterFactory`, ID `claude-code`, kind `CLI_AGENT`, registered in `META-INF/services`):
- **Settings.** `model` is required; it may not start with `-` or contain `" % ^ & | < > !`. `command` (default `claude`) is a name looked up in the `PATH` of the CLI's environment (on Windows with each `PATHEXT` extension, so `claude.exe` or `claude.cmd`) or a path. `allowedTools` (default `Read,Write,Edit,Glob,Grep`: no `Bash` and no web tools) is a comma-separated list of tool names. `bare` (`true` or `false`, default `true`), `maxTurns` (positive whole number, default 20), `maxBudgetUsd` (positive number, optional), `passEnv` (comma-separated environment variable names; a trailing `*` matches a prefix, e.g. `AWS_*`), `credential` (a credential name, optional) and `extraArgs` (arguments separated by whitespace, no quoting, appended last). `extraArgs` must not contain `" % ^ & | < > !` nor a flag the adapter pins or that defeats its isolation (`-p`, `--output-format`, `--permission-mode`, `--dangerously-skip-permissions`, `--tools`, `--allowedTools`, `--add-dir`, `--mcp-config`, `--settings`, `--setting-sources`, `--model`, `--fallback-model`, `--bare`, the system-prompt flags, `--max-turns`, `--max-budget-usd`, `--continue`, `--resume`, …, also as `--flag=value`). A missing or invalid setting fails `create` with `TOE-801` (`the claude-code adapter <problem>`). There is no price table: the cost is what the CLI reports, so `TOE-802` is not used.
- **Working copy.** `expectedOutputFile` must lie inside `workDir` (otherwise `AgentException`). The orchestrator passes an empty `workDir`, because the prompt already holds every admitted, redacted text (§10.5, §18); each call copies it to a fresh `testotter-claude-code-<random>/work` under the temporary directory (created `rwx------` where POSIX permissions exist), with directories and regular files only: symbolic links and the output path are left out, so the agent cannot follow a link out of the copy and a stale answer is never read back. A sibling `meta` directory, not visible to the agent's file tools, holds the system prompt, the user prompt, the empty MCP configuration and the standard streams. Both are deleted after the call, also when it fails; a file that cannot be deleted is logged and left.
- **Invocation.** The process runs in `work` with the arguments `-p "Follow the instructions on standard input." --output-format json --permission-mode dontAsk --tools <allowedTools> --allowedTools <allowedTools> --strict-mcp-config --mcp-config <meta>/mcp.json --no-session-persistence --disable-slash-commands`, then `--bare` (if `bare`), `--append-system-prompt-file <meta>/system-prompt.md` (if the system prompt is not empty), `--max-turns <maxTurns>`, `--max-budget-usd <maxBudgetUsd>` (if set), `--model <model>` and `extraArgs`. The positional prompt comes first because `--tools` and `--allowedTools` take several values. The user prompt is passed on standard input, never as an argument, because of the Windows command-line length and of `cmd.exe` quoting; the prompt is passed through unchanged (the template's output section names the file). With `dontAsk` and no TTY a tool call that is not allowed is denied, never left waiting. `request.maxOutputTokens` cannot be enforced by the CLI and is ignored; `maxTurns` and `maxBudgetUsd` bound the run instead. On Windows a `.cmd` or `.bat` command runs through `cmd.exe`, so an argument containing `" % ^ & | < > !` or a line break (e.g. a temporary directory with such a name) fails the call with `AgentException`.
- **Environment and credentials.** The CLI does not inherit the caller's environment. It gets `PATH`, `PATHEXT`, `HOME`, `USERPROFILE`, `SYSTEMROOT`, `COMSPEC`, `TEMP`, `TMP`, `TMPDIR`, `LANG`, `LC_ALL` (names ignore case on Windows) and the `passEnv` variables (e.g. `CLAUDE_CODE_USE_BEDROCK` and `AWS_*` for Bedrock), plus `DISABLE_AUTOUPDATER=1` and `CLAUDE_CODE_DISABLE_NONESSENTIAL_TRAFFIC=1`. The adapter reads its own process environment only to copy these variables. If `credential` is set, the name is resolved through the chain on every call (`no credential <name> for the claude-code adapter: …` if no provider knows it) and passed as `ANTHROPIC_API_KEY`, never as an argument; otherwise the CLI uses its own login. With `bare` (CLAUDE.md, hooks, skills, subagents, auto memory and MCP servers are not loaded) the CLI accepts only `ANTHROPIC_API_KEY` or an `apiKeyHelper`, so `bare: false` is needed for a stored login or Bedrock.
- **Timeout and stop.** `request.timeout` is the deadline of the run; a spent deadline fails before the process starts. At the deadline, on `close()` and on an interrupt, the adapter lists the process's descendants, asks it to exit (`SIGTERM`; on Windows `destroy` already terminates it), waits up to 2 s, then terminates it and every listed descendant forcibly. The failures are `claude-code call timed out after <timeout>` and `claude-code call interrupted` (the interrupt flag is kept). There are no transport retries: the CLI retries API errors itself, and every run costs.
- **Result.** Standard output must hold the result object of `--output-format json` (for an array of messages, its last `result` element). Exit code 0, `subtype` `success` and `is_error` false are required; otherwise `claude-code failed (<subtype>[, is_error], exit <n>): <result, errors or the end of standard error>`, or `claude-code exited with <n>: <end of standard error>` without a result. Quoted output is cut to its last 2000 characters and the API key is replaced by `***`. `Usage`: input tokens are `inputTokens` + `cacheReadInputTokens` + `cacheCreationInputTokens` summed over every model of `modelUsage` (without it, the `usage` object as for `anthropic`), output tokens `outputTokens`, cost `total_cost_usd` (required). `modelId` is the `model` setting; other models in `modelUsage` are logged at debug level.
- **Output file.** It must be a regular file (not a link) of at most 1 MiB in valid UTF-8: `the claude-code agent did not write <path>`, `… wrote <path>, not as a regular file`, `… with more than 1 MiB`, `… not in UTF-8` (paths relative, with `/`). It is copied to `expectedOutputFile`; `rawText` is its text and `outputFile` that path. Nothing else from the working copy is read back.
- **Tests and live test.** A fake `claude` (a `sh` script, or a `.cmd` file on Windows, starting a JDK-only Java main) records its arguments, environment, standard input and working copy; the pinned arguments are compared with a golden file. `ClaudeCodeLiveTest` (`@Tag("live")`) runs the real `claude` from `PATH` with `ANTHROPIC_API_KEY` and `-Dtestotter.live.claudeCodeModel` (default `claude-opus-5-6`).

Retries: transport errors and HTTP 429/5xx retried 3× with exponential backoff (1s, 4s, 16s); counted separately from validation attempts. `AgentRequest.timeout` is the deadline of the whole `generate` call, retries and backoff included: no attempt starts after it, a backoff that would end after it is not started, and the call then fails with `AgentException`. Adapters use the helper in `testotter-spi` (T8.1; `claude-code` does not retry, see above); `Retry-After` headers are ignored (the schedule is fixed):

```java
// io.github.testotter.spi.agent
public final class TransportRetry {
    public static final List<Duration> BACKOFF;                  // 1s, 4s, 16s
    public TransportRetry();                                     // Thread.sleep, system clock
    public TransportRetry(Sleeper sleeper, Clock clock);         // tests
    public static boolean isRetryable(int status);              // 429 or 500–599
    public <T> T call(Duration timeout, Attempt<T> attempt) throws AgentException;
    @FunctionalInterface public interface Attempt<T> { T run(Duration remaining) throws IOException, AgentException; }
    @FunctionalInterface public interface Sleeper { void sleep(Duration d) throws InterruptedException; }
}
public class RetryableStatusException extends IOException {      // thrown by an attempt for 429/5xx
    public RetryableStatusException(int status, String message); public int status(); }
```

`call` retries an `IOException` (including `RetryableStatusException`; any other status is the adapter's non-retried `AgentException`) and passes each attempt the time left. After the fourth failure it throws `AgentException("agent call failed after 4 attempts: <message>")`; when the deadline stops it, `agent call timed out after <timeout>[: <last message>]`; an interrupted backoff throws `agent call interrupted` and keeps the thread's interrupt flag. An `AgentException` or `RuntimeException` from an attempt is never retried. Messages of attempt failures must not contain credentials.

Adapters log through `System.Logger` (no logging library, §21), never with credential values; `close()` is idempotent and `generate` on a closed adapter throws `IllegalStateException`.

### 14.2 Contract tests
`testotter-tck` ships `AgentAdapterContract` (JUnit abstract test, §29): given a fixed request, adapter returns a response with non-null usage, honours timeout, and closes resources. Real-provider runs are tagged `@Tag("live")` and excluded from CI by default: the convention plugin excludes the tag from every `Test` task unless Gradle runs with `-Ptestotter.live=true`.

The implementing test overrides `extension()` and, as needed, these hooks: `settings()` (adapter settings under which the fixed request succeeds, e.g. a local stub server URL; default empty), `unresponsiveSettings()` (settings under which the backend never answers; default empty, which skips the timeout check), `credentials()` (default: every name resolves to a random canary secret), `secrets()` (default: the canary), `request(dir)` (default: a short request for `clauseIds` `TCK-001`, `attempt` `1`, 256 output tokens, 30 s timeout) and `assertResourcesReleased(adapter)` (default: no check). The checks:
- `generateReturnsUsage`: the fixed request returns non-null usage and a non-blank model ID.
- `generateHonoursTimeout`: with `unresponsiveSettings()` and a 1 s timeout, `generate` throws `AgentException` within 6 s.
- `closeReleasesResources`: after one request and `close()`, a second `close()` does not throw, `assertResourcesReleased` passes, and `generate` throws `IllegalStateException`.
- `credentialsAreNeverLogged`: while every `java.util.logging` record (the default `System.Logger` backend) is captured at level `ALL`, a successful and an unresponsive call run; no secret appears in the logs, in the failure's messages (with causes and suppressed exceptions), in the response or in the adapter's `toString()`.

---

## 15. `testotter-junit` (runtime annotations)

```java
@Retention(RUNTIME) @Target(TYPE)   public @interface TestotterSpec    { String value(); }
@Retention(RUNTIME) @Target(METHOD) public @interface TestotterClause  { String value(); }
@Retention(RUNTIME) @Target(TYPE)   public @interface TestotterDriver  { String value(); }
@Retention(RUNTIME) @Target(TYPE)   public @interface TestotterProbe   { String value(); }
@Retention(RUNTIME) @Target(TYPE)   public @interface TestotterFixtures { String value(); }   // known-good test data (§10.2, T10.2)
@Retention(RUNTIME) @Target(TYPE)   public @interface TestotterSupport { }
@Retention(RUNTIME) @Target({TYPE, METHOD}) public @interface TestotterExempt  { String reason(); }
@Retention(RUNTIME) @Target(METHOD) public @interface TestotterPending { String ticket(); String until(); } // ISO date
```

Only dependency: `junit-jupiter-api`, declared `compileOnly` at the oldest supported version (5.10.x, O3), so an API that exists only in JUnit 6 fails to compile (every user project already has it on the test class path); it is needed for the tag meta-annotations. Compiled for Java 21 (O3). `@TestotterClause` carries `@Tag("testotter")` and `@TestotterPending` carries `@Tag("testotter-pending")`, so build tools can filter them.

All eight are `@Documented`. The `verifyDependencies` task (part of `check`) fails the build if `testotter-junit` declares any `api`, `implementation` or `runtimeOnly` dependency, any `compileOnly` dependency other than `junit-jupiter-api` 5.10.x, or resolves a non-empty runtime class path.

---

## 16. Gradle Plugin (`testotter-gradle-plugin`)

### 16.1 Plugin ID and application
`plugins { id("io.github.testotter") version "x.y.z" }`. Requires Gradle 8.10+ running on JDK 21+ (O3) and the `java` plugin. Configuration-cache and build-cache compatible.

The plugin is a **thin wrapper over `TestotterEngine`** (§25): it reads `testotter.yaml` if present, applies DSL overrides (DSL wins per property), builds a `TestotterConfig`, and every task calls one engine operation. No Testotter logic lives in the plugin beyond Gradle wiring.

### 16.2 Source sets and configurations

| Source set | Directory | Extends | Notes |
|------------|-----------|---------|-------|
| `testotterSupport` | `src/testotterSupport/java` | `main` output on classpath | developer-owned |
| `testotterTest` | `src/testotterTest/java` | `testotterSupport` + `main` | managed, unit |
| `testotterIntegrationTest` | `src/testotterIntegrationTest/java` | `testotterSupport` + `main` | managed, integration |

Configurations:
- `testotterSupportImplementation`, `testotterTestImplementation`, `testotterIntegrationTestImplementation` (standard).
- `testotterSteering` — steering pack JARs.
- `testotterGenerator` — resolvable, contains `testotter-generate`, the selected agent adapter and `testotter-credentials-aws`; populated by the plugin from the configuration; **only resolved by AI tasks**. Details (T9.9): all three at the plugin's version; the adapter is `testotter-agent-<id>` when `agent.generate.adapter` names a built-in adapter (`scripted`, `anthropic`, `bedrock`, `claude-code`), else none (an organization adapter comes from `testotterExtensions`; none at all is `TOE-904`). The dependencies are added lazily from the configuration, so reading it happens only when the configuration is resolved; users may add more.
- `testotterExtensions` — resolvable, organization extension JARs (policy, audit, credentials, context policies, guardrails, steering sources, report sinks). Extensions that only affect generation (agent adapters, context policies) are also added to `testotterGenerator`; deterministic extensions (report sinks, steering sources, policy) are loaded by the engine directly.

The plugin adds `io.github.testotter:testotter-junit` (the plugin's version) to the three implementation configurations and JUnit Jupiter BOM if absent.

Wiring details (T7.1):
- The plugin applies the `java` plugin. `testotterSupport` has `main`'s output on its compile and runtime class paths; `testotterTest` and `testotterIntegrationTest` have `testotterSupport`'s and `main`'s. Each `…Implementation` and `…RuntimeOnly` configuration extends the one of the source set it sees (`testotterSupport` extends `implementation`/`runtimeOnly`, the managed test source sets extend `testotterSupport`'s), like `test` extends `main`.
- On `testotterTest` and `testotterIntegrationTest` only, each of these is added when the configuration is resolved, unless the configuration or one it extends already declares it: `platform("org.junit:junit-bom:<version the plugin was built with>")`, `org.junit.jupiter:junit-jupiter` (any `org.junit.jupiter` dependency counts) and `org.junit.platform:junit-platform-launcher` (runtime only). `org.junit.platform:junit-platform-reporting` is always added to their runtime-only configurations (§16.4). JUnit dependencies other than the BOM have no version, so the project's BOM, or the plugin's, decides it.
- `testotterSteering`, `testotterGenerator` and `testotterExtensions` are resolvable, not consumable, and empty unless filled (`testotterGenerator` always holds the generation modules, see above). Each `steering.packs` coordinate of the configuration (file or DSL) is a `testotterSteering` dependency; users add extension JARs to `testotterExtensions` themselves (§16.4).

### 16.3 Extension DSL

```kotlin
testotter {
    specs.from("specs")                         // ConfigurableFileCollection
    language = "java"
    steering {
        packs.add("io.github.testotter.steering:junit-core:1.0.0")
        dirs.from("testotter/steering")
    }
    agent {
        generate { adapter = "anthropic"; settings.put("model", "…") }
        review   { adapter = "claude-code" }           // Phase 2
        budget   { maxCostUsd = 5.0; maxTokens = 2_000_000; maxClauses = 200 }
        maxAttempts = 3
    }
    generate {
        contextAllowlist.add("src/main/java/**")
        redact.add("(?i)internal-token-[a-z0-9]+")
        runIntegration = false
        maxTimeoutSeconds = 30
        integrationPackage = "org.acme.integ"      // no default
    }
    verify {
        inputsChanged = "warn"                          // "warn" | "fail"
        orphans { baseline = file("testotter/baseline.json"); failOnNew = true; exclude.add("**/arch/**") }
        pending { enabled = false }
    }
    coverage { minPassing = 0.0; minStrong = 0.0; cobertura = true; html = true }
    extensions {
        enabled.addAll("my-org-policy", "my-org-audit")
        disabled.add("report-html")
        extension("my-org-policy") { settings.put("required", "true") }
    }
    configFile = file("testotter.yaml")             // default; DSL values override file values
}
```

All properties are lazy (`Property`, `ListProperty`, `MapProperty`, `ConfigurableFileCollection`). The DSL mirrors the `testotter.yaml` schema (§26.1) key by key, with two exceptions: there is no `testotter` format key, and no `layout` block, because the plugin derives the layout from the source sets (§16.2). Types: whole numbers are `Int`, decimals and ratios `Double`, `verify.inputsChanged` is the YAML word (`"warn"` or `"fail"`, checked by the engine), settings are `String` to `String`. In Java the `extensions` block is `getExtensionsBlock()`, because `getExtensions()` belongs to Gradle's `ExtensionAware`.

Merge with `testotter.yaml` (§26.2): the DSL values become `ConfigOverrides` of the front end `gradle`. A scalar overrides its key when it is set; a list, a settings map or a file collection overrides when it is not empty. An empty list therefore leaves the file's value; to clear a list that `testotter.yaml` sets, change the file. File values (`specs`, `steering.dirs`, `verify.orphans.baseline`) become project-relative paths with `/`, sorted for collections; a file outside the project, or the project directory itself, fails the build. `configFile` unset reads `testotter.yaml` if it exists (§26.3).

`testotterConfig` (group `help`, never up to date) prints `EffectiveConfig.render()` (§26.3). A `TestotterException` from loading fails the task with `<message> [<code>]` and `hint: <hint>`.

### 16.4 Tasks

| Task | Type | Inputs | Outputs | Wiring |
|------|------|--------|---------|--------|
| `testotterLint` | `TestotterLintTask` (cacheable) | same files as verify (see below), `main` compile class path | `build/testotter/lint/lint.json` | `check` depends on it |
| `testotterVerify` | `TestotterVerifyTask` (cacheable) | specs, locks, baseline, steering, managed + hand-written test sources, support + main sources; `evaluationDate` (only when `verify.pending.enabled`, see below) | `build/testotter/verify/verify.json` | `check` depends on it |
| `testotterTest` | `Test` | `testotterTest` source set, excluding tag `testotter-pending` | test reports | `check` depends on it |
| `testotterIntegrationTest` | `Test` | `testotterIntegrationTest` source set, excluding tag `testotter-pending` | test reports | not wired to `check` |
| `testotterPendingTest` | `Test` | managed tests tagged `testotter-pending` | test reports (`ignoreFailures = true`) | runs before `testotterCoverage` when pending is enabled; never a gate |
| `testotterCoverage` | `TestotterCoverageTask` (not cacheable) | same as verify, test reports (the engine verifies again, so clause states are never stale) | coverage JSON/Cobertura/HTML | `check` depends on it; mustRunAfter tests |
| `testotterBaseline` | `TestotterBaselineTask` | hand-written tests | `testotter/baseline.json` | manual |
| `testotterLock` | `TestotterLockTask` | specs, managed tests, steering | lock files | manual; `--spec`, `--clause`; accepts hand-written managed tests into the lock with `provenance.agent = "manual"` (release 0.1 workflow without AI); migrates clause renames (§12.5) |
| `testotterGenerate` | `TestotterGenerateTask` (never cacheable, `doNotTrackState`) | everything + `testotterGenerator` classpath | working tree, `build/testotter/generate/` | manual; options `--spec`, `--clause`, `--force`, `--tdd`, `--strict`, `--plan`, `--debug-prompts` |
| `testotterImpact` | `TestotterImpactTask` | same as verify | report | manual (Phase 2 full; Phase 1 lists INPUTS_CHANGED by cause) |

Test tasks: `testotterTest` and `testotterIntegrationTest` run the classes of their source set with JUnit Platform, excluding tag `testotter-pending`; `testotterPendingTest` runs the classes of both with only that tag. All three are in group `verification`.

Test reports: the three test tasks add `org.junit.platform:junit-platform-reporting` to their runtime classpath. Its version is the JUnit Platform version already on that classpath. The tasks set the system properties `junit.platform.reporting.open.xml.enabled=true` and `junit.platform.reporting.output.dir=build/testotter/test-results/<task>/{uniqueNumber}`, so parallel forks never overwrite each other. That directory is a task output and is deleted before each run, so it only holds the reports of the current run (§13). Gradle's own JUnit XML and HTML reports stay unchanged.

Pending expiry and caching: the verify result depends on the current date when pending is enabled (§5.5). `TestotterVerifyTask` therefore declares `@Input evaluationDate` (ISO UTC date from the engine clock) when `verify.pending.enabled = true`, and no date input otherwise, so projects without pending keep full UP-TO-DATE and build-cache reuse. Projects with pending get at most one cache miss per day. `testotterCoverage` verifies again (§25.2), so it declares the same `evaluationDate` input as `testotterVerify` when pending is enabled.

Lint and verify (T7.3):
- **Engine.** Each task creates the engine when it runs and closes it afterwards (§25.1). The plugin class path (with `testotter-lang-java`) is the built-in extension source, a class loader over `testotterExtensions` an external one (§28.1); it is closed with the engine. The layout comes from the source sets: `main`, `testotterSupport`, `testotterTest` + `testotterIntegrationTest` and `test` (hand-written), so `layout` in `testotter.yaml` is ignored in Gradle. `testotterLint` passes the compile class path of `main` for subjects that are not main sources (TOL005). Steering packs are the resolved `testotterSteering` JARs, passed to the engine as `steering.packs` paths. Reports go to `build/testotter` through the report sinks (§23.6).
- **Configuration at configuration time.** The plugin reads `testotter.yaml` (or `configFile`) through Gradle's `providers.fileContents`, so the configuration cache notices a change, and merges the DSL overrides (§16.3). It uses the result only to declare inputs; the task loads the configuration again when it runs. An invalid file fails the build when a task that needs it is scheduled, with code and hint.
- **Inputs.** `configuration` (`@Input`): the effective configuration as `testotterConfig` prints it. `sources` (`@InputFiles`, path sensitivity relative to the project): the files under the project directory matching the spec roots, steering directories, `testotter/locks/`, the baseline and the source directories of the layout; paths outside the project, or the project directory itself as a root, are not tracked. `steeringPacks` and `extensionJars` (`@Classpath`); `compileClasspath` (`@Classpath`, lint only).
- **Evaluation date.** `-Ptestotter.evaluationDate=YYYY-MM-DD` sets the date the engine clock shows (the time of day stays current); otherwise it is today in UTC, from a Gradle value source, so the configuration cache follows the date. An invalid date fails the task. `evaluationDate` is the `@Input` of `testotterVerify` only when `verify.pending.enabled` (see above).
- **Outcome.** An error finding (lint) or a failing verdict or unparseable spec (verify) fails the task with `TestotterVerificationException`, whose message is the console report: the lint lines and summary of `testotter lint`, or `ConsoleReport(FixCommands.GRADLE)` (§12.4) plus `  invalid specification <spec>; ./gradlew testotterLint shows the errors`. Otherwise the report is logged as a warning if it has warnings, else at info level. Engine errors (`TestotterException`) fail with `<message> [<code>]` and `hint: <hint>`. Both tasks are cacheable, in group `verification`, and `check` depends on them. `verify.json` is identical to the one of `testotter verify` on the same project and day.

Coverage, baseline and impact (T7.4):
- **`testotterCoverage`.** Configured like `testotterVerify` (same inputs and `evaluationDate`), plus the report directories of the test tasks (`build/testotter/test-results/<task>`) as inputs. It reads `testotterTest`'s directory always (missing: the warning of §25.2) and those of `testotterIntegrationTest` and `testotterPendingTest` when they exist, since those tasks are not part of every build. It does not depend on the test tasks, so `check` runs only `testotterTest`; it `mustRunAfter` all three, and depends on `testotterPendingTest` when `verify.pending.enabled`. Output: `build/testotter/coverage/` (`coverage.json`, `cobertura.xml`, `html/` from the report sinks). Not cacheable (`@DisableCachingByDefault`): the test reports change with every test run. A breached threshold fails with `TestotterVerificationException`; the message, and the lifecycle log otherwise, is the text of `testotter coverage`.
- **`testotterBaseline`.** Untracked; writes the baseline file and logs `Testotter baseline: <file> has <n> test(s), <a> added, <r> removed`.
- **`testotterImpact`.** Untracked; logs `<spec> <clause>: <causes>` per clause and `Testotter impact: <n> clause(s)`, like `testotter impact`.
- All three are in group `verification`.

Generate (T9.9): `testotterGenerate [--spec=<path>]… [--clause=<id>]… [--force] [--tdd] [--strict] [--plan] [--debug-prompts]` is untracked (`@UntrackedTask`) and in group `verification`; it calls `engine.generate` (§25.2) in a worker JVM (§16.5).
- **Options.** They mirror `testotter generate` (§27). `--spec` and `--clause` are repeatable and checked like those of `testotterLock` (`InvalidUserDataException`); the flags default to false. `--plan` is the engine's dry run (`GenerateOptions.dryRun`): Gradle parses `--dry-run` anywhere on the command line as its own option, so `./gradlew testotterGenerate --dry-run` would skip every task instead (only `./gradlew -- testotterGenerate --dry-run` would reach the task). The CLI keeps `--dry-run`.
- **Class paths.** Generated unit tests compile against `main`'s classes plus `testotterTestCompileClasspath` and run on `main`'s classes plus `testotterTestRuntimeClasspath`; generated integration tests use `main`'s classes plus `testotterIntegrationTestCompileClasspath` and `testotterIntegrationTestRuntimeClasspath` (task properties `integrationCompileClasspath` and `integrationRuntimeClasspath`, `ProjectLayout.forLevel`, §9.1, §9.5, T10.5). The support sources are compiled from source by the language adapter, and the existing managed tests are not compiled first, so a stale managed class never blocks generation.
- **Ordering.** The compile tasks of `testotterTest` and `testotterIntegrationTest`, `testotterLint`, `testotterVerify`, `testotterCoverage`, `testotterBaseline`, `testotterImpact` and `testotterLock` `mustRunAfter` it, so `./gradlew testotterGenerate check` checks what it wrote.
- **Output.** The text of `testotter generate` (§27.2) at lifecycle level; engine warnings as `warning: <message>`. With `--strict`, a failed result fails with `TestotterVerificationException` carrying that text; an engine error fails with `<message> [<code>]` and `hint: <hint>`. The task rethrows the failure of the work without Gradle's worker wrappers. The clock is the system clock in UTC, like `testotterLock` and the CLI; `-Ptestotter.evaluationDate` does not apply. Configuration-cache compatible; `testotterGenerator` is resolved only when the task is scheduled.

Lock (T7.5): `testotterLock --spec=<path> [--clause=<id>]` is untracked and in group `verification`. `--spec` is resolved against the project directory and must stay inside it; `--clause` must be a valid clause ID; otherwise the build fails with `InvalidUserDataException`. It calls `engine.lock` (§25.2), logs the text of `testotter lock` (`locked <clause>`, `refused <clause>: <reason>`, `Testotter lock: <spec>, <n> locked, <m> refused`) and fails with `TestotterVerificationException` when a clause is refused.

### 16.5 Isolation
AI tasks run their work via the Worker API with `processIsolation { classpath.from(testotterGenerator); forkOptions { jvmArgs(<the formatter flags of §10.6>) } }`, passing the `GenerationService` (§25.3) into the engine: the merge formats in process and needs the `jdk.compiler` exports, which a class-loader-isolated worker in the Gradle daemon cannot add (T9.9). The plugin's own classpath contains only `testotter-engine` and its deterministic dependencies (`testotter-core`, `testotter-model`, `testotter-spi`, `testotter-lang-java`). Deterministic tasks never resolve `testotterGenerator`.

Details (T9.9):
- **Worker class path.** Gradle puts the class path of the work action's class loader (the plugin's) into the worker after `testotterGenerator`, so the worker sees the engine and the generation modules in one class loader. That loader is the built-in extension source; its first `GenerationService` (`ServiceLoader`) is the engine's generation service (none: `TOE-905`). The worker JVM is the isolation of §25.3: the daemon never loads a generation class. `testotterExtensions` stays an external source over its own class loader, closed after the run.
- **Worker JVM.** The launcher of the project's Java toolchain (`java.toolchain`, the Gradle JVM when none is set), so generated tests compile and run on the project's JDK like `testotterTest`; a toolchain below Java 21 fails with `InvalidUserDataException`. JVM arguments: the formatter flags (the plugin's constant, checked against the build's `testotter.formatter-exports` by a test); heap and environment are Gradle's defaults, so provider credentials in environment variables reach the worker.
- **Parameters.** Plain values: project directory, configuration file, DSL overrides, steering pack and extension JARs, the layout directories, the two class paths, `build/testotter` and the options. The worker builds the same `EngineEnvironment` as the other tasks (`EngineRequest`) with `withGenerationService` and `withTestRuntimeClasspath`, and the user `user.name`.

---

## 17. Error Handling

| Situation | Behaviour |
|-----------|-----------|
| Malformed spec (YAML / markdown) | lint error (TOL013, or the rule for the affected key) with file:line; verify treats the spec as unparseable → fail |
| Lock file schema mismatch | fail with message to run `testotterGenerate --relock` (Phase 2) or delete the lock |
| Agent transport failure | retried (§14.1); after retries the clause is `failed` in the generate report |
| Budget exhausted | remaining clauses `skipped: budget`; task succeeds unless `--strict` |
| JavaParser failure on a test file | verify fails for that file with the parser message |
| Missing test reports | coverage treats tests as not run (L1) and warns |
| Unreadable or malformed test report | coverage fails with `TOE-501` |

All Testotter exceptions extend `TestotterException(code, message, hint[, cause])` (unchecked, in `testotter-model` so every module and extension can use it); codes `TOE-xxx` are documented with their hints in [`docs/errors.md`](errors.md); a test in `testotter-cli` fails when a code in the main sources is missing there or in the table below. Codes assigned so far:

| Code | Error |
|------|-------|
| `TOE-101` | lock or baseline file has an unsupported format version (§11) |
| `TOE-102` | malformed lock or baseline file (§11) |
| `TOE-103` | lock or baseline file cannot be read or written (§11) |
| `TOE-201` | invalid steering file (§7.1) |
| `TOE-202` | a steering file or pack cannot be read (§23.5) |
| `TOE-301` | subject class missing or not in the main sources; driver, probe or fixtures class not in the support sources (§9.4) |
| `TOE-302` | Java source cannot be read or parsed (§9) |
| `TOE-303` | no managed test class name for an integration spec without `testClass` (§9.1) |
| `TOE-401` | operation denied by a `PolicyEnforcer` (§28) |
| `TOE-402` | an audit sink marked `required` failed (§28.2) |
| `TOE-501` | a test report cannot be read or parsed (§13) |
| `TOE-502` | coverage below `coverage.minPassing` or `coverage.minStrong` (§13) |
| `TOE-503` | malformed `coverage.json` or another format (§11.3) |
| `TOE-504` | a report sink marked `required` failed (§23.6) |
| `TOE-601` | invalid configuration file (§26.3) |
| `TOE-602` | invalid front-end configuration override (§26.3) |
| `TOE-603` | the configuration file cannot be read (§26.3) |
| `TOE-611` | extension enablement cannot be applied (§24.1) |
| `TOE-612` | two running extensions of one SPI share an ID (§24.1) |
| `TOE-613` | an extension does not support this `testotter-spi` version (§24.1) |
| `TOE-614` | an extension cannot be loaded or initialised (§24.1) |
| `TOE-701` | no running language adapter has the configured `language` (§25.2) |
| `TOE-702` | `lock` names a spec or clause that does not exist, or a spec that cannot be parsed (§25.2) |
| `TOE-703` | project files (specs) cannot be read or written by an engine operation (§25.2) |
| `TOE-801` | an agent adapter setting is missing or invalid (§14.1) |
| `TOE-802` | an agent adapter has no price for the model (§14.1) |
| `TOE-901` | invalid generation request or setting, such as an unknown `--spec` or `--clause` (§10.1) |
| `TOE-902` | a file of the generation context cannot be read (§10.2) |
| `TOE-903` | a prompt template cannot be rendered (§10.3) |
| `TOE-904` | no agent adapter can run the generation (§10.5) |
| `TOE-905` | `generate` has no generation service: none in the environment, the CLI's generation class path is missing or holds none, or the Gradle worker's class path holds none (§16.5, §25.3, §27.1) |
| `TOE-906` | two specs generate the same managed test class (§25.2) |
| `TOE-909` | two clauses of a spec give the same test method name (§9.1, §25.2; lint TOL016) |
| `TOE-907` | google-java-format cannot run: the JVM lacks the `jdk.compiler` exports (§10.6) |
| `TOE-908` | a file of the generation run cannot be written (§10.5, §10.6) |
| `TOE-920` | the running Java has no system compiler (§9.5) |
| `TOE-921` | the JUnit Platform cannot run on the test runtime class path (§9.5) |
| `TOE-922` | the class output directory cannot be cleaned or written (§9.5) |
| `TOE-930` | an extension guardrail rule failed (§23.4) |

---

## 18. Security

- Credentials only through `CredentialProvider` (§23.7); built-in providers read environment variables (`env`, in `testotter-engine`) and the AWS credential chain (`aws`, in `testotter-credentials-aws`, generation class path only). Configuration holds credential **names**, never values.
- `PolicyEnforcer` and `AuditSink` (§28) let an organization restrict and record every agent call without changing the core.
- Redaction and context allowlist (§10.2) before any agent call; the full prompt is written to `build/testotter/generate/prompts/` only when `--debug-prompts` is set.
- `claude-code` adapter runs in a temporary copy of `workDir`, which the orchestrator leaves empty: the prompt holds the admitted, redacted context, so no project file and no method body (D9) is in it; links are not copied, only `expectedOutputFile` is read back, the CLI gets an allowlisted environment (no inherited secrets), no shell or web tools by default, no MCP servers and, with `bare`, no CLAUDE.md or hooks (§14.1).
- The verifier and coverage tasks have no network code (ArchUnit-enforced).

---

## 19. Observability

- Gradle log levels: lifecycle summary, info per clause, debug per agent call.
- Agent adapters log through `System.Logger` and never log credentials (§14.1, checked by `AgentAdapterContract`).
- `build/testotter/generate/report.json` includes timing per phase (context, agent, compile, run), tokens, cost.
- Coverage JSON is the integration point for dashboards and the SpecGate join (Phase 3).

---

## 20. Testing Strategy for Testotter Itself

| Layer | Approach |
|-------|----------|
| Model, parser, lint, steering, hashing | Plain JUnit Jupiter 6 + AssertJ; golden files under `src/test/resources/golden/` |
| Java adapter | Fixture source trees; hash stability tests (reformatting must not change `testHash`; token change must) |
| Verifier | Table-driven tests: one fixture project per state |
| Deterministic pipeline | `integrationTest` source set in `testotter-core` (in `check`): spec parsing → lint → steering → discovery → hashes → verify on a copy of the fixture project under `src/integrationTest/resources/projects/` (`refunds`: one unit spec, repo steering, a lock with real hashes, a baseline, managed and hand-written tests, support and main sources; `shipments`: one integration spec with a driver and a probe, a lock with real hashes and a managed integration test), with the real Java adapter; golden `VerifyResult` under `src/integrationTest/resources/golden/`, and edits that flip exactly the expected states |
| Coverage / Cobertura | Golden XML compared after canonicalization; XSD/DTD validation |
| Generate | `scripted` adapter with canned good/bad responses: guardrail rejection, compile error retry, ambiguity, budget stop |
| Gradle plugin | Gradle TestKit functional tests against `src/functionalTest/resources/projects/*` (`./gradlew functionalTest`, not in `check`, run in CI); configuration cache enabled in tests and `--warning-mode=fail`. The test builds resolve Testotter artifacts from the staging repository `build/staging-repo/`, to which the released modules (the steering packs too, from 0.3) and the plugin publish first, and pinned third-party artifacts (JUnit) from Maven Central and the Gradle Plugin Portal, the only network use in tests. `ReleaseSmokeFunctionalTest` builds `examples/getting-started` with the plugin applied by ID and version (`testotterLock`, then `check`) and runs `testotter verify` from the CLI zip; ProjectBuilder unit tests cover the plugin code for the coverage gate |
| Architecture | ArchUnit rules (§3.1) |
| SPIs | Every built-in extension (agent adapters, Java adapter, default context policy, built-in guardrails, default audit/report sinks, env/AWS credential providers) runs its TCK (§29) |
| Engine and CLI | Engine API tests with fixture projects; CLI tests comparing output and exit codes with the Gradle tasks on the same fixtures |
| Release | `.github/workflows/release.yml` on a tag `v<major>.<minor>.<patch>` on `main`, in the GitHub environment `release` (owner approval, secrets): checks the tag and the `CHANGELOG.md` section `## [<version>] - <date>`, runs `build functionalTest` with `-Pversion=<version>`, then uploads the signed libraries to Maven Central (`publishAndReleaseToMavenCentral`), the plugin to the Gradle Plugin Portal (`publishPlugins`) and the CLI zip and tar.gz to a GitHub Release with the changelog section as notes. A second job waits until Maven Central and the Plugin Portal serve the version and runs `releaseSmokeTest`: the same smoke test against the published plugin, libraries and CLI. The version comes only from the tag; `gradle.properties` keeps the next `-SNAPSHOT` |
| Live adapters | `@Tag("live")`, manual or nightly with secrets |
| User documentation | The reference pages in `docs/` are tested against the code (T10.7): `ConfigReferenceTest` (`testotter-engine`) generates the Key, Type and Default columns of `docs/configuration.md` from the schema (§26.1) and fails if the page differs or a key has no description (`-Ptestotter.updateDocs=true` rewrites the columns); `ExtensionDocsTest` requires a section per SPI of `ExtensionRegistry.SPIS` in `docs/extensions.md` naming the TCK contract of that SPI; `LintRulesDocsTest` (`testotter-core`) and `GuardrailDocsTest` (`testotter-lang-java`) require one section per built-in lint rule, with its severity, and per built-in guardrail in `docs/rules.md`. `.github/scripts/check_md_links.py` (CI) fails on a relative link to a missing file or to a missing heading anchor of a Markdown file; its tests (`test_check_md_links.py`, `unittest`) run under coverage.py in the Linux CI job, which passes `build/python-coverage.xml` to SonarQube Cloud |
| End-to-end | The example projects (T10.5) are standalone builds as a user writes them: they apply the plugin by ID and the released version (`0.3.0`) and declare the steering packs by coordinate at the same version; `examples/payments-unit` also takes the Acme JAR from `../sample-extension/build/libs/sample-extension.jar`. They commit their generated tests and locks. `ExamplesFunctionalTest` (in `functionalTest`) copies each one with the JAR next to it, replaces the pinned version with the build's and puts the staging repository first, then runs `check` on the committed state, deletes the managed test and lock, runs `testotterGenerate --debug-prompts` with the `scripted` adapter and requires the regenerated class to be byte-identical to the committed one, after a first answer that a guardrail rejects (`payments-unit`: Acme X-ACME-001; `payments-integration`: G012 with `aws-integration.no-direct-sdk`), and runs `check` again. It also checks that the examples pin the version-catalog versions of their libraries (AssertJ, Awaitility, AWS SDK `sqs`, Testcontainers `testcontainers-localstack`; example-only, not in any Testotter artifact). `PaymentsIntegrationDockerTest` (tag `docker`, excluded from `functionalTest`) runs `testotterIntegrationTest testotterCoverage` of `payments-integration` against LocalStack (`localstack/localstack:4.14.0`, the last image that runs without an auth token) through Testcontainers; the task `examplesDockerTest` runs it, in the CI job "Examples (Docker)" (Linux, Docker) |

Coverage gate for Testotter's own code: ≥ 85% line coverage on `testotter-core` and `testotter-engine`, ≥ 80% on every other module with production code (JaCoCo, enforced in `check`); every line and branch a change adds is covered unless it is unreachable, justified in the PR. Modules without production classes are skipped.

Static analysis:
- **Checkstyle**, in `check`, any violation fails the build. Rule set `config/checkstyle/checkstyle.xml` covers only what Spotless (formatting) and Error Prone (bug patterns) do not: Javadoc on public types and members, naming, no star imports, no `System.out`/`System.err`/`printStackTrace`, file and method length, cyclomatic complexity, `final` parameters. No formatting modules.
- **PMD** (with CPD), in `check`, any violation fails the build. Curated rule set `config/pmd/ruleset.xml` limited to what Error Prone and Checkstyle do not cover: design (god classes, coupling, excessive nesting, immutable fields), best practices, error-prone and multithreading patterns, simple performance issues (unused code and empty `catch` blocks are Error Prone's `UnusedVariable`, `UnusedMethod` and `EmptyCatch`); CPD reports duplicated blocks above 100 tokens.
- **SonarQube Cloud** (organization `testotter`, project `Testotter_testotter`, quality gate *Sonar way*) adds the dashboard and a PR quality gate. The root project applies `org.sonarqube`; the Linux CI job runs `./gradlew sonar` after `build` on every pull request from this repository and on `main`, with each module's JaCoCo XML report (`build/reports/jacoco/test/jacocoTestReport.xml`). Markdown-only pull requests get a light analysis (`classes testClasses sonar`, no tests), because the quality gate is a required check on `main`. The step is skipped when `SONAR_TOKEN` is unavailable (pull requests from forks; Dependabot has its own copy of the secret). `build` never runs `sonar`, so a local build never contacts SonarQube. PMD stays the offline gate with its full rule set: rules that Sonar also checks fail first in the local build, so none are dropped (T7.7 review). Gradle dependency verification (`gradle/verification-metadata.xml`, Sonar rule `kotlin:S6474`) is not used: Dependabot does not update the checksums, so every dependency update would fail; the issue is accepted in SonarQube Cloud, and CI validates the Gradle wrapper.

---

## 21. Technology Stack

| Concern | Choice |
|---------|--------|
| Language / runtime | Java 21 for all artifacts (O3) |
| Build | Gradle 8.10+, Kotlin DSL, version catalog, convention plugins |
| Markdown | commonmark-java + GFM tables + front-matter (YAML via snakeyaml-engine) |
| JSON | Jackson (sorted keys for lock files) |
| Java parsing | JavaParser + symbol solver |
| Formatting | google-java-format, pinned by the version catalog (also Spotless's) and a runtime dependency of `testotter-lang-java`; needs the `jdk.compiler` exports of §10.6 |
| Test execution | JUnit Platform Launcher |
| Test results | JUnit Platform Open Test Reporting (`junit-platform-reporting`, added by the plugin to the test runtime classpath; parsed with the JDK StAX parser) |
| Mutation (Phase 2) | PIT |
| AWS | AWS SDK for Java v2 (Bedrock Runtime in `testotter-agent-bedrock`; `auth` in `testotter-credentials-aws`) |
| HTTP | `java.net.http.HttpClient` |
| CLI | picocli; distributed as a zip/tar with `bin/testotter` launcher and `lib/` + `lib/generate/` |
| Testing (Testotter's own tests) | JUnit Jupiter 6 + AssertJ; user-facing modules (`testotter-junit`, `testotter-tck`) compile against `junit-jupiter-api` 5.10.x (O3) |
| Quality | Spotless, Error Prone, Checkstyle, PMD + CPD, ArchUnit, JaCoCo (coverage gate); SonarQube Cloud in CI (§20) |
| CI | GitHub Actions |

---

## 22. Key Design Decisions (LLD level)

| Decision | Choice | Rationale |
|----------|--------|-----------|
| Unit of generation | one class per spec, one method per clause | Stable files, minimal churn, simple merge |
| Agent output | whole class, Testotter merges per method | Agents are better at whole files; merge keeps untouched clauses byte-identical |
| Compile/run during generation | in-process (javax.tools + JUnit Launcher) | No recursive Gradle builds; fast feedback loop |
| Lock granularity | one file per spec | Fewer merge conflicts |
| Hash precedence | TEST_EDITED over SPEC_CHANGED | Never overwrite human edits silently |
| Hash scope | per-method `testHash` + per-class `fixtureHash` + test identity check | Hand edits to shared fixture code, or a moved test, cannot pass as `IN_SYNC` |
| Pending | declared in the spec; `@TestotterPending` only on generated red tests, excluded from `check` by tag | Pending exists before a test does; red TDD tests never break the build |
| Step references | clause-relative step indexes, not file line numbers | Edits elsewhere in a spec do not invalidate locks or coverage |
| AI isolation | separate configuration + Worker classloader + ArchUnit | D4 enforced structurally |
| First release | verify-only (no AI) | Delivers value early; generation builds on a proven gate |
| SPI packaging | one `testotter-spi` artifact, strict semver, TCK per SPI | One compatibility promise for all extensions |
| Front ends | `TestotterEngine` + `testotter.yaml`; CLI and plugins are wrappers | Build-tool independence (R29) |
| Extension enablement | discovered on the classpath **and** listed in `extensions.enabled` | Nothing runs just because a JAR is present |
| Policy | enforced in the engine at config resolution and per agent call; no core override flag | R30, D12 |

---

## 23. Extension SPIs

All interfaces live in `testotter-spi`. Every extension implements `TestotterExtension`:

```java
public interface TestotterExtension {
    String id();                         // unique, kebab-case, e.g. "my-org-policy"
    String spiRange();                   // semver range of testotter-spi it supports, e.g. "[1.0,2.0)"
    default int order() { return 0; }    // lower runs first within the same SPI
    default void init(ExtensionContext ctx) {}   // settings from testotter.yaml extensions.<id>.settings
}

public record ExtensionContext(String extensionId, Map<String, String> settings,
                               Optional<Path> projectDir) {     // T10.5; empty outside a project (TCK)
    ExtensionContext(String extensionId, Map<String, String> settings); }   // no project directory

public record SpiVersionRange(String lower, boolean lowerInclusive,
                              Optional<String> upper, boolean upperInclusive) {
    public static SpiVersionRange parse(String text);   // "[1.0,2.0)", "(0.9,]", "[1,1]"
    public boolean contains(String version);            // numeric, dot-separated; "1" == "1.0"
}
```

`spiRange()` must parse with `SpiVersionRange.parse`: `[` / `(` lower bound, comma, optional upper bound, `]` / `)`; bounds are dot-separated numbers and the upper bound is not below the lower. The engine uses `contains` for the compatibility check (§24).

### 23.1 `AgentAdapterFactory` — §14 (unchanged contract, now a `TestotterExtension`)

### 23.2 `LanguageAdapter` — §9

### 23.3 `ContextPolicy`

```java
public interface ContextPolicy extends TestotterExtension {
    FileDecision admitFile(Path repoRelativePath, ContextPurpose purpose);   // ALLOW | DENY(reason)
    String transform(String content, ContentOrigin origin);                  // redaction; must be idempotent
    ContextDecision review(GenerationContextView context);                   // ALLOW | BLOCK(reason)
}
```

Chain semantics: files must be admitted by **all** policies; `transform` is applied in order; any `BLOCK` stops the unit. The built-in `default` policy (§10.2) is always first and cannot be disabled. Redaction counts are reported to the audit record.

### 23.4 `GuardrailRule`

```java
public interface GuardrailRule extends TestotterExtension {
    String ruleId();                                   // "G001" … built-in; "X-<org>-NNN" for extensions
    Set<Level> appliesTo();
    List<GuardrailViolation> check(GeneratedFileView file, ClauseView clause, EffectiveSteeringView steering);
}
```

Rules must be deterministic and side-effect free (TCK verifies repeated calls give equal results).

Rule IDs are `G` and three digits for built-in rules and `X-<org>-NNN` (upper-case letters and digits, groups joined by `-`) for extension rules.

Runner (T9.4, `io.github.testotter.core.guardrail`, used by the validation loop, §10.5):

```java
public record GuardrailTarget(ClauseView clause, EffectiveSteeringView steering) {}
public final class GuardrailRunner {
    public static final String RULE_FAILED = "TOE-930";
    public static final String MAX_TIMEOUT_SETTING = "maxTimeoutSeconds";
    public static GuardrailRunner create(List<GuardrailRule> builtIns, List<GuardrailRule> extensions,
                                         int maxTimeoutSeconds);          // generate.maxTimeoutSeconds
    public List<GuardrailViolation> check(GeneratedFileView file, List<GuardrailTarget> targets);
    public static String feedback(List<GuardrailViolation> violations);
}
```

- `create` initialises each built-in rule (`LanguageAdapter.guardrailRules()`) with `ExtensionContext(id, {maxTimeoutSeconds: n})`; extension rules come initialised from the registry (§24.1). Built-ins run first, in their order, then extensions by `order()`, then ID.
- `check` runs, for each target clause in order, every rule whose `appliesTo` contains the clause level. Equal violations are kept once; the result is sorted by line (no line last), then rule ID, then message.
- An extension rule that throws, or returns `null` or a `null` element, stops the unit with `TOE-930` (`guardrail rule <rule ID> of extension <id> failed: <message>`): the agent cannot fix it. A built-in rule that throws is an internal error and propagates.
- `feedback` renders the numbered list for the agent: `<n>. <rule ID> (line <l>): <message>`, without the parentheses when there is no line, each line ending with `\n`.

### 23.5 `SteeringSource`

```java
public interface SteeringSource extends TestotterExtension {
    SteeringLayer layer();                             // PACK (default) | REPO | MODULE
    List<RuleSetDocument> load(SteeringSourceContext ctx);   // markdown + front matter, as in §7.1
}
```

Built-in sources: JAR packs (`testotter-steering/*.md` resources) and directories. A private registry is a custom source. Loaded documents enter resolution (§7.2) at their declared layer, ordered by `order()`.

- `JarSteeringSource(List<Path> jars, int order)` (ID `steering-jar`, layer `PACK`): the `testotter-steering/*.md` entries of each JAR (not subdirectories), JAR by JAR in the given order and by entry name within a JAR; origin `<jar file name>!/<entry>`.
- `DirectorySteeringSource(SteeringLayer layer, Path directory, int order)` (ID `steering-directory`): every `*.md` file under the directory, recursively, ordered by relative path; origin is the project-relative path with `/` separators (absolute when outside the project). A missing directory yields no documents.
- Relative paths are resolved against `SteeringSourceContext.projectDir()`. Content is decoded as UTF-8 (invalid bytes replaced). A file or JAR that cannot be read fails with `TOE-202`.

### 23.6 `ReportSink`

```java
public interface ReportSink extends TestotterExtension {
    Set<ReportKind> accepts();                         // LINT, VERIFY, COVERAGE, GENERATE
    void publish(ReportKind kind, ReportDocument doc); // doc = the same JSON as written to build/testotter/...
}
```

Failures in a sink are logged and do **not** change the outcome of verify/coverage (reporting must not become a second gate). Built-in sinks: file writers for JSON, Cobertura and HTML.

Publishing (T5.5, `io.github.testotter.core.report`):
- **`ReportPublisher(sinks, required, warnings)`.** `publish(kind, document)` calls every sink whose `accepts()` contains the kind, in list order. A sink may throw. The publisher catches a `RuntimeException`, passes `report sink <id> failed for <KIND>: <message>` to `warnings` and continues with the next sink. If the sink's ID is in `required` (from `extensions.<id>.settings.required: true`, §28), it throws `TOE-504` instead.
- **Built-in sinks.** The engine constructs them, like the built-in steering sources; `outputDir` is `build/testotter`.

| Sink | ID | Accepts | Writes |
|------|----|---------|--------|
| `JsonReportSink(outputDir)` | `report-json` | all kinds | `lint/lint.json`, `verify/verify.json`, `coverage/coverage.json`, `generate/report.json` (the document unchanged) |
| `CoberturaReportSink(projectDir, outputDir, clock)` | `report-cobertura` | `COVERAGE` | `coverage/cobertura.xml` from `CoverageJson.read`; `<source>` is the absolute project directory with `/`; `timestamp` from the clock |
| `HtmlReportSink(projectDir, outputDir)` | `report-html` | `COVERAGE` | `coverage/html/` (§11.5); reads each spec source from the project directory; links are relative to the project |

A coverage-only sink given another kind throws `IllegalArgumentException`. I/O failures are `UncheckedIOException`. All of them reach the publisher like any other sink failure.

### 23.7 `CredentialProvider`

```java
public interface CredentialProvider extends TestotterExtension {
    Optional<Credential> resolve(String name);         // e.g. "anthropic.apiKey", "aws.default"
}
```

Chain: providers are asked in `order()`; first non-empty wins. Built-ins: `env` (maps `anthropic.apiKey` → `ANTHROPIC_API_KEY`, configurable, see below), shipped in `testotter-engine`; `aws` (default AWS credential chain), shipped in `testotter-credentials-aws`. Only agent adapters consume credentials, so the chain is discovered over the generation class loader (§25.3), which also sees the engine's built-ins; the deterministic path never loads the AWS SDK (§3.1). `Credential` values are never logged, never part of hashes and never written to audit records.

Engine classes (T6.3, `io.github.testotter.engine.credentials`):
- **`CredentialChain(providers)`** is itself a `CredentialProvider` (ID `credential-chain`): it asks the providers in list order (`ExtensionRegistry.extensions` order) and returns the first non-empty answer. It is the `credentials` of `GenerationEnvironment`.
- **`EnvCredentialProvider`** (ID `env`, `order()` 0) is registered in `META-INF/services`, so it is discovered through the built-in source. A name maps to a variable by splitting camel case and replacing `.` and `-` with `_`, in upper case: `anthropic.apiKey` → `ANTHROPIC_API_KEY`, `aws.default` → `AWS_DEFAULT`, `my-org.serviceToken` → `MY_ORG_SERVICE_TOKEN`. `extensions.env.settings` maps a name to another variable (`anthropic.apiKey: MY_KEY`); a variable name that is not `[A-Za-z_][A-Za-z0-9_]*` fails `init` (`TOE-614`). An unset or blank variable resolves to empty. Tests inject the environment through the constructor.

`aws` provider (T8.5, `io.github.testotter.credentials.aws.AwsCredentialProvider`, ID `aws`, `order()` 100 so an `env` variable wins, registered in `META-INF/services`):
- `aws.default` resolves through the AWS SDK v2 default credential chain, `aws.profile.<name>` through `ProfileCredentialsProvider` for that profile. Every other name, `aws.profile.` without a name, and credentials the SDK cannot find (any `SdkException`, logged at debug level without values) resolve to empty.
- The secret is a JSON object `{"accessKeyId":"…","secretAccessKey":"…","sessionToken":"…"}`; `sessionToken` is present only for temporary credentials. The `bedrock` adapter (§14.1) parses this format; any provider may supply it, e.g. the `env` provider from `AWS_DEFAULT`.
- The SDK credentials providers are kept per profile, so the SDK caches and refreshes temporary credentials; adapters resolve the credential again for every call.
- No AWS SDK class is loaded until the first `resolve` of an `aws.` name, so discovering the provider (§24.1) loads none; a test runs `verify` with the provider on the class path and checks that no `software.amazon.awssdk` class is defined.

### 23.8 `PolicyEnforcer` and `AuditSink` — §28

### 23.9 `GenerationService` (internal boundary, not for third parties)

```java
public interface GenerationService {                   // implemented by testotter-generate
    GenerateResult generate(GenerateRequest request, GenerationEnvironment env);
}
```

The engine only knows this interface; the implementation is loaded from the isolated generation class path (§25.3). `testotter-generate` implements it as `io.github.testotter.generate.DefaultGenerationService` (a `META-INF/services` provider; every request runs a new `Generator`, §10.5–§10.7), so front ends find it with `ServiceLoader.load(GenerationService.class, generationLoader)`.

### 23.10 SPI value types

Records and enums used by the SPIs above that earlier sections do not define. Until `testotter-spi` 1.0 they may still change (§24.6 applies from 1.0). All records reject `null` components and copy their collections; refusals need a non-blank reason.

```java
// io.github.testotter.spi.lang
public interface SymbolLookup { boolean classExists(String fqcn); boolean driverExists(String name); boolean probeExists(String name);
                                boolean fixturesExists(String name); }   // lint lookups (§6)
public record SubjectModel(String canonicalText, String hash, List<Path> files, List<String> types) {}   // files: §10.2
public record SupportIndex(String canonicalText, String hash, List<Path> files, List<String> types) {}
public record FilePlanSettings(List<String> specRoots, Optional<String> integrationPackage) {}      // §9.1
public record TestDiscovery(List<DiscoveredTest> tests, List<DiscoveryProblem> problems) {}   // §9.2
public record DiscoveryProblem(String code, Path file, int line, String message) {}         // e.g. TOL020; line ≥ 1
public record GeneratedFilePlan(Path path, String className) {}
public record GeneratedFile(Path path, String source) {}
public record CompileResult(List<CompileError> errors) { public boolean success(); }   // no errors
public record CompileError(Path file, int line, String message) {}
public record TestRunResult(List<TestOutcome> outcomes) {}
public record TestOutcome(String testId, TestStatus status, Duration duration,
                          Optional<String> failureMessage, Optional<String> stackTrace) {}
public enum TestStatus { PASSED, FAILED, SKIPPED }

// io.github.testotter.spi.agent
public enum AgentKind { MODEL, CLI_AGENT }
public class AgentException extends Exception {}         // checked; message and optional cause
// TransportRetry and RetryableStatusException: §14.1
// Usage.ZERO; negative token counts or cost are rejected

// io.github.testotter.spi.context
public sealed interface FileDecision { record Allow(); record Deny(String reason); }
public sealed interface ContextDecision { record Allow(); record Block(String reason); }
public enum ContextPurpose { SUBJECT, SUPPORT, MANAGED_TEST }
public enum ContentKind { SOURCE_FILE, SPEC, STEERING, PROMPT }
public record ContentOrigin(ContentKind kind, Optional<Path> file) {}
public record GenerationContextView(String specPath, List<ClauseId> clauseIds,
                                    List<Path> files, long contentChars) {}

// io.github.testotter.spi.guardrail
public record GeneratedFileView(Path path, String source, Path plannedPath, Path managedRoot) {}
public record ClauseView(String specPath, Level level, Clause clause, List<Integer> assertedThenSteps,
                         Set<String> allowedTypes) {}
public record EffectiveSteeringView(String renderedMarkdown, String hash, List<SteeringLint> lints) {}
public record SteeringLint(String ruleId, String check, String argument) {}   // §7.1 lint entries
public record GuardrailViolation(String ruleId, String message, Optional<Integer> line) {}

// io.github.testotter.spi.steering
public enum SteeringLayer { PACK, REPO, MODULE }
public record RuleSetDocument(String origin, String content) {}   // origin: resource or file path
public record SteeringSourceContext(Path projectDir) {}

// io.github.testotter.spi.report
public enum ReportKind { LINT, VERIFY, COVERAGE, GENERATE }
public record ReportDocument(String json) {}

// io.github.testotter.spi.credentials
public record Credential(String name, String secret) {}   // toString() never shows the secret

// io.github.testotter.spi.policy
public sealed interface PolicyDecision { record Allow(); record Deny(String reason); }
public record EffectiveConfigView(Map<String, String> values) { public Optional<String> get(String key);
                                                                 public List<String> list(String key); }   // §26.3
public record AgentCallView(String operation, String adapterId, String modelId,
                            Map<String, String> settings, List<String> contextFiles, long promptChars) {}

// io.github.testotter.spi.generate
public record GenerateRequest(List<String> specs, List<ClauseId> clauses,
                              boolean force, boolean tdd, boolean strict, boolean dryRun,
                              boolean debugPrompts) {}                 // §10.7
public record GenerateResult(List<ClauseResult> clauses, Usage usage, ReportDocument report) {}   // report.json
public record ClauseResult(String specPath, ClauseId clause, ClauseStatus status, Optional<String> detail) {}
public enum ClauseStatus { ACCEPTED, AMBIGUOUS, FAILED, SKIPPED, BLOCKED_BY_POLICY }
public record GenerationEnvironment(ProjectLayout layout, EffectiveConfigView config,
        LanguageAdapter language, List<AgentAdapterFactory> agents, CredentialProvider credentials,
        List<ContextPolicy> contextPolicies, List<GuardrailRule> guardrails,   // extensions only
        List<SteeringSource> steeringSources, AgentCallGate gate, Clock clock,
        Path outputDir, String testotterVersion, Consumer<String> warnings) {}   // outputDir: build/testotter
public interface AgentCallGate {                     // implemented by the engine (§28.3)
    void check(AgentCallView call, List<String> clauseIds, int redactions);   // TOE-401 after a denied record
    void record(AgentCallView call, List<String> clauseIds, int redactions,
                String modelId, Usage usage, AgentCallOutcome outcome); }
public enum AgentCallOutcome { ACCEPTED, RETRY, AMBIGUOUS, FAILED }          // auditName(): lower case
```

- `SubjectModel.files` and `SupportIndex.files`: the source files the canonical text was read from, relative to the project directory, in reading order without duplicates (unit: the subject's file; integration: the driver's file, then each probe's; support: every file that contributes an entry). The context builder admits each of them through the `ContextPolicy` chain (§10.2, §23.3).
- `GeneratedFileView`: every path is relative to the project directory. `path` is the file the agent output targets, `plannedPath` the planned file (`managedRoot` resolved with `planFile(spec).path()`, §9.1), `managedRoot` the managed test source root of the spec's level (G001, §10.4).
- `ClauseView.allowedTypes`: the fully qualified names of the production and support types a generated test may reference: the subject, or the driver, probes and fixtures, the types of the support index, and the types their texts refer to (`types`, G010, §10.4, §10.5).
- `SubjectModel.types` and `SupportIndex.types`: the fully qualified names of the types the canonical text refers to, sorted, without duplicates, without JDK and test library types and without the types the text declares (Java: §9.4).
- `FilePlanSettings`: the spec roots (`specs`) and `generate.integrationPackage`, from which `planFile` derives default class names (§9.1).

Every decision type has static factories: `FileDecision.allow()` / `deny(reason)`, `ContextDecision.allow()` / `block(reason)`, `PolicyDecision.allow()` / `deny(reason)`.

`testotter-spi` depends on `testotter-model` only; the `verifySpiDependencies` task in `check` fails the build if any other dependency is added.

---

## 24. Extension Discovery, Enablement and Versioning

1. **Discovery:** `ServiceLoader` over the extension class path (CLI: `lib/` and `--extensions-dir`; Gradle: `testotterExtensions` / `testotterGenerator`).
2. **Enablement:** built-in extensions are enabled by default; any other extension runs only if its `id` is listed in `extensions.enabled`. An enabled ID that is not found → configuration error.
3. **Compatibility:** the engine compares each extension's `spiRange()` with its own `testotter-spi` version; incompatible → configuration error naming the extension and both versions.
4. **Settings:** `extensions.<id>.settings` (map) is passed to `init`.
5. **Disabling built-ins:** `extensions.disabled` may switch off built-in agent adapters and sinks (e.g. a private distribution removing `anthropic`). The built-in `default` context policy and built-in guardrails cannot be disabled; the guardrails come from `LanguageAdapter.guardrailRules()`, not from the registry (§10.4).
6. **Versioning policy:** `testotter-spi` follows strict semver from 1.0. Additions are minor (default methods only); removals or signature changes are major and are preceded by one minor release with `@Deprecated(forRemoval = true)`.

### 24.1 `ExtensionRegistry` (`io.github.testotter.engine.extension`)

```java
public record ExtensionSource(ClassLoader loader, boolean builtIn) {
    static ExtensionSource builtIn(ClassLoader loader); static ExtensionSource external(ClassLoader loader); }
public record ExtensionSetup(String spiVersion, List<TestotterExtension> builtIns,
                             Set<String> mandatory, List<ExtensionSource> sources) {}
public final class ExtensionRegistry {
    public static final List<Class<? extends TestotterExtension>> SPIS;   // the nine SPIs of §23
    public static ExtensionRegistry load(TestotterConfig.Extensions config, ExtensionSetup setup);
    public <T extends TestotterExtension> List<T> extensions(Class<T> spi);
}
```

- **Built-in or not.** An extension is built in if the engine constructs it (`builtIns`, such as the report sinks of §23.6) or it is found through a built-in source. Built-in sources hold the distribution's own class path: in Gradle the plugin class path and `testotterGenerator`, in the CLI `lib/`. User extensions come from external sources: `testotterExtensions` and `--extensions-dir`. `mandatory` lists the IDs that cannot be disabled: the `default` context policy. The language adapter's guardrail rules are not discovered by the registry, so they cannot be disabled either (§10.4).
- **Discovery.** For every SPI in `SPIS`, `builtIns` first, then `ServiceLoader` over every source in order. A provider class found more than once, for example through a parent and a child class loader, is taken once, from the first place. Discovery creates every provider to read its `id()`. Extensions that do not run are never checked or initialised.
- **Selection.** An extension runs if its ID is not in `extensions.disabled`, and it is built in or listed in `extensions.enabled`. An extension implementing several SPIs appears under each of them.
- **Checks**, in this order, each a `TestotterException`:
  - `TOE-611`: an ID that is both enabled and disabled (`extension <id> is both enabled and disabled`), a disabled mandatory ID (`built-in extension <id> cannot be disabled`), an enabled ID not discovered (`enabled extension <id> is not on the extension class path`). Disabling an ID that is not present is allowed, so one configuration fits several distributions.
  - `TOE-612`: two running extensions of one SPI with the same ID (`two <SPI> extensions have the ID <id>: <class> and <class>`).
  - `TOE-613`: a running extension whose `spiRange()` does not parse or does not contain `spiVersion` (`extension <id> supports testotter-spi <range>, but this is testotter-spi <version>`).
  - `TOE-614`: a provider that `ServiceLoader` cannot create (`cannot load <SPI> extensions: …`), or an `init` that throws (`extension <id> failed to initialise: …`).
- **Initialisation.** Each running extension is initialised once, in `order()` then ID order, with `ExtensionContext(id, extensions.<id>.settings, projectDir)` (settings empty when not set). `ExtensionSetup.projectDir` is the engine's project directory (`EngineEnvironment.projectDir`), so an extension resolves relative paths of its settings against the project, not the working directory of the JVM (T10.5); a setup without one (tests) passes none.
- **Order.** `extensions(spi)` returns the running extensions of that SPI by `order()`, then ID.

---

## 25. Engine API (`testotter-engine`)

### 25.1 Interface

```java
public final class TestotterEngine implements AutoCloseable {
    public static TestotterEngine create(TestotterConfig config, EngineEnvironment env);   // env: project dir, layout, extension class loaders, clock, logger

    public LintResult        lint(LintOptions options);
    public VerifyResult      verify(VerifyOptions options);
    public CoverageResult    coverage(CoverageOptions options);
    public BaselineResult    baseline(BaselineOptions options);
    public LockResult        lock(LockOptions options);                 // manual lock (0.1 workflow)
    public GenerateResult    generate(GenerateOptions options);         // requires env.generationService()
    public ImpactResult      impact(ImpactOptions options);
    public EffectiveConfig   effectiveConfig();
}
```

Results are immutable records with a `boolean failed()` and the same JSON documents that are written to `build/testotter/...`. Front ends decide how to fail (Gradle exception, CLI exit code).

Types (T6.4, package `io.github.testotter.engine`; `generate` with T9.8):

```java
public record EngineEnvironment(Path projectDir, Optional<ProjectLayout> layout, List<Path> compileClasspath,
        List<Path> testRuntimeClasspath, Path outputDir, List<ExtensionSource> extensionSources, Clock clock,
        Consumer<String> warnings, String user, Optional<GenerationService> generationService) {
    EngineEnvironment(Path projectDir, Optional<ProjectLayout> layout, List<Path> compileClasspath, Path outputDir,
        List<ExtensionSource> extensionSources, Clock clock, Consumer<String> warnings, String user);   // no runtime class path, no service
    static EngineEnvironment of(Path projectDir, List<ExtensionSource> sources);   // layout from config, build/testotter, UTC clock, OS user
    EngineEnvironment withLayout(ProjectLayout l); withClock(Clock c); withWarnings(Consumer<String> w);
    EngineEnvironment withTestRuntimeClasspath(List<Path> c); withGenerationService(GenerationService s); }
public record LintOptions(boolean fix) {}            public record LintResult(List<LintFinding> findings, List<String> fixedSpecs, String json) {}
public record VerifyOptions() {}                     public record VerifyResult(VerifyReport report, List<String> invalidSpecs, String json) {}
public record CoverageOptions(List<Path> resultDirectories) {}
public record CoverageResult(CoverageReport report, List<ThresholdBreach> breaches, String json) {}
public record BaselineOptions() {}                   public record BaselineResult(Baseline baseline, String file, List<String> added, List<String> removed) {}
public record LockOptions(String spec, Optional<ClauseId> clause) {}
public record LockResult(String spec, List<ClauseId> locked, List<LockRefusal> refused) {}
public record LockRefusal(ClauseId clause, String reason) {}
public record ImpactOptions() {}                     public record ImpactResult(List<ImpactEntry> clauses) {}
public record GenerateOptions(List<String> specs, List<ClauseId> clauses, boolean force, boolean tdd,
        boolean strict, boolean dryRun, boolean debugPrompts) {}       // specs project-relative with /
public record GenerateResult(List<ClauseResult> clauses, Usage usage, boolean strict, String json) {   // json: report.json
    long count(ClauseStatus status); }
public record ImpactEntry(String spec, ClauseId clause, List<ImpactCause> causes) {}
public enum ImpactCause { STEERING, SUBJECT, SUPPORT, TEMPLATE, PENDING }
public final class TestotterVersion { static String current(); static String spi(); }   // spi(): major.minor of the build version
```

`failed()`: lint — a finding with severity error; verify — a failing verdict or a spec that cannot be parsed (`invalidSpecs`, reported by lint; §17); coverage — a breached threshold (the engine returns breaches instead of throwing `TOE-502`); lock — a refused clause; generate — with `strict`, a clause that is `AMBIGUOUS`, `FAILED` or `BLOCKED_BY_POLICY`, or `SKIPPED` with a detail that starts with `budget` (§10.5); baseline and impact — never. The JSON of baseline, lock, impact and config results is defined with the CLI (T6.5).

### 25.2 Engine responsibilities
- Load and validate configuration (§26); discover and initialise extensions (§24).
- Build `ProjectLayout` from the environment (front ends supply source directories and class paths).
- Run operations from `testotter-core`; route results through `ReportSink`s.
- Wrap every agent call with policy and audit (§28).

Behaviour (T6.4):
- **Creation.** `create` loads the registry (§24.1) with `spiVersion = TestotterVersion.spi()`, mandatory IDs `{default}` (the language adapter's guardrail rules are not registry extensions, §10.4) and the built-ins it constructs: `report-json`, `report-cobertura` (if `coverage.cobertura`), `report-html` (if `coverage.html`), all with `outputDir`, and `audit-file`. The `env` credential provider comes from the built-in source (§23.7). The language adapter is the running `LanguageAdapter` whose ID is `language`; none is `TOE-701`. The layout is `env.layout()`, or else `layout` of the configuration resolved against the project, with `compileClasspath` and `testRuntimeClasspath` from the environment and the default `outputDir` (`build/testotter/generate/classes`).
- **Policy.** Every operation first calls `PolicyChain.checkConfig(<operation>, effective().view())` with the operation `lint`, `verify`, `coverage`, `baseline`, `lock`, `impact`, `generate` or `config` (§28.3); the audit context uses the environment's clock and user, `TestotterVersion.current()`, and the project directory name as project ID.
- **Project snapshot.** Each operation reads the project when it runs, as a `ProjectSnapshot` (`io.github.testotter.core.project`, shared with generation, §10.5): specs under `<root>/**/*.md` for every `specs` root, steering (a `JarSteeringSource` over `steering.packs`, a `REPO` `DirectorySteeringSource` per `steering.dirs` entry in list order, then the `SteeringSource` extensions), discovery and hashes from the language adapter, lock files, and the current `clauseHash` and `inputsHash` components of every clause (§8; manual entries use the empty template ID, `pendingFlag` honours `verify.pending.enabled`). Read errors of the spec tree are `TOE-703`.
- **Reports.** `lint`, `verify` and `coverage` publish `LINT`, `VERIFY` and `COVERAGE` through `ReportPublisher(reportSinks, extensions.required(), warnings)` (§23.6).
- **lint.** With `fix`, the auto-fixes are written (`LintFixer.fix`), then the specs are parsed and linted again; the result holds the findings after fixing and the fixed spec paths. A spec that cannot be written is `TOE-703`.
- **verify.** `Verifier.verify` on the snapshot with the baseline of `verify.orphans.baseline`, `verify.orphans.exclude` and `verify.pending.enabled`, then `VerifyReport.judge` with the policy of §12.3 (`inputsChanged: fail`, `orphans.failOnNew: false`) and the environment's clock.
- **coverage.** Verifies the snapshot again (nothing is published for `VERIFY`), reads the test reports of `resultDirectories` (relative to the project; a missing directory is the warning `no test reports in <dir>`), and computes coverage with `testFiles` from discovery. `strongTests` stays empty, so no clause reaches L3 yet: G006 and G009 exist (T9.4), but G009 needs the `assertedThenSteps` of each test, which the engine does not read yet (a follow-up task).
- **baseline.** `BaselineService(clock).create(discovered tests)` is written to `verify.orphans.baseline`; `added` and `removed` compare with the previous file.
- **lock.** The target is the spec (every clause) or one clause; an unknown spec or clause, or a spec that cannot be parsed, is `TOE-702`. A clause is refused unless exactly one managed test of the spec's test class claims it: `no managed test claims the clause`, `several managed tests claim the clause: <ids>`, `test <id> is not in the spec's test class <class>`, and, for a `RENAME_PENDING` clause, the test of the old ID's lock entry must still exist (`the test of the renamed clause <old> is gone`). Renamed clauses are migrated (§12.5): after the refusal check the adapter rewrites their tests, the project is read again, and the old entry moves to the new ID. Locking is all or nothing: if any target is refused, nothing is written. Otherwise each other target gets a new entry: current `clauseHash`, `inputsHash` with the empty template ID, the test and its `testHash`, `assertedThenSteps` = every `Then` step index of the clause (the author vouches for the whole clause), `previousIds` kept from the old entry, and provenance `agent = "manual"`, empty `model` and `templateId`, the current steering, subject and support hashes, `contextBodies = false`, `generatedAt` = the clock truncated to seconds, the Testotter version. Other entries stay unchanged; `testClass` is the lock's or the test's top-level class, `fixtureHash` that class's current hash.
- **generate** (T9.8). After the policy check, no `env.generationService()` is `TOE-905`. Before any agent call, the project is read and every spec that parses is planned with `LanguageAdapter.planFile` and `FilePlanSettings(specs, generate.integrationPackage)` (a spec without a class name is `TOE-303`, §9.1); two specs with the same class are `TOE-906` (`specs <a> and <b> both generate the test class <class>`, in spec order), and two clauses of a spec with the same `testMethodNames` entry are `TOE-909` (`clauses <a> and <b> of <spec> both give the test method name <name>`, T10.10). The service then runs `GenerateRequest(options…)` with `GenerationEnvironment(layout, effective().view(), language adapter, the running AgentAdapterFactory, ContextPolicy and GuardrailRule extensions, CredentialChain over the CredentialProvider extensions, the steering sources, gate, clock, outputDir, TestotterVersion.current(), warnings)`. The gate is `AgentGate` (§28.3), with the audit context of the policy chain. `report.json` of the result is published as `GENERATE` (`build/testotter/generate/report.json` through `report-json`). Errors of the service, such as `TOE-401` for a denied call, pass through; nothing is published then.
- **impact.** For every `INPUTS_CHANGED` clause, the causes are the stored provenance components that differ from the current ones: steering, subject, support, and the template ID for generated entries. When none differs, the cause is `PENDING` (the pending flag is not stored).

### 25.3 Generation isolation
- `EngineEnvironment.generationService()` is empty by default. Front ends create it **only** for generation operations, from a child class loader over the generation class path (`testotterGenerator` in Gradle, `lib/generate/` in the CLI). In Gradle the worker JVM takes the place of the child loader: its single class loader holds the plugin and `testotterGenerator` (§16.5). The generation loader is also a built-in extension source, so the agent adapters and credential providers on it are discovered (§24.1). The front end that creates the loader closes it after the operation; `TestotterEngine.close()` holds no resources.
- Deterministic operations never touch that class loader. An ArchUnit rule forbids `testotter-engine` from referencing `io.github.testotter.generate..` classes.

---

## 26. Configuration (`testotter.yaml`)

### 26.1 Schema (format version 1)

```yaml
testotter: 1                          # required
specs: [specs]                    # roots; default [specs]
language: java
layout:                           # optional; front ends usually supply this
  mainSources: [src/main/java]
  supportSources: [src/testotterSupport/java]
  managedTests: { unit: src/testotterTest/java, integration: src/testotterIntegrationTest/java }
  handWrittenTests: [src/test/java]
steering:
  packs: []                       # artifact coordinates (Gradle) or JAR paths (CLI)
  dirs: [testotter/steering]
agent:
  generate: { adapter: anthropic, settings: { model: "…" } }
  review:   { adapter: claude-code }
  budget:   { maxCostUsd: 5, maxTokens: 2000000, maxClauses: 200 }
  maxAttempts: 3
generate:
  contextAllowlist: ["src/main/java/**", "src/testotterSupport/java/**"]
  redact: []
  runIntegration: false
  maxTimeoutSeconds: 30
  integrationPackage: org.acme.integ  # no default; package of integration test classes without testClass (§9.1)
verify:
  inputsChanged: warn             # warn | fail
  orphans: { baseline: testotter/baseline.json, failOnNew: true, exclude: [] }
  pending: { enabled: false }
coverage: { minPassing: 0.0, minStrong: 0.0, cobertura: true, html: true }
extensions:
  enabled: []
  disabled: []
  <extension-id>: { settings: {} }
```

### 26.2 Resolution order
1. Built-in defaults.
2. `testotter.yaml` at the project root (or `--config` / `configFile`).
3. Front-end overrides (Gradle DSL, CLI options).
4. `PolicyEnforcer.checkConfig` on the effective result (§28) — may reject, never silently change.

`testotter config` (CLI) and `testotterConfig` (Gradle) print the effective configuration with the source of each value.

### 26.3 Loading (`io.github.testotter.engine.config`)

```java
public final class ConfigLoader {
    public static final String DEFAULT_FILE = "testotter.yaml";
    public static TestotterConfig load(Path projectDir, Optional<Path> configFile, ConfigOverrides overrides);
    public static TestotterConfig parse(String yaml, String file, ConfigOverrides overrides);
}
public record ConfigOverrides(String frontEnd, Map<String, Object> values) { static ConfigOverrides none(String frontEnd); }
public record ConfigSource(Kind kind, String location) { enum Kind { DEFAULT, FILE, OVERRIDE } }
public record ConfigValue(Object value, ConfigSource source) { String text(); }
public record EffectiveConfig(Map<String, ConfigValue> values) {   // copied in key order
    Optional<ConfigValue> get(String key); String render(); EffectiveConfigView view(); }
public record TestotterConfig(List<String> specs, String language, Layout layout, Steering steering,
        Agent agent, Generate generate, Verify verify, Coverage coverage, Extensions extensions,
        EffectiveConfig effective) { static TestotterConfig from(EffectiveConfig effective); }
```

- **Keys.** Every value has a dotted key, such as `agent.budget.maxTokens`. The mappings `layout`, `layout.managedTests`, `steering`, `agent`, `agent.generate`, `agent.review`, `agent.budget`, `generate`, `verify`, `verify.orphans`, `verify.pending`, `coverage`, `extensions` and `extensions.<id>` only hold keys. An extension ID is kebab-case (`[a-z][a-z0-9]*(-[a-z0-9]+)*`), other than `enabled` and `disabled`.
- **Types.** Lists hold scalars and are stored as text. `settings` maps (`agent.*.settings`, `extensions.<id>.settings`) map names to scalars and are stored as text. Integers (`maxTokens`, `maxClauses`, `maxAttempts`, `maxTimeoutSeconds`) are whole numbers of at least 1. `maxCostUsd` is a number of at least 0. `minPassing` and `minStrong` are numbers from 0 to 1. Booleans are `true` or `false`. `verify.inputsChanged` is `warn` or `fail`. `generate.integrationPackage` is a package name, dot-separated identifiers of letters, digits, `_` and `$` (`org.acme.integ`); it has no default, and the Java adapter also rejects keywords (`TOE-303`, §9.1). `agent.generate.adapter` and `agent.review.adapter` have no default; without them no agent is configured. A YAML scalar must have the matching YAML type: `maxTokens: "5"` is wrong.
- **File.** `load` reads `configFile` (relative to the project root, or absolute) or else `testotter.yaml` at the project root. Without `configFile` the file may be missing, and the defaults apply. A file that cannot be read, including a missing `configFile`, is `TOE-603`. The file is read as UTF-8 and accepts `\n`, `\r\n` and `\r`.
- **Validation.** The reader reports every problem at once as `TOE-601`, one `<file>:<line>: <message>` line each, where `<file>` is project-relative with `/` (or the path as given outside the project). Problems: invalid YAML, a document that is not a mapping, a missing `testotter` key, a format version other than 1, an unknown key, a duplicate key, a non-scalar key, a value of the wrong type or range, and a mapping key whose value is not a mapping.
- **Overrides.** `ConfigOverrides.values` replace whole keys. A list key takes a `List`, a settings key takes a `Map` (elements and entries become text). Every other key takes its text or a matching number or boolean, checked like the file. Every invalid override (unknown key, the `testotter` key, wrong type or range) is listed in one `TOE-602`, `<key>: <message>` per line.
- **Sources.** A default has the location `default`, a file value `<file>:<line>` of its key, an override the front end, such as `gradle` or `cli`.
- **`render()`** prints one `key = value  # source` line per key, in key order, each ending with `\n`. Lists print as `[a, b]`, settings as `{name: value}`. This is the output of `testotter config` and `testotterConfig`.
- **`view()`** flattens the configuration for `PolicyEnforcer.checkConfig` (§28) and the generation pipeline: lists are comma-separated, with `\` and `,` inside an element escaped as `\\` and `\,`, and every setting becomes its own `<key>.<name>` entry, such as `extensions.my-org-policy.settings.required`. `EffectiveConfigView.list(key)` (§23.10) splits such a value back into its elements, so a `generate.redact` pattern like `\d{3,5}` survives the view.
- **`Extensions.required()`** returns the IDs whose `extensions.<id>.settings.required` is `true`: the report and audit sinks whose failure stops the operation (§23.6, §28.2).

---

## 27. CLI (`testotter-cli`)

| Command | Engine operation | Exit codes |
|---------|------------------|------------|
| `testotter lint [--fix]` | lint | 0 ok · 1 findings with errors · 2 configuration error |
| `testotter verify` | verify | 0 ok · 1 failing states · 2 configuration error |
| `testotter coverage --results <dir>…` | coverage | 0 ok · 1 below threshold · 2 configuration error |
| `testotter baseline` | baseline | 0 · 2 |
| `testotter lock --spec <path> [--clause <id>]` | lock | 0 · 1 · 2 |
| `testotter generate [--spec <path>]… [--clause <id>]… [--force] [--tdd] [--strict] [--dry-run] [--debug-prompts] [--runtime-classpath <path>]` | generate | 0 ok · 1 strict failures · 2 configuration error · 3 blocked by policy |
| `testotter impact` | impact | 0 · 2 |
| `testotter config` | effectiveConfig | 0 · 2 |

Common options: `--project-dir`, `--config`, `--extensions-dir`, `--classpath` (compile class path for subject/support resolution), `--format text|json`.

### 27.1 Options and exit codes

- The common options belong to every command and follow its name (`testotter verify --project-dir app`). `--format` accepts `text` and `json` in any case. `--help` and `--version` work on `testotter` and on every command.
- Paths: every relative path option (`--project-dir`, `--config`, `--extensions-dir`, `--classpath` entries, `--results`, `lock --spec`) is relative to the working directory, and the platform separator (`\` on Windows) is accepted. `--project-dir` defaults to the working directory and must be a directory. `--config` (default `testotter.yaml` in the project, optional) and `--spec` must lie inside the project; the CLI passes them to the engine project-relative with `/`. Every `--extensions-dir` and `--results` must be a directory; each `--extensions-dir` is an external extension source over its `*.jar` files, in file-name order. `--classpath` is split at the platform path separator (`:`, `;` on Windows); empty entries are skipped and entries that do not exist are kept, like `java -cp`. A violated rule is a usage error (exit `2`, message and usage).
- The CLI's own class path (`lib/`) is the built-in extension source. Only `generate` opens the generation class path (T9.8, §25.3): a `URLClassLoader` over the `*.jar` files of `lib/generate/` in file-name order, whose parent is the CLI's class loader. The directory is `generate` next to the JAR (or class directory) of the CLI classes, unless the system property `testotter.generationClassPath` names another. It is a second built-in extension source, before the `--extensions-dir` sources, and its first `GenerationService` (`ServiceLoader`) is the engine's generation service. A missing directory or no service is `TOE-905`. The loader is closed with the engine. `generate` takes `--spec` (inside the project, like `lock --spec`) and `--clause` (an invalid ID is a usage error) any number of times; `--runtime-classpath` is the runtime class path of the generated tests, split like `--classpath`, which is its default. The engine runs with the system clock, the `user.name` property as the audit user and `build/testotter` in the project as output directory; engine warnings go to standard error as `warning: <message>`.
- Exit codes, for every command, in addition to the table above:

| Code | Meaning |
|------|---------|
| `0` | the result did not fail |
| `1` | the result failed (`failed()` of §25.1) |
| `2` | usage error (picocli prints the message and the usage) or any `TestotterException` but `TOE-401` |
| `3` | blocked by policy: any `TOE-401`, on every command (generation-only in the table above) |
| `4` | internal error: any other exception |

- A `TestotterException` prints `error: <message> [<code>]` and `hint: <hint>` to standard error; an internal error prints `internal error: ` and the stack trace with its causes.
- All output, including picocli's help and usage text, uses `\n` line breaks and UTF-8 on every OS.

### 27.2 Output

Text output (default) ends every line with `\n`:

| Command | Text |
|---------|------|
| `lint` | `<path>:<line>: <error\|warn> <ruleId> <message>` per finding, `fixed <path>` per fixed spec, then `Testotter lint: no findings` or `Testotter lint: <e> error(s), <w> warning(s)` |
| `verify` | the console report of §12.5 with the fix commands `testotter generate`, `testotter lock`, `testotter adopt`, `testotter baseline`, then `  invalid specification <path>; testotter lint shows the errors` per spec that cannot be parsed |
| `coverage` | `Testotter coverage: <n> clause(s), L0 <n>, L1 <n>, L2 <n>, L3 <n>`, `  passing <r>, strong <r>` and `  below threshold <key>: <ratio> < <minimum>` per breach; ratios with two decimals |
| `baseline` | `Testotter baseline: <file> has <n> test(s), <a> added, <r> removed` |
| `lock` | `locked <clause>` and `refused <clause>: <reason>` per clause, then `Testotter lock: <spec>, <n> locked, <m> refused` |
| `generate` | `<STATUS> <spec> <clause>` per clause, with `: <detail>` if it has one (status as in `ClauseStatus`, in the order of `report.json`), then `Testotter generate: <a> accepted, <m> ambiguous, <f> failed, <s> skipped, <b> blocked; <tokens> tokens, $<cost>` (input plus output tokens, the cost as a plain decimal) |
| `impact` | `<spec> <clause>: <cause>, …` per clause (causes in lower case), then `Testotter impact: <n> clause(s)` |
| `config` | `EffectiveConfig.render()` (§26.3) |

With `--format json`, `lint`, `verify`, `coverage` and `generate` print the result's JSON, which is the document the engine writes (`lint.json`, `verify.json`, `coverage.json`, `generate/report.json`, §10.7). The other commands print a document of their own, pretty-printed like the reports (two-space indent, `\n`, trailing line break), with `"format": 1` first:

| Command | JSON |
|---------|------|
| `baseline` | `{"format", "file", "tests": [..], "added": [..], "removed": [..]}` |
| `lock` | `{"format", "spec", "failed", "locked": [clause IDs], "refused": [{"clause", "reason"}]}` |
| `impact` | `{"format", "clauses": [{"spec", "clause", "causes": ["steering", "subject", "support", "template", "pending"]}]}` |
| `config` | `{"format", "values": [{"key", "value", "source"}]}` in key order; `value` is the text of `render()` |

Distribution layout:

```
testotter-<version>/
├── bin/testotter, bin/testotter.bat
├── lib/              # engine + deterministic dependencies
└── lib/generate/     # testotter-generate + reference agent adapters + testotter-credentials-aws (loaded only by `testotter generate`)
```

`lib/generate/` holds the runtime class path of `testotter-generate`, `testotter-agent-scripted`, `-anthropic`, `-bedrock`, `-claude-code` and `testotter-credentials-aws` without the JARs that are already in `lib/`. The start scripts put only `lib/` on the class path.

Integrations with other build systems call the CLI (or embed `testotter-engine`) and pass layout and class paths explicitly.

---

## 28. Policy and Audit

### 28.1 `PolicyEnforcer`

```java
public interface PolicyEnforcer extends TestotterExtension {
    PolicyDecision checkConfig(EffectiveConfigView config);             // ALLOW | DENY(reason)
    PolicyDecision checkAgentCall(AgentCallView call);                  // adapter id, model, settings, context file list, size
}
```

- Enforcement points: after configuration resolution (all operations) and immediately before every agent call.
- All enabled enforcers must allow; the first denial stops the operation (`TOE-401 PolicyDenied`, CLI exit 3) and is written to the audit log.
- The core ships no enforcer that allows overrides; a denial can only be resolved by changing configuration or the policy extension.

### 28.2 `AuditSink`

```java
public interface AuditSink extends TestotterExtension {
    void record(AuditRecord record);
}

public record AuditRecord(
    Instant timestamp, String testotterVersion, String operation,      // generate | review | import; for a checkConfig denial the engine operation
    String user,                                                    // from EngineEnvironment (OS user or CI identity)
    String projectId, List<String> clauseIds,
    String adapterId, String modelId,
    List<String> contextFiles, int redactions,
    long inputTokens, long outputTokens, BigDecimal costUsd,
    String outcome,                                                 // accepted | retry | ambiguous | failed | denied
    Optional<String> denialReason) {}
```

- Prompt and response bodies are **not** in the record (they may contain code); a sink that needs them must be explicitly configured with `includeBodies: true` and is subject to the same context policies.
- Built-in `audit-file` sink: JSON lines at `build/testotter/audit/audit.jsonl`, enabled by default.
- Sink failures: by default logged; `extensions.<id>.settings.required: true` makes a failing sink stop the operation (`TOE-402`; for environments where unaudited calls are not acceptable).

### 28.3 Engine plumbing (T6.3)

```java
// io.github.testotter.engine.audit
public record AuditContext(Clock clock, String testotterVersion, String user, String projectId) {}
public final class AuditLog { AuditLog(List<AuditSink> sinks, Set<String> required, Consumer<String> warnings); void record(AuditRecord r); }
public final class FileAuditSink implements AuditSink { FileAuditSink(Path outputDir); }   // ID audit-file
// io.github.testotter.engine.policy
public final class PolicyChain {
    PolicyChain(List<PolicyEnforcer> enforcers, AuditLog audit, AuditContext context);
    void checkConfig(String operation, EffectiveConfigView config);
    void checkAgentCall(AgentCallView call, List<String> clauseIds, int redactions);
}
public final class AgentGate implements AgentCallGate {                // T9.8
    AgentGate(PolicyChain policies, AuditLog audit, AuditContext context);
}
```

- **`AgentGate`** is the engine's `AgentCallGate` (§23.10): `check` is `PolicyChain.checkAgentCall`; `record` writes an `AuditRecord` with the context's clock, version, user and project, the call's operation, adapter and context files, the given clauses, redactions, model and usage, `outcome.auditName()` and no denial reason.

- **`AuditLog`** passes each record to every sink in list order. A sink that throws a `RuntimeException` is reported to `warnings` as `audit sink <id> failed: <message>` and the next sink runs. If its ID is in `required` (`TestotterConfig.Extensions.required()`, the IDs with `settings.required: true`), `TOE-402` is thrown instead and the later sinks do not run.
- **`PolicyChain`** asks the enforcers in list order and stops at the first `Deny`. It records a `denied` record with the reason, then throws `TOE-401`: `policy <id> denied the configuration for <operation>: <reason>` or `policy <id> denied the <operation> call to <adapter> model <model>: <reason>`. If recording the denial fails with `TOE-402`, that exception is added as suppressed to the `TOE-401`. A `checkConfig` denial is recorded with the engine operation (such as `verify`), `agent.generate.adapter` and `agent.generate.settings.model` (empty when not set), no clauses, no context files, no redactions and zero usage. A `checkAgentCall` denial uses the call's operation, adapter, model and context files, and the given clauses and redactions. Allowed checks are not recorded; the record after an allowed call is written by the caller, through `AgentCallGate.record` (§23.10, §10.5).
- **`FileAuditSink`** appends one line per record to `<outputDir>/audit/audit.jsonl` (UTF-8, `\n`, created with its directories). Each line is one compact JSON object with the `AuditRecord` components in order; `timestamp` is ISO-8601 UTC, `costUsd` a plain decimal number, and `denialReason` is present only for denials. The sink never reads context files and writes no prompt or response bodies.

---

## 29. Compatibility Kit (`testotter-tck`)

One abstract JUnit Jupiter test class per extension SPI (compiled against `junit-jupiter-api` 5.10.x, so extensions on JUnit 5.10+ or 6.x can run it); an extension project extends it and implements `extension()`, which returns a new instance of the extension under test. `GenerationService` is internal (§23.9) and has no contract.

Every contract extends `ExtensionContract<T extends TestotterExtension>`, which checks, for every SPI: `id()` is kebab-case (`^[a-z][a-z0-9]*(-[a-z0-9]+)*$`); `spiRange()` parses with `SpiVersionRange.parse` (§23); `init` accepts an `ExtensionContext` with empty settings. The SPI-specific checks below are added with the first built-in implementation of each SPI.

| Contract | Checks |
|----------|--------|
| `AgentAdapterContract` | returns usage; honours timeout; closes resources; never logs credentials (hooks and checks in §14.2) |
| `LanguageAdapterContract` | discovery on the shared fixture project; `testHash` and `fixtureHash` stability (formatting-only edits keep them, token edits change them); renaming the clause of the first managed fixture test that claims one (`renameClause`, §12.5) makes it claim the new ID and changes only its `testHash`; every rule of `guardrailRules()` gives equal results on repeated checks of `GuardrailSample.defaults()`, also on new rule instances. The implementing test provides the fixture: `fixtureProject(dir)` copies it and returns its layout, `fixtureTestIds()`, and three lists of `SourceEdit(file, target, replacement, testId)`: `formattingEdits()` (no hash changes), `testEdits()` (only `testId`'s `testHash` changes) and `fixtureEdits()` (only the file's `fixtureHash` changes). Each edit is applied to a fresh copy, and its target must occur exactly once |
| `ContextPolicyContract` | `transform` idempotent; never widens an earlier denial; handles empty and binary content. Details (T9.2): every `admitFile` decision over `samplePaths()` × every `ContextPurpose` is the same when asked again, on the same and on a new instance; `transform` of each of `sampleContents()`, the empty string and a binary text (all 256 byte values as ISO-8859-1) is non-null and unchanged by a second pass, for every `ContentKind`; `review` answers an empty and a populated view. Both sample lists can be overridden |
| `GuardrailRuleContract` | `ruleId()` is `G` and three digits or `X-<org>-NNN` (§23.4); `appliesTo()` is non-empty; repeated checks, on the same and a new instance, give equal results; violations are not `null`, carry the rule's ID, a non-blank message and a line ≥ 1 if any; no file system or network access, checked two ways without a security manager or agent: statically, the classes that the rule class and the classes of its package it reaches refer to (constant-pool `CONSTANT_Class` entries) include no file, channel, network, ZIP/JAR or process API (`java.io.File*`, `RandomAccessFile`, `java.nio.file` except `Path`, `java.nio.channels`, `java.net` except `URI`, `URLEncoder`, `URLDecoder`, `ZipFile`, `JarFile`, `ProcessBuilder`), and at run time, JDK Flight Recorder records no `jdk.FileRead`, `jdk.FileWrite`, `jdk.SocketRead` or `jdk.SocketWrite` event on the test thread while the samples are checked a second time (the first run loads classes). Inputs: `samples()`, by default `GuardrailSample.defaults()` (a Java test class that passes the built-in rules and one that breaks most of them, for `REFUND-001` with the `assertj` steering lints); I/O on other threads is not seen |
| `SteeringSourceContract` | `layer()` is set; every document parses with the core `SteeringParser`; rule-set IDs are unique within the source; loading twice returns equal documents. `context()` can be overridden to point at a fixture project (default: the working directory) |
| `ReportSinkContract` | `accepts()` is non-null without null elements; `publish` succeeds for a valid document of every accepted kind. `document(kind)` provides it: by default an empty report as the core writes it (`{}` for `GENERATE` until T10); sinks that need a fixture override it. Sinks may throw on failure: `ReportPublisher` isolates failures (§23.6) |
| `CredentialProviderContract` | unknown names return empty (`unknownName()`, default `testotter-tck.unknown-credential`); the secret of `knownName()` (optional, default empty) is in neither the credential's nor the provider's `toString()` |
| `PolicyEnforcerContract` | decisions are pure functions of input: repeated checks of `configs()` and `agentCalls()` (overridable samples) give equal decisions on the same and on a new instance; no decision is `null`; every denial carries a non-blank reason |
| `AuditSinkContract` | records are written in order; no prompt bodies unless configured: with empty settings, a record whose context file exists does not bring the file's content into the output. The implementing test provides `written(sink)`, the text the sink has written |

**Sample extension (T10.6).** `examples/sample-extension` (Gradle project `:sample-extension`, built and tested with the repository, never published) is a private extension for the fictional organisation Acme. It has one class per SPI, each with its own ID and a TCK contract test:
- `acme-model-policy` (`PolicyEnforcer`): `checkAgentCall` allows only the model of the setting `model` (default `acme-approved-model`); `checkConfig` always allows.
- `acme-audit` (`AuditSink`): one tab-separated line per record in the setting `file` (default `build/acme-audit/audit.tsv`); a relative path is resolved against `ExtensionContext.projectDir`, or the working directory without one (T10.5).
- `acme-redaction` (`ContextPolicy`): redacts `ACME-CUST-` plus six digits.
- `acme-guardrails` (`GuardrailRule` `X-ACME-001`): no `*.acme.internal` host in a generated test. It lives in a package of its own, because the contract's static check covers the rule's whole package. Its contract test overrides `samples()` with a violating sample.
- `acme-steering` (`SteeringSource`): the pack-layer rule set `acme-conventions` from the JAR, applied to every spec.

Settings have defaults, because the contracts initialise with empty settings. A blank setting fails `init` (`TOE-614`). The extensions throw no `TOE-` codes. The acceptance test runs the installed CLI with the JAR in `--extensions-dir` on a sample project of its tests. The JAR is `build/libs/sample-extension.jar`, without a version, so `examples/payments-unit` names it (`testotterExtensions(files(…))`, §20).

`testotter-tck` versions match `testotter-spi`. An extension is **compatible** with a core release when its TCK run against that release's `testotter-tck` passes; private distributions run the TCK on every core upgrade before rollout.

---

## 30. Revision History

| Version | Date | Summary |
|---------|------|---------|
| 1.0 | 2026-12-19 | Initial low-level design: modules, data model, spec format, lint, steering, hashing, Java adapter, generation, persistent files, verifier, coverage, agent SPI, Gradle plugin; proposed decisions O1–O7 |
| 2.0 | 2026-12-19 | `otter-lang-spi` and `otter-agent-spi` merged into `otter-spi`; new `otter-engine`, `otter-cli`, `otter-tck`; extension SPIs, discovery and versioning (§23–§24); engine API and `otter.yaml` (§25–§26); CLI (§27); policy and audit (§28); TCK (§29); redaction, guardrails, credentials and Gradle plugin rewired through SPIs and engine |
| 2.1 | 2026-12-20 | Product renamed Otter → Testotter ("Otter" is a registered trademark in software classes); Maven group and Gradle plugin ID `io.github.testotter`; package root `io.github.testotter`; module, task, configuration, annotation and file names prefixed `testotter`; lint rule codes OTL → TOL; error codes OTR → TOE |
| 2.2 | 2026-12-20 | Design review fixes: per-class `fixtureHash` and test identity check in the verifier (§9.3, §12.2); pending clauses declared in the spec with `@TestotterPending` tests excluded from `check` (§5.5, §15, §16.4); new states `RENAME_PENDING` and `DUPLICATE_TEST`; rename migration procedure (§12.5) and lint TOL012; `idPrefix`, `testClass`, `contextBodies`, `pending` in front matter and `Spec`; TOL001 prefix derivation; clause-relative `assertedThenSteps` replace line numbers; formatter version pinned; `testotter-junit` depends on `junit-jupiter-api` (compileOnly); L1 definition aligned with the HLD |
| 2.3 | 2026-12-25 | Design review round 2: `aws` credential provider moved to new module `testotter-credentials-aws` on the generation class path, ArchUnit rule extended (§3, §3.1, §18, §23.7, §27); pending `until` inclusive in UTC and `evaluationDate` input of `testotterVerify` (§5.5, §12.3, §16.4); `pendingFlag` defined from the effective pending and only while pending is enabled (§8); lint lookups `SymbolLookup`, `LockLookup`, `SteeringLookup` (§6); prompt templates are language-adapter resources exposed by `LanguageAdapter.promptTemplate`, immutable per ID, empty `templateId` for manual lock entries (O5, §8, §9.1, §10.3, §11.1) |
| 2.4 | 2026-12-25 | O3: Java 21 is the minimum for user projects and the Gradle JVM; all artifacts compile for Java 21 (no `--release 17`), because the Gradle plugin loads the engine into the build JVM (§3, §15, §16.1, §21); Testotter's own tests use JUnit Jupiter 6, `testotter-junit` and `testotter-tck` compile against `junit-jupiter-api` 5.10.x (§3.1, §15, §20, §21, §29) |
| 2.5 | 2026-12-25 | Coverage gate (JaCoCo in `check`): ≥85% line on `testotter-core` and `testotter-engine`, ≥80% elsewhere, new lines and branches covered; static analysis with Checkstyle (non-formatting rules, in `check`) and PMD + CPD (in `check`, without rules duplicated by Error Prone); SonarQube Cloud deferred until the repository is public (§20, §21) |
| 2.6 | 2026-12-25 | T0.5: `LanguageAdapter` extends `TestotterExtension`, gains `fixtureHash`, and exposes `guardrailRules()` instead of `checkGuardrails` (§9.1); `AgentAdapter.close()` throws no checked exception (§14); `ExtensionContext` and `SpiVersionRange` (§23); SPI value types (§23.10); `ExtensionContract` generic TCK checks (§29) |
| 2.7 | 2026-12-25 | T1.1: `SpecDiscovery` glob semantics and `FrontMatterParser` results, errors and line numbers (§5.1, §5.2) |
| 2.8 | 2026-12-25 | T1.2: `SpecParser`/`ParsedSpec`, step and line-role rules, effective kinds, marker syntax and errors (§5.3) |
| 2.9 | 2026-12-25 | T1.3: `ClauseNormalizer` and `Hashes` details (§5.4); step keywords must be whole words, blank line before a table after a list (§5.3) |
| 2.10 | 2026-12-25 | T1.4: lint API, lookups and rule details, new rule TOL013 (invalid spec syntax), `lint.json` format (§6, §17) |
| 2.11 | 2026-12-25 | T1.5: `LintFixer` API, TOL001 numbering and no-fix cases, TOL012 fix, idempotency (§6) |
| 2.12 | 2026-12-26 | T2.1: steering parser types, keys, ID format and errors; opt-in rule sets (`optional`) (§7.1); `TestotterException` lives in `testotter-model`, code table (§17) |
| 2.13 | 2026-12-26 | T2.2: resolution algorithm with opt-in sets, replacement order, overrides only from applying sets, rendering and `steeringHash` (§7.2); built-in sources (§23.5); `testotter-tck` depends on `testotter-core` (§3.1); `SteeringSourceContract` checks (§29); `TOE-202` (§17) |
| 2.14 | 2026-12-26 | T2.3: lock records, `LockStore`, `LockFileLookup`, exact JSON format (example reordered to sorted keys) and errors (§11.1); `TOE-101`–`TOE-103` (§17) |
| 2.15 | 2026-12-26 | T2.4: `InputsHash` API with effective pending and the manual template rule (§8); baseline records, store and format (§11.2) |
| 2.16 | 2026-12-26 | T3.1: `SymbolLookup` moves to `testotter-spi` and `LanguageAdapter.symbols(layout)` provides it (§6, §9.1, §23.10); Java subject lookup, canonical text, `contextBodies`, errors and class lookup (§9.4); `TOE-301`, `TOE-302` (§17) |
| 2.17 | 2026-12-26 | T3.2: annotations are `@Documented`; `verifyDependencies` build check for `testotter-junit` (§15) |
| 2.18 | 2026-12-26 | §20: integration tests of the deterministic pipeline in an `integrationTest` source set of `testotter-core` (plan T4.4) |
| 2.19 | 2026-12-26 | T3.3: `discoverTests` returns `TestDiscovery` with `TOL020` problems; discovery order, literal values, exempt inheritance, pending errors (§9.1, §9.2, §23.10) |
| 2.20 | 2026-12-26 | T3.4: `testHash`/`fixtureHash` details (§9.3); integration subjects and driver/probe lookup (§9.4); support index details (§10.2); `LanguageAdapterContract` fixture hooks and `SourceEdit` (§29) |
| 2.21 | 2026-12-26 | T4.1: `Verifier` API, `VerifyInput`, `CurrentSpec` (§12.1); class ownership, unannotated managed tests, `CLAUSE_REMOVED` scope, pending with tests (§12.2); `VerifyResult`, `ClauseVerdict`, `TestVerdict`, `VerifyState` (§12.4) |
| 2.22 | 2026-12-26 | T4.4: §20 names the `refunds` fixture project and the golden location of the pipeline integration tests |
| 2.23 | 2026-12-26 | T4.2: `Outcome`, `VerifyPolicy`, `VerifyReport.judge` with UTC pending expiry (§12.3); console format with `FixCommands` and the `verify.json` format (§12.4) |
| 2.24 | 2026-12-26 | T4.3: `BaselineService` creation rules (§11.2) |
| 2.25 | 2026-12-26 | T5.1: test results from Open Test Reporting XML instead of Gradle JUnit XML, which names tests by display name: `TestResultReader`, `TestResults`, test ID and aggregation rules (§13); report location and `junit-platform-reporting` in the plugin's test tasks (§16.4); `TOE-501` (§17); §21 |
| 2.26 | 2026-12-26 | T5.2: `CoverageEngine`, `CoverageReport`, `ClauseCoverage`, `RunResult`, `CoverageThresholds` and `TOE-502` (§13); `coverage.json` lists `tests` like `verify.json`, with result, ratio and line rules (§11.3) |
| 2.27 | 2026-12-26 | T5.3: `CoberturaWriter` API, document layout, names, Then-line conditions from `assertedThenSteps` and rates (§11.4) |
| 2.28 | 2026-12-26 | T5.4: `HtmlReportWriter` API, index and per-line spec pages, inline Markdown rendering, no network resources (§11.5); `CoverageLevel.passing()` (§13) |
| 2.29 | 2026-12-26 | T5.5: self-contained `coverage.json` (test files, `assertedThenLines`, `CoverageJson.read`, §11.3); `CoverageInput`, `CoveredTest` (§13); report-only Cobertura and HTML writers (§11.4, §11.5); `ReportPublisher` and the built-in sinks (§23.6); `ReportSinkContract` checks (§29); `TOE-503`, `TOE-504` (§17) |
| 2.30 | 2026-12-26 | T6.1: configuration loading, key types, validation, overrides, sources, `render()` and `view()` (§26.3); `TOE-601` to `TOE-603` (§17) |
| 2.31 | 2026-12-26 | T6.2: `ExtensionRegistry`, built-in and external sources, mandatory IDs, selection, checks and initialisation order (§24.1); `TOE-611` to `TOE-614` (§17) |
| 2.32 | 2026-12-27 | T6.3: `CredentialChain` and the `env` provider's name mapping and settings (§23.7); built-in audit sink ID `audit-file`, `checkConfig` denials audited with the engine operation (§28.2); `AuditLog`, `PolicyChain`, `FileAuditSink` line format (§28.3); `TestotterConfig.Extensions.required()` (§26.3); credential, policy and audit contract checks (§29); `TOE-402` (§17) |
| 2.33 | 2026-12-27 | T6.4: engine types and behaviour of the deterministic operations (§25.1, §25.2); coverage verifies again instead of reading `verify.json` (§16.4); `lock` all or nothing, refuses renamed clauses until T7.5 (§12.5); `TOE-701` to `TOE-703` (§17) |
| 2.34 | 2026-12-27 | T6.5: CLI exit codes `3` (any `TOE-401`) and `4` (internal error), error output, option parsing, text output and the JSON of `baseline`, `lock`, `impact` and `config` (§27) |
| 2.35 | 2026-12-27 | T6.6: CLI path options relative to the working directory, directory and inside-the-project checks (§27.1); error codes documented in `docs/errors.md` (§17) |
| 2.36 | 2026-12-27 | T7.1: plugin wiring of source sets, configurations and JUnit dependencies (§16.2); managed test tasks; `testotterCoverage` date input (§16.4); functional test setup (§20) |
| 2.37 | 2026-12-27 | T7.2: DSL types, string `inputsChanged`, `extension(id)` blocks, no `layout` block; merge rules for lists, maps and files; `testotterConfig` (§16.3) |
| 2.38 | 2026-12-27 | T7.3: `testotterLint` and `testotterVerify`: engine setup, layout from source sets, inputs, `-Ptestotter.evaluationDate`, failure messages (§16.4); steering pack coordinates fill `testotterSteering` (§16.2) |
| 2.39 | 2026-12-27 | T7.4: `testotterCoverage` report directories, ordering and pending dependency; `testotterBaseline` and `testotterImpact` output (§16.4) |
| 2.40 | 2026-12-27 | T7.5: `LanguageAdapter.renameClause` (§9.1); `lock` migrates clause renames (§12.5, §25.2); `testotterLock` options and output (§16.4); TCK rename check (§29) |
| 2.41 | 2026-12-27 | T8.1: `AgentRequest.timeout` is the deadline of the whole call; `TransportRetry` and `RetryableStatusException`; adapters log through `System.Logger`, idempotent `close()` (§14.1, §19, §23.10); `AgentAdapterContract` hooks and checks (§14.2, §29) |
| 2.42 | 2026-12-27 | T8.2: `metadata` keys `clauseIds` and `attempt` (§14); `scripted` adapter file names, envelope and errors (§14.1); `agent-scripted` and `agent-anthropic` may use Jackson (§3.1) |
| 2.43 | 2026-12-27 | T8.5: `aws` credential provider: names, `order()` 100, JSON secret format, caching and lazy SDK loading (§23.7); runtime SDK modules `sts`, `sso`, `ssooidc` (§3.1) |
| 2.44 | 2026-12-27 | T8.3: `anthropic` adapter settings, request, credentials, response, usage and cost (§14.1); no sampling parameters unless `temperature` is set, for `anthropic` and `bedrock` (§14.1); `live` tests run only with `-Ptestotter.live=true` (§14.2); `TOE-801`, `TOE-802` (§17) |
| 2.45 | 2026-12-27 | T8.4: `bedrock` adapter settings (prices required, no price table), request, SDK retries off, credentials, response, usage and cost (§14.1); `agent-bedrock` may use Jackson and leaves out `netty-nio-client` (§3.1) |
| 2.46 | 2026-12-28 | T7.7: SonarQube Cloud analysis in CI, required quality gate, PMD rules kept, dependency verification not used (§20, §21) |
| 2.47 | 2026-12-28 | `bedrock`: the `TOE-802` hint says where to find the prices (§14.1) |
| 2.48 | 2026-12-28 | T7.6: publishing conventions (§2), staging repository, release smoke test and release workflow (§20) |
| 2.49 | 2026-12-28 | SPI additions for M9: `SubjectModel.files`, `SupportIndex.files`, `GeneratedFileView.plannedPath` and `managedRoot`, `ClauseView.allowedTypes` (§23.10); `ProjectLayout.outputDir` with its default (§9.1) |
| 2.50 | 2026-12-28 | T10.4: built-in steering packs `junit-core`, `assertj`, `awaitility`, `aws-integration`: layout, rules, lint pattern semantics, versions, tests (§7.3) |
| 2.51 | 2026-12-28 | T9.5: Java adapter compile and run details: class paths and output directory, compiler options, diagnostics, run class loader with the user's launcher, selection, timeout configuration, outcomes (§9.5); launcher API 1.10 `compileOnly` (§3.1); `TOE-920` to `TOE-922` (§17) |
| 2.52 | 2026-12-28 | T9.1: `Planner` API, selection of every verifier state, filters, units, order (§10.1); `TOE-901` (§17) |
| 2.54 | 2026-12-28 | T9.2: `default` context policy, `ContextPolicyChain`, `ContextBuilder`, `GenerationContext`, `Budget`, redaction format and blocking (§10.2); `contextAllowlist` default includes the support sources (§10.2, §26.1); escaped lists in `view()` and `EffectiveConfigView.list` (§23.10, §26.3); `ContextPolicyContract` checks (§29); `TOE-902` (§17) |
| 2.55 | 2026-12-28 | T9.3: prompt template format, placeholders, user marker, output instruction, clause text, feedback, redaction, renderer and parser API, parsing rules, checksum manifest (§10.3); package-relative template resources (O5, §10.3); Java `planFile` (§9.1); `testotter-generate` uses Jackson (§3.1); `TOE-903` (§17) |
| 2.56 | 2026-12-28 | T9.4: guardrail rule details and name resolution, `generate.maxTimeoutSeconds` (§10.4); rule ID format and `GuardrailRunner` in `core.guardrail` (§3.2, §23.4); built-in guardrails come from the language adapter, not the registry (§24, §24.1, §25.2); `strongTests` still empty (§25.2); `GuardrailRuleContract` checks and the `LanguageAdapterContract` guardrail check (§29); `TOE-930` (§17) |
| 2.57 | 2026-12-28 | T10.3: `claude-code` adapter settings, working copy, pinned arguments, environment and credentials, timeout and stop, result, usage and output file (§14.1, §18); `claude-code` does not retry (§14.1); `agent-claude-code` may use Jackson (§3.1) |
| 2.58 | 2026-12-28 | T9.6: orchestrator and validation loop: settings, units, agent creation and requests, empty CLI work directory, policy and audit through `AgentCallGate`, prompt steering per spec and guardrail steering per clause, validation, TDD expectation, outcomes, budget (§10.5, §10.3, §14.1, §18, §28.3); `LanguageAdapter.run` takes the per-test timeout `generate.maxTimeoutSeconds` (§9.1, §9.5); `ProjectLayout.managedRoot` (§9.1); `GenerationEnvironment` with `gate`, `outputDir`, `testotterVersion` and `warnings` instead of `policies` and `auditSinks`, `AgentCallGate`, `AgentCallOutcome` (§23.10); `ProjectSnapshot` in `core.project` (§3.2, §25.2); `SteeringResolver.resolve(steering, spec)` (§7.2); `TOE-904`, `TOE-908` (§17) |
| 2.59 | 2026-12-28 | T9.7: merge, write, lock update, report: `LanguageAdapter.merge`, `MergeRequest`, `MergeResult` (§9.1, §10.6); the Java merge splices text and formats with google-java-format in process, which needs `jdk.compiler` exports in every JVM that merges (start scripts, test JVMs, `processIsolation` for `testotterGenerate`, embedders; §10.6, §16.5, §3.1, §21); deterministic edits before the agent (removals, pending resolution), validation of the merged class, writing per unit, lock entries with provenance, lock deletion (§10.5, §10.6, §11.1); shared `RenameMigration` (§12.5); `report.json` in `GenerateResult.report`, `report.md`, `debugPrompts` (§10.7, §23.10); `Generator`; `TOE-907` (§17) |
| 2.60 | 2026-12-28 | T9.8: `GenerationService` and engine integration: `DefaultGenerationService` (§23.9); `TestotterEngine.generate`, `GenerateOptions`, `GenerateResult` with `failed()` for `--strict`, `EngineEnvironment.testRuntimeClasspath` and `generationService` (§25.1, §25.2); the generation loader as a built-in extension source, closed by the front end (§25.3); `AgentGate` (§28.3); `testotter generate` with repeatable `--spec` and `--clause`, `--debug-prompts`, `--runtime-classpath`, `lib/generate/` and `testotter.generationClassPath`, text and JSON output (§27); `TOE-905`, `TOE-906` (§17) |
| 2.61 | 2026-12-30 | T9.9: `testotterGenerate`: contents of `testotterGenerator` (§16.2); options, `--plan` instead of `--dry-run` (Gradle's own option), class paths, ordering, output (§16.4); worker class path, toolchain JVM, formatter flags and parameters (§16.5, §25.3); `TOE-905` in Gradle (§17); the generation modules are released to Maven Central (plan §8.1) |
| 2.62 | 2026-12-30 | T10.1: integration level: lint TOL014 for front matter keys without effect at the spec's level (§5.2, §6); TOL006 reports a probe listed more than once (§6); `contextBodies` has no effect on integration subjects, an unknown driver stops verify like an unknown subject (§9.4); integration context and inputs (§10.2); `shipments` fixture project (§20) |
| 2.63 | 2026-12-30 | T10.6: sample private extension `examples/sample-extension` for the fictional organisation Acme: IDs, behaviour, settings and defaults, guardrail package, acceptance through the installed CLI (§29) |
| 2.64 | 2026-12-31 | T10.2: integration prompt template `junit-integration@1` released (§10.3); fixtures: `@TestotterFixtures` (§15), front matter `fixtures` (§4, §5.2), lint TOL006 and TOL014 (§6), full fixture source in the integration subject and `subjectHash`, not in the support index (§8, §9.4, §10.2); default class of an integration spec without `testClass` from the new `generate.integrationPackage` and the spec path, `planFile(spec, FilePlanSettings)`, `TOE-303`, lint TOL015 with `TestClassLookup` (§6, §9.1, §16.3, §17, §25.2, §26.1, §26.3); G010 also allows the types that subject and support signatures refer to: `SubjectModel.types`, `SupportIndex.types` (§9.4, §10.4, §10.5, §23.10); `SymbolLookup.fixturesExists` (§6, §23.10) |
| 2.65 | 2026-12-31 | T10.5: example projects `payments-unit` and `payments-integration`, their tests and the CI job "Examples (Docker)" (§3, §20); steering packs publish to the staging repository (§7.3, §20); generated integration tests compile and run on the `testotterIntegrationTest` class paths: `ProjectLayout.integrationCompileClasspath`, `integrationRuntimeClasspath`, `forLevel` (§9.1, §9.5, §16.4); `ExtensionContext.projectDir`, `ExtensionSetup.projectDir` (§23, §24.1); `acme-audit` resolves its file against the project and the sample extension JAR has a fixed name (§29); referenced types of canonical texts with bodiless constructors (§9.4) |
| 2.66 | 2027-01-01 | T10.7: user documentation tested against the code: generated configuration reference, SPI, lint and guardrail sections, anchor check of the link checker and its tests with coverage (§20) |
| 2.67 | 2027-01-01 | T10.10: test method names from clause titles: `LanguageAdapter.testMethodNames` (default method) and the Java rule (§9.1); lint TOL016 and `TestMethodLookup` (§6); the clause block names the method and the parser rejects another name (§10.3); G007 checks the name (§10.4); `TOE-909` (§17, §25.2) |
| 2.68 | 2027-01-02 | T10.9: referenced types of canonical texts also complete the bodiless compact constructors of records, read in linear time without a regular expression (§23.10) |
| 2.69 | 2027-01-02 | T10.8: the steering packs are released modules from 0.3, on Maven Central at the project version (§2, §7.3, §20); `testotter.publishing` removed |
| 2.70 | 2027-01-02 | After release 0.3.0: the example projects pin `0.3.0` (§20) |
