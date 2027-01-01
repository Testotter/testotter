# Lint and guardrail rules

Testotter checks your work in two places:

- **Lint rules** (`TOLnnn`) check specs before anything else runs: `./gradlew testotterLint` (part of `check`) or `testotter lint`. An error fails the task; a warning is only reported. Lint never calls an agent.
- **Guardrails** (`Gnnn`) check every test an agent generates, before it is compiled ([Generating tests](generating-tests.md)). A violation is fed back to the agent, which gets another attempt (`agent.maxAttempts`, default 3). A test that still violates a guardrail is not written.

Both rule sets are built in and cannot be disabled. Extensions can add guardrails of their own, with IDs `X-<org>-NNN` ([Writing an extension](extensions.md#guardrailrule)). The normative definitions are in [LLD §6](LLD.md#6-lint-iogithubtestottercorelint) and [§10.4](LLD.md#104-guardrails-deterministic-guardrailrule-spi).

`testotter lint` prints one line per finding, `<path>:<line>: <error|warn> <rule> <message>`, and `build/testotter/lint/lint.json` lists them all. `testotter lint --fix` applies the automatic fixes of TOL001 and TOL012 in place and changes no other byte of the file.

## Lint rules

### TOL001 Heading without a clause ID

**Severity:** error · **Auto-fix:** yes

Every level-2 heading (`## …`) of a spec must start with a clause ID such as `REFUND-001` ([Spec format](spec-format.md#clauses)). Headings inside fenced code blocks are ignored.

The fix assigns the next free number. The prefix is the front matter `idPrefix`, else the prefix most clauses of the spec use, else the file name in upper case (`refund.md` → `REFUND`). The number is one more than the highest number the prefix has in any spec or lock file of the module, renamed IDs included, so a fixed ID is never reused. No fix is offered when no valid prefix results (`1.md`) or the heading is empty.

### TOL002 Duplicate clause ID

**Severity:** error

A clause ID is unique in the module, across all specs. Every repetition after the first is reported and names the first occurrence. Give the clause a new ID; if it was a copy of the first clause, delete it.

### TOL003 Clause without an observable outcome

**Severity:** error

A clause needs at least one `Then` step or an example table, because there is nothing to assert otherwise.

### TOL004 Vague timing

**Severity:** warn

`quickly`, `soon` or `eventually` in a step without a bound in the same step. Add one: `Then the event appears within 10 seconds`. A bound is a number with a time unit (`ms`, `s`, `seconds`, `min`, `h`, `days`, …).

### TOL005 Unit spec without a subject

**Severity:** error

A unit spec names the class under test in `subject`, and the class must exist in the main sources or on the compile class path.

### TOL006 Unknown driver, probe or fixtures

**Severity:** error

An integration spec names a `driver`, and optionally `probes` and `fixtures`. Each name must belong to a class in the support sources with `@TestotterDriver`, `@TestotterProbe` or `@TestotterFixtures` ([Drivers, probes and fixtures](drivers-and-probes.md)). A probe or fixtures name listed twice is reported too.

### TOL007 Unknown rename source

**Severity:** error

A `<!-- testotter:renamed-from OLD-ID -->` marker must name an ID that the spec's lock file knows, as a lock key or as a previous ID. A malformed marker is reported by this rule as well.

### TOL008 Clause too long

**Severity:** warn

More than 25 `Given`/`When`/`Then`/`And`/`But` steps in one clause (prose lines do not count). Split the clause: each clause becomes one test, and a test that checks many things is hard to read and to fix.

### TOL009 Invalid table header

**Severity:** error

The header cells of an example table become parameter names of a parameterized test, so each must be an identifier: `[A-Za-z_][A-Za-z0-9_]*`.

### TOL010 Unknown front matter key

**Severity:** warn

A front matter key that the [spec format](spec-format.md#front-matter) does not define, usually a typo. Nested keys are reported with dots, such as `pending.owner`.

### TOL011 Unknown steering rule set

**Severity:** error

The spec's `steering:` list names a rule set that no steering layer defines ([Steering](steering.md)). Optional rule sets count as defined.

### TOL012 Completed rename

**Severity:** warn · **Auto-fix:** yes

A `renamed-from` marker whose rename has been migrated: the lock entry already lists the old ID. The fix removes the marker.

### TOL013 Invalid front matter or marker

**Severity:** error

The front matter is not valid: YAML syntax, no closing `---`, a missing `testotter` or `level`, a wrong type or value, a duplicate key. An unknown `<!-- testotter:… -->` marker is reported here too. Problems that another rule covers (TOL005, TOL006, TOL020) are reported by that rule instead.

### TOL014 Key without effect

**Severity:** warn

A front matter key that does nothing at the spec's level: `driver`, `probes` and `fixtures` on a unit spec, `subject` and `contextBodies` on an integration spec.

### TOL015 No test class name

**Severity:** error

An integration spec needs a managed test class name. Set `testClass` in the front matter, or `generate.integrationPackage` in the [configuration](configuration.md); then each directory below the spec root and the file name must give valid Java names (`specs/shipments/shipment-api.md` → `shipments.ShipmentApiSpecTest`). A directory such as `my-dir` or a file such as `2fa.md` does not.

### TOL016 Duplicate test method name

**Severity:** error

Each clause's test method is named after its title, in lower camel case: `## REFUND-001 Full refund` → `fullRefund`. Two clauses of a spec whose titles give the same name, such as `Full refund` and `Full-refund`, would collide, so the later one is reported. `generate` refuses such a spec too ([`TOE-909`](errors.md#toe-909)). Give the clauses different titles.

### TOL020 Invalid exemption or pending marker

**Severity:** error

- `@TestotterExempt` with an empty reason;
- `@TestotterPending`, a pending marker or the front matter `pending` with an empty ticket or an `until` that is not a `YYYY-MM-DD` date.

Lint checks the spec parts. The language adapter finds the annotation problems in test code, but release 0.2 does not report them yet; an exemption with an empty reason still exempts the test.

## Guardrails

The guardrails apply to unit and integration tests alike. The messages below are what the agent receives as feedback, numbered, with the line where the rule has one.

### G001 Planned file only

The answer writes exactly the planned managed test class: the path is below the managed test source root, the package matches the directories, and the top-level class has the file's name. Source that does not parse is reported here.

### G002 No skipped tests

No `@Disabled`, `@Ignore`, `@Enabled…`/`@Disabled…` conditions, and no JUnit or AssertJ assumptions (`assumeTrue`, `assumingThat`, …): a generated test always runs.

### G003 No swallowed exceptions

No empty `catch` block, and no `catch (Throwable | Exception | RuntimeException)` without a rethrow or an assertion. Use `assertThatThrownBy` or `assertThrows` for expected exceptions.

### G004 No sleeping

No `Thread.sleep` or `TimeUnit.….sleep`. Wait for an outcome with Awaitility instead.

### G005 Bounded timeouts

Every timeout has a literal bound of at most `generate.maxTimeoutSeconds` (default 30): `@Timeout`, `assertTimeout`, Awaitility `atMost`/`timeout`/`waitAtMost` and Mockito `timeout`. A bound that is not a literal cannot be checked and is a violation.

### G006 Every test asserts

Each test method calls at least one assertion in its own body: `assert…`, `fail`, Mockito `verify…`, BDD `then`, Awaitility `until…`.

### G007 Clause annotations

Each target clause has exactly one test method with `@TestotterClause("<ID>")`, named after the clause title ([Spec format](spec-format.md#test-method-names)), and the class has `@TestotterSpec("<spec path>")`.

### G008 No reflection

No `setAccessible`, `getDeclaredField`, `getDeclaredMethod`, `getDeclaredConstructor` (and their plural forms), and no imports from `java.lang.reflect` or `java.lang.invoke`. Tests use the public API.

### G009 Asserted steps

The answer's `assertedThenSteps` lists every `Then` step of the clause, and `And`/`But` steps that follow a `Then`, exactly once. This is how coverage knows that every outcome is asserted.

### G010 Known types only

Every type the test refers to is in the JDK, a test library (JUnit, AssertJ, Mockito, Awaitility, Hamcrest, opentest4j, `testotter-junit`), declared in the test, or part of the API the agent was shown: the subject, or the driver, probes and fixtures, and the support code. An on-demand import (`import com.acme.*;`) of another package is a violation. This keeps the agent from inventing classes or reaching into internals.

### G011 Generated header

The file starts with `// Generated by Testotter from <spec path>. DO NOT EDIT.`

### G012 Steering lint rules

The lint checks of the effective [steering](steering.md#lint-checks): `forbidImport`, `forbidCall`, `forbidAnnotation`, `requireImport` and `maxTimeoutSeconds`. The message names the steering rule, for example `steering rule assertj.no-hamcrest forbids the import org.hamcrest.Matchers`.
