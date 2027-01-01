# Testotter documentation

## Use Testotter

- [Getting started](getting-started.md): the manual workflow with Gradle and the CLI.
- [Generating tests](generating-tests.md): agents, generation, outcomes.
- [Spec format](spec-format.md): front matter, clauses, steps, tables, markers.
- [Steering](steering.md): rule sets, lint checks, layers, packs.
- [Drivers, probes and fixtures](drivers-and-probes.md): integration specs.
- [Configuration](configuration.md): every `testotter.yaml` key, the Gradle DSL, CLI options, credentials.
- [Lint and guardrail rules](rules.md): every `TOL` and `G` rule.
- [Error codes](errors.md): every `TOE` code with its fix.
- [FAQ](faq.md).

Example projects: [getting-started](../examples/getting-started), [payments-unit](../examples/payments-unit) and [payments-integration](../examples/payments-integration).

## Extend and adopt

- [Writing an extension](extensions.md): the SPIs and their TCK contracts.
- [Adopting Testotter in private environments](private-environments.md): mirrors, private extensions, policy, audit, upgrades.
- [Sample private extension](../examples/sample-extension).

## Design

- [High-level design](HLD.md): why.
- [Low-level design](LLD.md): what, normative.
- [Implementation and distribution plan](implementation-plan.md).
