# Spec format

A spec is a Markdown file that describes behaviour as **clauses**. Each clause has a stable ID and becomes one managed test. This page is the reference for writing specs; the normative definition is [LLD §5](LLD.md#5-spec-format-normative), and [Lint and guardrail rules](rules.md) lists every check.

```markdown
---
testotter: 1
level: unit
subject: com.acme.payment.RefundService
idPrefix: REFUND
---
# Refunds

A refund returns money to the customer's original payment method.

## REFUND-001 Full refund inside the window
- Given an order paid 10 days ago
- When a refund of the full amount is requested
- Then the full amount is refunded
- And the order is marked as refunded

## REFUND-002 Refund amount validation
- Given an order of 100.00 EUR
- When a refund of <amount> is requested
- Then the refund is <outcome>

| amount | outcome  |
|--------|----------|
| 0.00   | rejected |
| 50.00  | accepted |
| 100.01 | rejected |

> impl: use RefundService.refund(orderId, amount) and check the returned RefundResult
```

## Files

- Specs live below the `specs` roots of the [configuration](configuration.md) (default `specs/`), as `**/*.md`.
- A Markdown file without the front matter key `testotter:` is not a spec, so README files can sit next to specs.
- Specs are read as UTF-8. Paths in lock files and reports are relative to the project, with `/`.

## Front matter

The YAML block between the first two `---` lines.

| Key | Type | Required | Meaning |
|-----|------|----------|---------|
| `testotter` | integer | yes | format version, `1` |
| `level` | `unit` or `integration` | yes | unit: one class in isolation; integration: a running system through a driver |
| `subject` | class name | unit specs | fully qualified name of the class or interface under test |
| `driver` | string | integration specs | name of the `@TestotterDriver` that acts on the system ([Drivers, probes and fixtures](drivers-and-probes.md)) |
| `probes` | list | no | names of `@TestotterProbe` classes that observe the system |
| `fixtures` | list | no | names of `@TestotterFixtures` classes with known-good test data |
| `steering` | list | no | rule-set IDs added for this spec, including optional ones ([Steering](steering.md)) |
| `tags` | list | no | free labels for filtering and reports |
| `environment` | string | no | free text; CI can use it to select specs |
| `testClass` | class name | no | the managed test class; default `<subject>SpecTest` for unit specs, and for integration specs a name derived from `generate.integrationPackage` and the spec path |
| `idPrefix` | string | no | prefix of new clause IDs assigned by `lint --fix` |
| `contextBodies` | boolean | no | `true` sends the subject's method bodies to the agent, not just its signatures (unit specs only); the lock records it |
| `pending` | `{ticket, until}` | no | marks every clause of the spec as pending (see below) |

Lint warns about unknown keys (TOL010) and about keys that do nothing at the spec's level (TOL014); invalid values are errors (TOL013).

## Clauses

A clause starts at a level-2 heading with an ID and a title, and ends before the next level-1 or level-2 heading:

```markdown
## REFUND-003 Refund rejected after 30 days
```

- **ID:** an upper-case letter, then 1–15 upper-case letters or digits, a `-` and 3–5 digits: `REFUND-003`, `PAY2-10001`. IDs are unique in the module (TOL002) and never change: renaming a clause's title is fine, but a new ID is a new clause (see [renames](#renames)).
- **Title:** free text. It becomes the test's `@DisplayName("<ID> <title>")` and its method name (see [below](#test-method-names)).
- A level-2 heading without an ID is an error (TOL001); `testotter lint --fix` adds the next free ID.
- Level-3 and deeper headings stay inside the clause.
- Text before the first clause (the `#` title, an introduction) is for readers. It is not part of any clause, and the agent does not see it: put what a test needs into the clause.

### Test method names

A generated test method is named after its clause title, in lower camel case:

| Clause | Method |
|--------|--------|
| `## REFUND-001 Full refund` | `fullRefund` |
| `## PAYINT-001 A captured payment publishes a PaymentCaptured event` | `aCapturedPaymentPublishesAPaymentCapturedEvent` |
| `## API-001 HTTP error returns 404` | `httpErrorReturns404` |
| `## REFUND-003 30 days after delivery` | `refund30DaysAfterDelivery`: a name that would start with a digit, or is a Java keyword (`New` → `refundNew`), gets the ID prefix |
| `## REFUND-008 ???` | `refund008`: a title without letters or digits gives the ID |

- Words are split at every character that is not a letter or a digit; letters beyond ASCII are kept.
- Two clauses of a spec whose titles give the same name are lint error [TOL016](rules.md#tol016-duplicate-test-method-name).
- Changing a title changes the clause (`SPEC_CHANGED`), so the regenerated test gets the new name. Tests generated before release 0.3 keep their names until their clause is regenerated.

### Steps

A line that starts with `Given`, `When`, `Then`, `And` or `But` (any case, optionally after a list marker `-`, `*` or `1.`) is a step. `And` and `But` take the kind of the step above them, so an `And` after a `Then` is an outcome to assert. Other lines of the clause are prose: they give context but are not steps.

- Every clause needs a `Then` step or an example table (TOL003).
- Give timing a bound: `within 10 seconds`, not `eventually` (TOL004).
- Keep a clause short: more than 25 steps is a warning (TOL008). One clause is one test.

### Example tables

The first table of a clause lists examples: the header row names the parameters and each row is one invocation of a parameterized test. Header names must be identifiers (TOL009). Leave a blank line before the table, as in any Markdown document; otherwise it continues the list above it.

### Implementation notes

Blockquote lines starting with `> impl:` are hints for the agent, such as which method to call. They are added to the steering of that clause ([Steering](steering.md#layers)).

## Markers

HTML comments inside a clause. They are invisible when the Markdown is rendered.

### Renames

To change a clause ID without losing its test and lock entry:

```markdown
## REFUND-010 Refund rejected after 30 days
<!-- testotter:renamed-from REFUND-003 -->
```

Until it is migrated, `verify` reports `RENAME_PENDING`. Run `./gradlew testotterLock --spec=specs/refund.md` (or `testotter lock --spec …`, or generate): the lock entry moves to the new ID and records the old one, and the test's `@TestotterClause` and `@DisplayName` are rewritten, without an agent call. The marker may then be removed: lint warns about a completed rename and `lint --fix` removes the marker (TOL012). An old ID that the lock does not know is an error (TOL007).

### Pending clauses

A clause whose behaviour is specified but not implemented yet:

```markdown
## REFUND-011 Partial refunds of discounted items
<!-- testotter:pending ticket=PAY-123 until=2027-03-31 -->
```

- `ticket` is free text and must not be empty; `until` is a `YYYY-MM-DD` date (TOL020). Values may be in double quotes.
- The front matter `pending: { ticket: PAY-123, until: 2027-03-31 }` marks every clause of the spec; a clause marker wins over it.
- Pending has an effect only with `verify.pending.enabled: true`. Then the clause is `PENDING` through `until` (inclusive, UTC), with or without a test, and fails verification afterwards.
- `testotterGenerate --tdd` generates a failing (red) test for a pending clause, annotated `@TestotterPending`. Gradle runs those tests in `testotterPendingTest`, which never fails the build.
- When the marker is removed, the clause becomes `INPUTS_CHANGED`; generation removes `@TestotterPending`, runs the test and locks it if it passes.

## What counts as a change

Each clause has a `clauseHash`. When it changes, `verify` reports `SPEC_CHANGED` until the test is updated and locked again. The hash covers the title, the steps, the prose, the table and the implementation notes, after normalisation:

| Does not change the hash | Changes the hash |
|---|---|
| indentation, runs of spaces, trailing spaces, blank lines | any word, number or punctuation |
| `-` versus `*` list markers | the order of steps or table rows |
| `Given` versus `given` (the step keyword only) | the case of any other word |
| table alignment and the delimiter row | a table cell |
| the clause ID (a rename) and rename or pending markers | wrapping a paragraph onto different lines |

## Integration specs

An integration spec names a driver instead of a subject:

```markdown
---
testotter: 1
level: integration
driver: payments-api
probes: [payment-events]
fixtures: [payment-data]
---
```

The driver, probes and fixtures are classes you write in `src/testotterSupport/java`. See [Drivers, probes and fixtures](drivers-and-probes.md), and [`examples/payments-integration`](../examples/payments-integration) for a complete project.
