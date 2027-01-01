# Testotter — Spec-Driven Test Generation — High-Level Design

| Field | Value |
|-------|-------|
| Version | 2.5 |
| Status | Draft |
| Last Updated | 2027-01-01 |

---

## Problem Statement

Teams want tests that are derived from an agreed description of behaviour — not from whatever the implementation currently does. LLM coding agents can now write good JUnit tests, but nothing keeps those tests **anchored** to a specification: tests drift, get hand-edited, get weakened, or test the bug instead of the requirement.

**Testotter** lets a user (engineer or non-technical author) describe behaviour as **markdown specs**, describes **how** tests must be written as **steering**, and uses a pluggable LLM agent to generate tests. A deterministic build-time gate then guarantees that the spec remains the source of truth and reports spec coverage per clause and per line.

**Key distinction:**
- *Code coverage* ("which lines of production code ran?") — JaCoCo, Cobertura
- *API-surface coverage* ("which endpoints were hit?") — SpecGate
- *Spec coverage* ("which specified behaviours have a valid, passing, linked test?") — **Testotter**

**Phase 1 target:** Java + JUnit Jupiter (5.x / 6.x) + Gradle. The core is language-neutral; other platforms (Python, TypeScript/JavaScript, Rust) are added as adapters.

**Out of scope:**
- Provisioning test environments (LocalStack, Testcontainers, deployed stacks) — owned by the developer
- Generating or changing production code
- Replacing hand-written tests that teams deliberately keep outside Testotter (they are classified, not rewritten)

---

## Requirements

### Core (from the original brief)

| ID | Requirement |
|----|-------------|
| R1 | Users describe agent steering: how to generate tests, how to write assertions (e.g. Awaitility for time-dependent outcomes) |
| R2 | Users describe test scenarios as markdown specs |
| R3 | Testotter generates JUnit tests from specs |
| R4 | Testotter applies known and user-defined JUnit best practices and patterns |
| R5 | The spec is the source of truth; Testotter ensures spec ↔ test consistency, including when test code is edited |
| R6 | Build-time enforcement of R5 (Gradle plugin) |
| R7 | Configurable to support multiple LLMs / agents |
| R8 | Spec coverage report per line, Cobertura-compatible |
| R9 | Generate specs and tests from API specs, interfaces or implementations |

### Additional

| ID | Requirement |
|----|-------------|
| R10 | Guardrails: the agent may not weaken assertions, add `@Disabled`, swallow exceptions, inflate timeouts or modify production code — enforced by deterministic checks on the diff |
| R11 | Assertion strength: unit clauses are mutation-verified (PIT); integration clauses pass assertion lint |
| R12 | TDD mode: clauses may be generated before the implementation exists; red/green state is tracked per clause |
| R13 | Ask, don't guess: ambiguous clauses are reported back, never filled with invented expectations |
| R14 | Spec schema + lint: front matter, stable clause IDs, rules for untestable or outcome-less clauses |
| R15 | Layered steering: org → repo → module → spec → clause, versioned and shareable as artifacts |
| R16 | Data-driven clauses: markdown tables → `@ParameterizedTest`; shared fixtures and builders |
| R17 | Reproducibility and incremental generation: provenance pinned, only changed clauses regenerated |
| R18 | Ownership model for generated code (see Decision D1) |
| R19 | Cost controls: token / cost budgets per run, rate limits, cost report |
| R20 | Data governance: private/local models, secret redaction, allowlist of what may be sent to an LLM |
| R21 | Bidirectional traceability: orphan tests, specs without tests, stale tests, with an onboarding baseline |
| R22 | Language-neutral core with language adapters |
| R23 | Review workflow: generation produces reviewable diffs / PRs; never auto-commits to protected branches |
| R24 | Non-technical authoring support: templates, glossary, spec-drafting assistant |
| R25 | Integration tests via developer-owned drivers and probes (HTTP, SQS, SNS, Lambda, …) |
| R26 | Flake detection and quarantine for integration-level clauses |
| R27 | Steering-change impact preview before mass regeneration |
| R28 | Open core: every environment-specific behaviour (agents, credentials, policy, redaction, guardrails, steering sources, report destinations, build integration) is provided through versioned extension points; the core contains no organization-specific code |
| R29 | Build-tool independence: one engine API and CLI with file-based configuration; build-tool plugins are thin wrappers |
| R30 | Governance: an organization can restrict which agents, models and settings are allowed, and audit every agent call, without modifying the core |

---

## Settled Decisions

| # | Decision | Rationale |
|---|----------|-----------|
| D1 | **Generated tests are read-only.** Changes go to the spec, the steering, or developer-owned support code. A hand edit fails the build. | Makes R5 enforceable by hashing; removes merges; makes steering the product |
| D2 | **Unit and integration share one model.** Integration clauses call developer-owned *drivers* and observe via *probes*. | Same generation job: call an entry point, assert the outcome (Cucumber-like, without glue matching) |
| D3 | **Output is plain JUnit**, not an executable-spec runtime. | Standard tooling, IDE, reports; no regex step binding |
| D4 | **The build never calls an LLM.** Verification and coverage are deterministic and offline. AI is used for generation and advisory review only. | Reproducibility, cost, auditability — same principle as SpecGate |
| D5 | **Orphan ratchet.** Pre-existing tests are baselined (warn); new tests without a clause fail the build. | Gradual onboarding without letting the process be bypassed |
| D6 | **`@TestotterPending` escape hatch is off by default**, opt-in per team, always time-boxed. | Hotfix pressure is real, but the default rule is "no clause, no merge" |
| D7 | **Importers produce specs, never tests.** OpenAPI / interface / implementation / orphan-test import drafts clauses for human review. | Keeps the spec as the only human-edited source of behaviour |
| D8 | **Execution environment is the developer's responsibility.** | Testotter cannot know how to stand up every system; drivers encapsulate it |
| D9 | **Generator context excludes implementation bodies by default** (signatures, Javadoc, types only). | Tests must encode the spec, not the current (possibly buggy) behaviour |
| D10 | **Open core, extensions only.** Organizations add behaviour through SPIs; they do not fork or copy the core. Missing extension points are added upstream. | Upgrades stay cheap; a clear boundary between public and private code |
| D11 | **One engine, many front ends.** Configuration lives in `testotter.yaml`; the CLI, the Gradle plugin and any other build integration call the same `TestotterEngine`. | Works with any build system; one place to configure |
| D12 | **Policy is enforced at runtime, not documented.** A `PolicyEnforcer` can veto adapters, models and settings; an `AuditSink` records every agent call. | "Impossible to misconfigure" instead of "please don't" |

---

## Concepts

| Concept | Description | Owner |
|---------|-------------|-------|
| **Spec** | Markdown file describing one subject (class or API surface); contains clauses | Author (engineer / PO / QA) |
| **Clause** | One behaviour with a stable ID (`REFUND-003`); maps to exactly one test method (or one parameterized test) | Author |
| **Steering** | Markdown rules on how to write tests: frameworks, assertion style, naming, patterns, anti-patterns | Engineering (org / team) |
| **Support code** | Hand-written fixtures, builders, custom assertions, helpers used by generated tests | Developer |
| **Driver** | Support class that invokes the system under test for integration clauses (HTTP client, SQS publisher, Lambda invoker) | Developer |
| **Probe** | Support class that observes outcomes (read a queue, query a table, read a log) | Developer |
| **Managed test** | Generated, read-only test code, hash-locked to its clause | Testotter |
| **Lock** | Per-spec record linking clause hash ↔ inputs hash ↔ test hash ↔ provenance | Testotter (committed) |

### Spec format

```markdown
---
testotter: 1
level: unit                      # unit | integration
subject: com.acme.payment.RefundService
steering: [assertj, fixed-clock] # optional, adds to inherited steering
tags: [payments]
---
# Refunds

## REFUND-001 Partial refund reduces refundable amount
Given a captured payment of 100 EUR
When a refund of 40 EUR is requested
Then the refund is accepted
And the remaining refundable amount is 60 EUR

## REFUND-003 Refund rejected after 30 days
Given a payment captured 31 days ago
When a refund is requested
Then it is rejected with REFUND_WINDOW_EXPIRED

> impl: use FixedClock from support code, never Thread.sleep

## REFUND-005 Refund amount validation
| amount | result                 |
|--------|------------------------|
| 0      | INVALID_AMOUNT         |
| -1     | INVALID_AMOUNT         |
| 101    | EXCEEDS_REFUNDABLE     |
```

- Clause headings carry stable IDs. `testotter lint` can assign missing IDs; once assigned they never change (renames are explicit).
- `Given / When / Then / And` are conventions, not a grammar — free-form prose is allowed, lint flags clauses with no observable outcome.
- `> impl:` notes are clause-level steering, versioned with the spec.
- Tables become parameterized tests (R16).

Integration spec:

```markdown
---
testotter: 1
level: integration
driver: payments-api
probes: [refund-events]
environment: localstack
---
## REFUND-010 Successful refund publishes an event
Given a captured payment of 100 EUR
When a refund of 40 EUR is requested
Then the response is 202 Accepted
And a RefundRequested event for 40 EUR appears on refund-events within 10 seconds
```

### Driver and probe contracts

```java
@TestotterDriver("payments-api")
public class PaymentsApiDriver {
    /** POST /refunds. Returns HTTP status and parsed body. */
    public ApiResponse<Refund> requestRefund(String paymentId, Money amount) { ... }
}

@TestotterProbe("refund-events")
public class RefundEventsProbe {
    /** Messages received on the refund-events SQS queue since test start. */
    public List<RefundEvent> received() { ... }
}
```

Testotter indexes public signatures and Javadoc of support classes and passes the index to the generator, which must prefer existing helpers over writing its own.

### Generated test (illustrative)

```java
// Generated by Testotter from specs/payment/refund.md — DO NOT EDIT.
// Change the spec, the steering, or support code instead.
@TestotterSpec("specs/payment/refund.md")
class RefundServiceSpecTest {

    @Test
    @TestotterClause("REFUND-003")
    @DisplayName("REFUND-003 Refund rejected after 30 days")
    void refundRejectedAfter30Days() {
        var clock = FixedClock.at("2026-01-31T00:00:00Z");
        var payment = Payments.captured(Money.eur(100), clock.minusDays(31));
        var service = RefundServiceFixture.with(clock);

        assertThatThrownBy(() -> service.refund(payment.id(), Money.eur(10)))
            .isInstanceOf(RefundException.class)
            .extracting("code").isEqualTo(REFUND_WINDOW_EXPIRED);
    }
}
```

The method name comes from the clause title (`Refund rejected after 30 days` → `refundRejectedAfter30Days`), so the names stay readable and stable across regenerations.

---

## Architecture

![Testotter architecture](images/testotter-architecture.png)

The diagram shows the Phase 1 data flow. Extension points (see **Extension Model**) attach to every component; the ASCII view below lists them per layer.

```
┌──────────────────────────────────────────────────────────────────────────────┐
│                               AUTHORING                                      │
│   specs/**/*.md     testotter/steering/**/*.md   src/testotterSupport/java   │
│   (behaviour)       (how to write tests)         (fixtures, drivers,         │
│                                                  probes, assertions)         │
└───────────┬──────────────────────┬─────────────────────────┬─────────────────┘
            │                      │                         │
            ▼                      ▼                         ▼
┌──────────────────────────────────────────────────────────────────────────────┐
│                        TESTOTTER CORE (language-neutral)                     │
│                                                                              │
│  ┌──────────────┐  ┌──────────────────┐  ┌─────────────────────────────┐     │
│  │ Spec Parser  │  │ Steering Resolver│  │ Context Builder             │     │
│  │ + Linter     │  │ (layered)        │  │ (subject signatures,        │     │
│  └──────┬───────┘  └────────┬─────────┘  │  support/driver/probe index)│     │
│         │                   │            └──────────────┬──────────────┘     │
│         ▼                   ▼                           ▼                    │
│  ┌──────────────────────────────────────────────────────────────────────┐    │
│  │ Generation Orchestrator  (AI path — local or CI bot, never in build) │    │
│  │  plan changed clauses → agent → compile → guardrails → run →         │    │
│  │  strength check → accept / retry / report ambiguity                  │    │
│  └──────────────┬───────────────────────────────────────────────────────┘    │
│                 │ Agent SPI                                                  │
│      ┌──────────┴───────────┬──────────────────────┐                         │
│      ▼                      ▼                      ▼                         │
│  Model adapters        Agent adapters         Local models                   │
│  (Bedrock, Anthropic,  (Claude Code CLI,      (Ollama, vLLM)                 │
│   OpenAI, Azure)        Kiro CLI, Copilot,                                   │
│                          Codex CLI)                                          │
│                                                                              │
│  ┌──────────────────────────────────────────────────────────────────────┐    │
│  │ Deterministic layer  (runs in the build, offline)                    │    │
│  │  Lock & Provenance Store · Verifier (drift states) · Orphan Ratchet  │    │
│  │  Coverage Engine · Reporters (HTML, JSON, Cobertura XML)             │    │
│  └──────────────────────────────────────────────────────────────────────┘    │
│                                                                              │
│  ┌──────────────────────────────────────────────────────────────────────┐    │
│  │ Advisory layer  (optional CI job)                                    │    │
│  │  Semantic Reviewer: "does the test assert what the clause says?"     │    │
│  │  Verdict cached by (clause hash, test hash)                          │    │
│  └──────────────────────────────────────────────────────────────────────┘    │
│                                                                              │
│  ┌──────────────────────────────────────────────────────────────────────┐    │
│  │ Importers (produce specs only): OpenAPI · interface/impl · orphan    │    │
│  └──────────────────────────────────────────────────────────────────────┘    │
└───────────────────────────────┬──────────────────────────────────────────────┘
                                │ Language Adapter SPI
          ┌─────────────────────┼───────────────────────┬──────────────────┐
          ▼                     ▼                       ▼                  ▼
   Java / JUnit Jupiter    Python / pytest        TS / Vitest, Jest    Rust / cargo test
   + Gradle (Phase 1)      + Hatch/Poetry         + npm plugin         + cargo subcommand
   + Maven (Phase 2)       (later)                (later)              (later)
```

### Two paths, never mixed

| Path | Where it runs | Uses LLM | Can fail the build |
|------|---------------|----------|--------------------|
| **Generation** (`testotterGenerate`, `testotterImport`, `testotterAdopt`) | Developer machine or CI bot opening a PR | Yes | No — produces diffs for review |
| **Verification** (`testotterVerify`, `testotterCoverage`) | Every build, wired into `check` | **No** | Yes |
| **Review** (`testotterReview`) | Optional CI job | Yes | Only via cached verdicts, if a team opts in |

### Entry points (D11)

```
            testotter.yaml (+ optional overrides from the build tool)
                              │
     ┌────────────────────────┼─────────────────────────┐
     ▼                        ▼                         ▼
  Testotter CLI            Gradle plugin            Other build integrations
  (testotter verify …)     (testotterVerify …)      (Maven, other build systems)
     └────────────────────────┼─────────────────────────┘
                              ▼
                         TestotterEngine
            deterministic ops │ generation ops (isolated classpath)
```

Every operation (lint, verify, coverage, baseline, lock, generate, review, import) is a `TestotterEngine` call. Front ends only translate their configuration into `TestotterConfig` and map results to their own failure model.

---

## Extension Model (R28, D10, D12)

### Extension points

| SPI | Purpose | Phase |
|-----|---------|-------|
| `AgentAdapter` | model and agent backends | 1 |
| `LanguageAdapter` | languages and test frameworks | 1 |
| `SteeringSource` | load steering packs from JARs, directories or a private registry | 1 |
| `ContextPolicy` | redaction, context allowlists, data-classification checks before anything leaves the process | 1 |
| `GuardrailRule` | additional deterministic checks on generated code | 1 |
| `PolicyEnforcer` | veto agents, models or settings (e.g. "only these endpoints are allowed") | 1 |
| `AuditSink` | record every agent call: who, which model, which context, cost | 1 |
| `CredentialProvider` | supply API keys and cloud credentials | 1 |
| `ReportSink` | publish verify and coverage results to external systems | 1 |
| `Importer` | draft specs from OpenAPI, code or orphan tests | 2 |

All SPIs live in one artifact, `testotter-spi`, versioned with strict semantic versioning. Each SPI has a **compatibility kit (TCK)**: abstract contract tests that every extension runs against itself. Upgrading the core is safe when the extension's TCK run passes.

### Core vs private extensions

| Open-source core | Private extensions (per organization) |
|------------------|---------------------------------------|
| Spec format, parser, lint | Integration with private build systems |
| Steering engine + generic packs (JUnit, AssertJ, Awaitility) | Private steering packs (team conventions, proprietary libraries) |
| Lock, verifier, coverage, reporters | Adapters for approved private model endpoints |
| Orchestrator, guardrail framework, built-in guardrails | Extra guardrails and redaction rules (private secret formats, service names) |
| SPIs + reference adapters (Bedrock, Anthropic, Claude Code, scripted) | Policy and audit extensions |
| CLI, engine API, Gradle plugin | Drivers, probes and support libraries for private services |
| Examples against public services and LocalStack | Report sinks into private dashboards |

Rule: **the core never knows about any particular organization.** The public repository contains no organization-specific names, endpoints, conventions or examples.

### Policy and audit

- The `PolicyEnforcer` is consulted when configuration is resolved and again before every agent call. A denial stops the operation with a clear message; there is no override flag in the core.
- `AuditSink` receives one record per agent call (operation, clause IDs, adapter, model, context file list, redaction count, tokens, cost, outcome). The default sink writes JSON lines to the build directory; private sinks can forward them anywhere.
- A private distribution typically bundles its policy, audit, credential and adapter extensions and disables the public reference adapters it does not allow.

---

## Module Structure

| Artifact | Contains | Loaded by deterministic path? |
|----------|----------|-------------------------------|
| `testotter-model` | data types (spec, clause, lock, states) | yes |
| `testotter-spi` | all extension interfaces | yes |
| `testotter-core` | parser, lint, steering, lock, verifier, coverage, reporters | yes |
| `testotter-lang-java` | Java adapter (source model, AST hashing, guardrails, test runner) | yes |
| `testotter-engine` | `TestotterEngine` API, configuration loading, extension discovery | yes |
| `testotter-generate` | orchestrator, context builder, prompts, validation loop | **no** — isolated classpath |
| `testotter-agent-*` | reference agent adapters, one artifact each | **no** — isolated classpath |
| `testotter-credentials-aws` | `aws` credential provider (AWS SDK auth) | **no** — isolated classpath |
| `testotter-junit` | runtime annotations for user projects | user test classpath only |
| `testotter-cli` | command-line front end | — |
| `testotter-gradle-plugin` | Gradle front end | — |
| `testotter-tck` | SPI compatibility kits | extension test classpath only |
| `testotter-steering-*` | generic steering packs (content only) | yes |

The deterministic path (`check`, `testotter verify`) never loads `testotter-generate` or any agent adapter. This is enforced by architecture tests and by classpath isolation, making D4 structural.

---

## Components

### Spec Parser + Linter
Parses markdown + front matter into a clause model (ID, title, steps, tables, impl notes, source line ranges). Normalizes clause text for hashing (whitespace, list markers) so formatting edits do not cause drift. Lint rules (R14): missing ID, duplicate ID, no observable outcome, vague timing ("quickly"), undefined driver/probe, subject not found.

### Steering Resolver
Merges steering layers into one effective steering set per clause and computes its hash:

```
org packs (Maven artifacts, e.g. testotter-steering-junit-core, -assertj, -awaitility, -aws-integration)
  → repo  testotter/steering/*.md
    → module testotter/steering/*.md
      → spec front matter `steering:`
        → clause `> impl:` notes
```

Later layers may add or override named rules; overrides are explicit (`overrides: assertj.no-hamcrest`). Steering rules can carry a deterministic **lint counterpart** (e.g. "no `Thread.sleep`" → forbidden-call check), so the most important rules are enforced, not just requested.

### Context Builder
Assembles what the generator sees, within the data-governance allowlist (R20):
- **Unit:** subject public API — signatures, types, Javadoc, exceptions. Method bodies excluded by default (D9).
- **Integration:** driver/probe index (signatures + Javadoc).
- Support-code index (`@TestotterSupport` classes, builders, custom assertions).
- Existing managed tests of the same spec, for style continuity.
- Secret redaction on all content sent out, through a chain of `ContextPolicy` extensions (built-in defaults plus organization rules).

### Generation Orchestrator
1. **Plan** — select clauses whose lock state is not `IN_SYNC` (or explicitly requested); group per spec file.
2. **Generate** — call the agent with clause + effective steering + context; one test method per clause.
3. **Validate** (loop, bounded retries):
   - compile
   - guardrails (R10): writes only under managed paths; no `@Disabled`, no empty `catch`, no `assumeTrue` abuse, no production changes; every `Then` maps to ≥1 assertion; steering lint rules
   - run: expected green, or expected red in TDD mode (R12)
   - strength (unit, R11): PIT on the subject; surviving mutants in clause scope flag a weak test
4. **Accept** — write test, update lock with provenance; or **report** ambiguity (R13) / failure without writing.
5. **Budget** — stop on token or cost limit; report spend (R19).

Output is a working-tree diff; in CI-bot mode it becomes a PR (R23).

### Agent SPI (R7)
Two adapter kinds behind one interface (`generate(request) → proposed file edits`):
- **Model adapters** — Testotter runs the loop itself and calls a raw model (Amazon Bedrock, Anthropic API, OpenAI, Azure OpenAI, Ollama).
- **Agent adapters** — delegate to an agent CLI (Claude Code, Kiro CLI, Copilot CLI, Codex CLI); Testotter still runs validation and guardrails on whatever comes back.

Adapters are configured per module; different agents can be used for generation and for review. Credentials come from a `CredentialProvider`; every call is checked by the `PolicyEnforcer` and recorded by the `AuditSink`.

### Lock & Provenance Store
One lock file per spec (`testotter/locks/<spec-path>.lock.json`) to minimize merge conflicts; one entry per clause:

```json
{
  "testotterLock": 1,
  "spec": "specs/payment/refund.md",
  "testClass": "com.acme.payment.RefundServiceSpecTest",
  "fixtureHash": "sha256:3c8e…",
  "clauses": {
    "REFUND-003": {
      "clauseHash": "sha256:9f2c…",
      "inputsHash": "sha256:51d0…",
      "test": "com.acme.payment.RefundServiceSpecTest#refundRejectedAfter30Days",
      "testHash": "sha256:a71e…",
      "assertedThenSteps": [2],
      "previousIds": [],
      "provenance": {
        "agent": "claude-code", "model": "…", "templateId": "junit-unit@1",
        "steeringHash": "sha256:44b0…", "generatedAt": "2026-12-19T10:40:00Z", "…": "…"
      },
      "review": { "verdict": "consistent", "clauseHash": "…", "testHash": "…" }
    }
  }
}
```

Illustrative and shortened; the normative format is LLD §11.1.

- `inputsHash` = effective steering + subject signature + support index + prompt template + pending flag (anything that would change the generated test).
- `testHash` is computed over the normalized AST (formatter-independent) of the test method; a class-level `fixtureHash` covers shared fixture code (fields, lifecycle methods, helpers), so hand edits there are detected too.

### Verifier (R5, R6, R21)
Pure, offline. Assigns each clause and each test a state and applies policy:

| State | Meaning | Default policy |
|-------|---------|----------------|
| `IN_SYNC` | clause, inputs and test hashes match the lock | pass |
| `MISSING_TEST` | clause has no managed test | fail (or `pending` in TDD mode) |
| `SPEC_CHANGED` | clause text changed since generation | fail |
| `INPUTS_CHANGED` | steering / subject signature / support index changed | warn (configurable to fail) |
| `TEST_EDITED` | managed test method, its shared fixture code (fields, lifecycle methods, helpers) or its location changed by hand | fail — "change spec, steering or support code" |
| `CLAUSE_REMOVED` | managed test whose clause no longer exists | fail (stale) |
| `RENAME_PENDING` | clause ID renamed (`renamed-from` marker), lock not yet migrated | fail — run `testotterLock` or `testotterGenerate` (no LLM call) |
| `DUPLICATE_TEST` | more than one managed test for one clause | fail |
| `ORPHAN_BASELINE` | unmanaged test present in baseline | warn |
| `ORPHAN_NEW` | unmanaged test not in baseline | fail — suggests `testotterAdopt` |
| `EXEMPT` | `@TestotterExempt(reason)` or excluded path | ignored, listed |
| `PENDING` | clause marked pending in the spec (ticket, until date); test missing, or red and annotated `@TestotterPending` (only if enabled) | pass until date, then fail |

Failure messages always name the fix:

```
Testotter: 2 problems
  TEST_EDITED  RefundServiceSpecTest#refundRejectedAfter30Days (REFUND-003)
               → change specs/payment/refund.md, steering, or support code; then ./gradlew testotterGenerate
  ORPHAN_NEW   PaymentServiceTest#refundTwiceIsRejected
               → add a clause, or ./gradlew testotterAdopt --test=PaymentServiceTest#refundTwiceIsRejected
```

### Coverage Engine + Reporters (R8)
Joins clauses, lock, test results (JUnit Platform Open Test Reporting), PIT results and verifier states.

| Level | Meaning |
|-------|---------|
| L0 Uncovered | no linked managed test |
| L1 Linked | managed test exists but is not passing in this build, not in sync, or pending |
| L2 Passing | linked and passing in this build |
| L3 Strong | passing + mutation-verified (unit) or assertion-lint clean (integration) |

Outputs:
- **HTML** — spec rendered with per-line highlighting, clause states, links to tests.
- **JSON** — machine-readable, for dashboards and the SpecGate join.
- **Cobertura XML** — each spec file is emitted as a "source", each clause line as a "line" (hit = L2+), `Then` lines as conditions. SonarQube, GitLab MR diffs and Codecov then show spec coverage directly on markdown files, with no custom UI.
- **Optional JaCoCo join** — per-clause production code coverage (via per-test sessions), enabling "code no clause reaches" in the traceability report.

### Semantic Reviewer (advisory)
LLM judges whether each test faithfully asserts its clause (missing `Then`, wrong value, over-mocking). Runs only where hashes changed; verdicts cached in the lock. Advisory by default (D4). A team can opt in to failing on a cached `inconsistent` verdict — the build still makes no LLM call.

### Importers (R9, D7)
All importers emit **draft specs** for review; tests follow through normal generation.

| Importer | Input | Output |
|----------|-------|--------|
| `openapi` | OpenAPI 3.x | integration specs per operation; clauses tagged with `operationId` |
| `interface` | Java interface / class signatures + Javadoc | unit specs |
| `implementation` | class with bodies (explicit opt-in) | unit specs, flagged "derived from implementation — verify intent" |
| `adopt` | existing (orphan) test | clause drafted from the test; test becomes managed after regeneration |

EvoMaster may be wrapped later as an OpenAPI importer source of edge cases.

### Language Adapter SPI (R22)

| Responsibility | Java adapter (Phase 1) |
|----------------|------------------------|
| Source model for context | JavaParser / compiled classes |
| Test codegen conventions | JUnit Jupiter, one method per clause, `@TestotterClause` |
| Prompt templates (versioned text resources) | `junit-unit@1`, `junit-integration@1` |
| AST normalization for hashing | JavaParser + google-java-format |
| Guardrail rules | Java-specific forbidden constructs |
| Result parsing | JUnit Platform Open Test Reporting XML (Gradle's JUnit XML names tests by display name, see LLD §13) |
| Strength check | PIT |
| Build integration | Gradle plugin (Maven in Phase 2) |

---

## Configuration and Gradle Integration

Configuration lives in `testotter.yaml` at the project root and is shared by every front end:

```yaml
testotter: 1
specs: [specs]
language: java
steering:
  packs: [io.github.testotter.steering:junit-core:1.+, io.github.testotter.steering:assertj:1.+]
  dirs: [testotter/steering]
agent:
  generate: { adapter: bedrock, settings: { model: "…", region: eu-west-1 } }
  budget: { maxCostUsd: 5 }
verify:
  inputsChanged: warn
  orphans: { baseline: testotter/baseline.json, failOnNew: true, exclude: ["**/arch/**"] }
coverage: { cobertura: true, minStrong: 0.8 }
extensions:
  enabled: [my-org-policy, my-org-audit]   # discovered on the classpath, enabled explicitly
```

The Gradle plugin reads `testotter.yaml` and lets the build override individual values with the DSL below:

```kotlin
plugins {
    id("io.github.testotter") version "0.1.0"
}

testotter {
    specs.from("specs")
    steering {
        packs.addAll("io.github.testotter.steering:junit-core:1.+", "io.github.testotter.steering:assertj:1.+", "io.github.testotter.steering:awaitility:1.+")
        dirs.from("testotter/steering")
    }
    agent {
        generate { adapter = "bedrock"; settings.putAll(mapOf("model" to "…", "region" to "eu-west-1")) }
        review   { adapter = "claude-code" }
        budget   { maxCostUsd = 5.0 }
    }
    verify {
        inputsChanged = Policy.WARN
        orphans { baseline = file("testotter/baseline.json"); failOnNew = true; exclude.add("**/arch/**") }
        pending { enabled = false }
    }
    coverage { cobertura = true; minStrong = 0.8 }
}
```

Illustrative and shortened; the normative DSL is LLD §16.3. It mirrors `testotter.yaml` one to one, so adapters are selected by ID and configured through `settings`.

Source sets:

| Source set | Content | Owner |
|------------|---------|-------|
| `src/testotterTest/java` | managed unit tests | Testotter (read-only) |
| `src/testotterIntegrationTest/java` | managed integration tests | Testotter (read-only) |
| `src/testotterSupport/java` | fixtures, builders, drivers, probes, assertions | Developer |
| `src/test/java` | hand-written tests (baselined, exempt, or to be adopted) | Developer |

Tasks:

| Task | Path | Purpose |
|------|------|---------|
| `testotterLint` | deterministic | spec schema and quality checks |
| `testotterVerify` | deterministic, in `check` | drift and orphan states |
| `testotterTest` / `testotterIntegrationTest` | deterministic | run managed tests (integration separately, needs environment) |
| `testotterCoverage` | deterministic | coverage reports + threshold |
| `testotterGenerate` | AI | generate / regenerate non-in-sync clauses |
| `testotterImpact` | deterministic | preview which clauses a steering/support change affects (R27) |
| `testotterReview` | AI, advisory | semantic consistency review |
| `testotterImport` / `testotterAdopt` | AI | draft specs from OpenAPI, code, or orphan tests |
| `testotterBaseline` | deterministic | record current orphans at onboarding |

---

## Workflows

### Authoring a new behaviour
```
Author edits spec → testotterLint → testotterGenerate (local or CI bot) → PR with spec + tests + lock
  → CI: check (testotterVerify + testotterTest + testotterCoverage) → review → merge
```

### Reacting to change

| Change | Verifier state | Action |
|--------|----------------|--------|
| Clause text edited | `SPEC_CHANGED` | `testotterGenerate` regenerates that clause only |
| Generated test edited by hand | `TEST_EDITED` | revert; move the change to spec / steering / support |
| Steering rule changed | `INPUTS_CHANGED` (many) | `testotterImpact` preview → batched regeneration PRs |
| Subject signature changed | `INPUTS_CHANGED` | regenerate affected clauses |
| Clause deleted | `CLAUSE_REMOVED` | `testotterGenerate` deletes the stale test |
| Hotfix test added in `src/test` | `ORPHAN_NEW` | `testotterAdopt` → clause drafted, reviewed, test becomes managed |

### Onboarding an existing project
1. `testotterBaseline` — all current tests become `ORPHAN_BASELINE`.
2. Write specs for new work; enforce from day one for new tests (D5).
3. Burn down the baseline with `testotterImport` / `testotterAdopt`; track the baseline size as a metric.

### Pipeline position
```
Commit → Build → testotterLint → testotterVerify → testotterTest → testotterCoverage ─┐
                                                                                      ├→ Deploy (staging) → testotterIntegrationTest → SpecGate → Promote
                                                     (optional) testotterReview ──────┘
```

---

## Relationship to SpecGate

Separate products that complement each other:

| | SpecGate | Testotter |
|--|----------|-------|
| Question | Which endpoints were hit? | Which specified behaviours are proven? |
| Evidence | Runtime access logs | Lock + test results |
| Contract | OpenAPI | Markdown specs |

Join point: clauses imported from OpenAPI carry `operationId`. A combined report can show, per endpoint: specified? clauses? tests passing? actually hit at runtime?

---

## Adopting Testotter in Private Environments

Organizations consume Testotter as published artifacts and extend it; they do not copy its source.

| Practice | Why |
|----------|-----|
| Import released artifacts through the organization's artifact mirror | Normal third-party intake; licence attribution handled by the package; one-line upgrades |
| Put all organization-specific behaviour in private extension artifacts (adapters, policy, audit, credentials, steering packs, build integration) | Clean boundary between public and private code; upgrades do not touch private code |
| Need a fix faster than upstream? Build a **private patch release** from the upstream tag (e.g. `1.4.2-private.1`), pin it, and drop it when the fix lands upstream | Same speed as editing a copy, without permanent divergence |
| Missing extension point? Propose it upstream; until then use a temporarily vendored, **unmodified** module with a recorded upstream version | Avoids cherry-picked copies that drift |
| Run each private extension against the TCK on every core upgrade | Detects SPI incompatibilities before rollout |

Copying small, stable snippets (with their licence headers) is acceptable; copying modules and modifying them in place is not.

---

## Phasing

| Phase | Scope |
|-------|-------|
| **1 — MVP (Java)** | Spec format + lint; layered steering + core steering packs; Java/JUnit Jupiter adapter; unit and integration levels with drivers/probes; **`testotter-spi` + TCK; `TestotterEngine`, `testotter.yaml`, CLI (JVM)**; Gradle plugin as a wrapper; lock + verifier + orphan baseline; coverage HTML/JSON/Cobertura; guardrails; **policy enforcer + audit sink**; agent adapters: Bedrock, Anthropic API, Claude Code CLI; budgets |
| **2 — Depth** | PIT strength (L3); semantic reviewer; importers (interface, OpenAPI) and `testotterAdopt`; `testotterImpact`; flake detection; Maven plugin; IntelliJ plugin (gutter links spec ↔ test); more agent adapters |
| **3 — Breadth** | Python/pytest, TypeScript (Vitest/Jest), Rust adapters; native-image CLI for non-JVM builds; SpecGate report join; JaCoCo per-clause join; non-technical authoring assistant |

---

## Considerations and Risks

| Risk | Mitigation |
|------|------------|
| LLM non-determinism causes churn on regeneration | Regenerate only non-in-sync clauses; one method per clause; stable naming; AST-normalized hashes |
| Generated tests encode current (buggy) behaviour | D9: no implementation bodies in context by default; TDD mode; semantic review |
| Steering quality decides adoption | Ship curated steering packs; steering rules with lint counterparts; impact preview |
| Hash false positives from formatting | Normalize spec text and test AST before hashing |
| Lock merge conflicts | One lock file per spec, sorted keys, deterministic JSON |
| Cost runaway on mass regeneration | Budgets per run; batching; caching by `inputsHash` |
| Code leaves the organization | Model allowlist, Bedrock / local model options, redaction, context allowlist |
| Weak or cheating tests | Deterministic guardrails + mutation testing; the agent cannot touch the verifier |
| Integration flakiness misread as drift | Separate task and coverage level; rerun/quarantine policy |
| Spec authoring discipline | Lint, templates, importers, `testotterAdopt` to lower the cost of writing clauses |

---

## Alternatives Considered

### Diffblue Cover (commercial)
Generates Java unit tests from bytecode using reinforcement learning, with some LLM augmentation.
- **Why not:** code-driven, not spec-driven; tests describe what the code does, not what it should do. No spec traceability or drift enforcement.

### Qodo Cover / TestGen-LLM (open source, AGPL)
LLM loop that keeps only tests which compile, pass and increase coverage; multi-model via LiteLLM.
- **Why not:** coverage-driven, no specs. Its generate → validate → filter loop informs Testotter's orchestrator.

### Cucumber / Gauge / Concordion (executable specifications)
Markdown or Gherkin specs bound to developer-written step code at runtime.
- **Why not:** runtime glue matching constrains wording and adds step-definition maintenance; assertions are hand-written. Testotter keeps their best idea (developer fixtures, D2) and generates plain JUnit instead (D3).

### Kiro, Spec Kit, Tessl, OpenSpec (spec-driven development)
Markdown specs and steering that guide agents to write code; tests are a by-product.
- **Why not:** focused on producing implementation; spec ↔ test consistency is requested in prompts, not enforced at build time.

### OpenFastTrace, reqstool (requirements traceability)
Annotation/ID-based tracing from requirements to tests with Gradle plugins.
- **Why not:** trace links only — no generation, no drift detection on test content. Candidates for interoperability (export Testotter clauses as trace items).

### EvoMaster (search-based API testing)
Generates JUnit tests from OpenAPI by fuzzing.
- **Why not as core:** no specs or steering; candidate as an edge-case source for the OpenAPI importer.

---

## Open Items

The seven original open items (core language, clause IDs, JUnit baseline, guardrails, prompt versioning, Cobertura mapping, distribution) are resolved as proposed decisions in LLD §2. Remaining:

1. Confirm the LLD proposed decisions (O1–O7).
2. Trademark clearance for "Testotter" (EUIPO / USPTO, classes 9 and 42) before any commercial distribution. Name, Maven group and plugin ID are settled: `io.github.testotter`, GitHub organization [Testotter](https://github.com/Testotter).
3. SPI stability promise: from which release `testotter-spi` follows strict semver (proposal: 1.0).

---

## References

- Diffblue Cover — https://www.diffblue.com/
- Qodo Cover — https://github.com/qodo-ai/qodo-cover
- TestSpark — https://github.com/JetBrains-Research/TestSpark
- Gauge — https://gauge.org/
- Concordion — https://concordion.org/
- Kiro — https://kiro.dev/
- Tessl — https://tessl.io/
- OpenFastTrace — https://github.com/itsallcode/openfasttrace
- reqstool — https://reqstool.github.io/reqstool/
- EvoMaster — https://github.com/WebFuzzing/EvoMaster
- PIT mutation testing — https://pitest.org/
- Awaitility — https://github.com/awaitility/awaitility

---

## Revision History

| Version | Date | Summary |
|---------|------|---------|
| 1.0 | 2026-12-19 | Initial design: requirements R1–R27, decisions D1–D9, architecture, verifier states, coverage levels, Gradle integration, phasing |
| 2.0 | 2026-12-19 | Open core: extension model and SPIs (R28–R30, D10–D12), `OtterEngine` + `otter.yaml` + CLI in Phase 1, policy enforcement and audit, module structure, adoption in private environments |
| 2.1 | 2026-12-20 | Product renamed Otter → Testotter ("Otter" is a registered trademark in software classes); Maven group and Gradle plugin ID `io.github.testotter`; package root `io.github.testotter`; module, task, configuration, annotation and file names prefixed `testotter`; lint rule codes OTL → TOL; error codes OTR → TOE |
| 2.2 | 2026-12-20 | Design review fixes (see LLD 2.2): fixture code and test location covered by drift detection; pending clauses declared in the spec; new verifier states `RENAME_PENDING` and `DUPLICATE_TEST`; L1 definition aligned with the LLD |
| 2.3 | 2026-12-25 | Design review round 2 (see LLD 2.3): `testotter-credentials-aws` module; lock and Gradle DSL examples aligned with the LLD (marked illustrative); `inputsHash` lists prompt template and pending flag; prompt templates owned by the language adapter |
| 2.4 | 2026-12-26 | Test results come from JUnit Platform Open Test Reporting XML instead of JUnit XML (see LLD 2.25) |
| 2.5 | 2027-01-01 | Test method names come from the clause titles (see LLD 2.67, T10.10) |
