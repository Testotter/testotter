# Steering

Specs say **what** to test. Steering says **how** tests are written in your project: frameworks, assertion style, patterns, things to avoid. Every generation prompt contains the effective steering, and its lint checks are enforced on every generated test (guardrail [G012](rules.md#g012-steering-lint-rules)). The normative definition is [LLD §7](LLD.md#7-steering-iogithubtestottercoresteering).

Steering is an input of every clause: when the effective steering changes, `verify` reports the affected clauses as `INPUTS_CHANGED` (a warning by default), so you can regenerate them.

## A rule set

One Markdown file is one rule set. Put your project's rule sets in `testotter/steering/` (the `steering.dirs` setting):

```markdown
---
id: payments
title: Payments conventions
appliesTo: [unit, integration]
rules:
  - id: payments.no-double
    lint: { forbidCall: "java.lang.Double.parseDouble" }
  - id: payments.assertj
    lint: { requireImport: "org.assertj.core.api.Assertions.*" }
---
Build payments with the `Payments` helpers of the support code. Compare amounts
(`Money.amount()`) with `isEqualByComparingTo`, never with `isEqualTo`, because `100.0`
and `100.00` are the same amount.
```

- **Body:** natural-language guidance for the agent. Write it like instructions to a new team member: short, concrete, with the names of your helpers.
- **`rules`:** optional deterministic checks. Each rule has an ID and at most one `lint` check. Rules without `lint` can still be named by `overrides`.

| Key | Default | Meaning |
|-----|---------|---------|
| `id` | required | the rule-set ID: lower-case words joined by `.` or `-` (`payments`, `acme.rest-clients`); IDs starting with `clause.` are reserved |
| `title` | the ID | the heading of the set in the prompt |
| `appliesTo` | `[unit, integration]` | the levels the set applies to |
| `optional` | `false` | `true`: the set applies only to specs that name it in their `steering:` list |
| `overrides` | `[]` | rule IDs of earlier layers that this set removes |
| `rules` | `[]` | `{id, lint}` entries; rule IDs follow the same syntax as set IDs, usually `<set ID>.<rule>` |

An invalid file stops every operation with [`TOE-201`](errors.md#toe-201), listing each problem as `file:line: message`.

## Lint checks

| Check | Argument | A generated test violates it when |
|-------|----------|-----------------------------------|
| `forbidImport` | pattern | an import matches (static imports too: `a.b.C.member`) |
| `forbidCall` | pattern | a call `Type.method` matches, for the type the call resolves to |
| `forbidAnnotation` | pattern | an annotation type matches |
| `requireImport` | pattern | no import matches |
| `maxTimeoutSeconds` | whole number ≥ 1 | a timeout bound is larger (lower than `generate.maxTimeoutSeconds` to tighten it) |

A pattern is a fully qualified name in which `*` matches any characters, dots included: `org.hamcrest.*`, `org.junit.jupiter.api.Assertions.assert*`. Names are resolved from the test's own source (imports, package), without a class path.

Lint checks apply only to generated tests. Support code and hand-written tests may do what the steering forbids, for example use the AWS SDK that the `aws-integration` pack keeps out of the tests.

## Layers

Rule sets come from several layers. A later layer wins:

1. **Packs**: JARs on the `testotterSteering` configuration (Gradle) or in `steering.packs` (CLI), and pack-layer [steering sources](extensions.md#steeringsource) of extensions.
2. **Project**: the directories of `steering.dirs` (default `testotter/steering/`), later directories after earlier ones. Steering source extensions may add sets at this layer, or at a module layer after it.
3. **Spec**: the `steering:` list of the spec's front matter adds the named sets, optional ones included.
4. **Clause**: the clause's `> impl:` notes, as a set `clause.<ID>`.

Resolution, for each clause:

- A set with the same `id` as an earlier one **replaces** it. This is how you change a pack's guidance: copy the file into `testotter/steering/` and edit it.
- Sets whose `appliesTo` does not contain the spec's level, and optional sets that the spec does not name, are left out.
- Each remaining set's `overrides` removes the named rules from the sets before it. Use this to drop a single lint check of a pack, for example `overrides: [assertj.no-junit-asserts]`.
- A name in a spec's `steering:` that no layer defines is a lint error ([TOL011](rules.md#tol011-unknown-steering-rule-set)).

Moving a steering file does not change anything: only the titles, bodies and lint checks count.

## Built-in packs

Packs are published to Maven Central as `io.github.testotter.steering:<id>` (from release 0.3). No pack is optional: adding it applies it.

| Pack | Levels | Guidance | Lint checks |
|------|--------|----------|-------------|
| `junit-core` | both | `@DisplayName("<ID> <title>")`, arrange-act-assert, one behaviour per test, independent tests | no JUnit 4 or 3 imports, no `@Order`, no `@TestMethodOrder` |
| `assertj` | both | AssertJ for every assertion; exceptions, collections, objects, decimals, soft assertions | no Hamcrest, no JUnit `Assertions.assert*` |
| `awaitility` | both | bounded waits with `untilAsserted`, poll intervals, `during` for "stays true" | no `forever` |
| `aws-integration` | integration | act only through the driver, observe only through probes inside bounded waits, idempotent setup with unique names | no `software.amazon.awssdk.*` imports in tests |

```kotlin
dependencies {
    testotterSteering("io.github.testotter.steering:junit-core:<version>")
    testotterSteering("io.github.testotter.steering:assertj:<version>")
}
```

With the CLI, list the pack JAR paths in `testotter.yaml`:

```yaml
steering:
  packs: [libs/junit-core.jar, libs/assertj.jar]
```

The built-in guardrails already forbid `@Disabled`, `Thread.sleep` and unbounded timeouts, so packs do not repeat them.

## Writing a pack

A pack is a JAR with rule sets as resources named `testotter-steering/<id>.md` (subdirectories are not read). Any build that packages resources works:

```kotlin
// build.gradle.kts of the pack
plugins { `java-library` }
// src/main/resources/testotter-steering/acme-conventions.md
```

Then publish it to your repository and add it to `testotterSteering`, or put the JAR on `steering.packs`. A steering source extension can load rule sets from elsewhere, such as an internal registry ([Writing an extension](extensions.md#steeringsource)).

Treat a pack's text as an API: every change to a body or a lint check changes the steering of every clause that uses it, so every such clause becomes `INPUTS_CHANGED` in every project that upgrades. Version packs and note text changes in the release notes.

## Tips

- Keep guidance specific to your project. The agent already knows JUnit; it does not know your helper classes, your naming or your test data rules.
- Prefer a lint check over a sentence when a rule can be checked: the guardrail makes the agent fix it, and the same check keeps working on every regeneration.
- For a rule that concerns one clause only, use an `> impl:` note in the clause instead of a rule set.
- `testotterGenerate --plan --debug-prompts` writes the first prompt of each spec without calling an agent (for a model adapter such as `anthropic`, `bedrock` or `scripted`), so you can read the rendered steering under `build/testotter/generate/prompts/`.
