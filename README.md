# Testotter

[![CI](https://github.com/Testotter/testotter/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/Testotter/testotter/actions/workflows/ci.yml?query=branch%3Amain)
[![Quality Gate Status](https://sonarcloud.io/api/project_badges/measure?project=Testotter_testotter&metric=alert_status)](https://sonarcloud.io/summary/new_code?id=Testotter_testotter)
[![Coverage](https://sonarcloud.io/api/project_badges/measure?project=Testotter_testotter&metric=coverage)](https://sonarcloud.io/summary/overall?id=Testotter_testotter)
[![Maven Central](https://img.shields.io/maven-central/v/io.github.testotter/testotter-core)](https://central.sonatype.com/namespace/io.github.testotter)
[![License](https://img.shields.io/github/license/Testotter/testotter)](LICENSE)
[![Java 21](https://img.shields.io/badge/Java-21-blue)](docs/LLD.md)

**Spec-driven test generation.** Describe behaviour as markdown specs, describe how tests should be written as steering, and let an LLM agent generate JUnit tests. A deterministic build-time gate then keeps specs and tests in sync and reports spec coverage per clause and per line (Cobertura-compatible).

> Status: release 0.3: the manual workflow, generation with LLM agents at the unit and integration levels, and the steering packs on Maven Central. See [Getting started](docs/getting-started.md) and [Generating tests](docs/generating-tests.md).

## Use it

Requirements: JDK 21 or newer. With Gradle: Gradle 8.10 or newer, and Gradle itself must run on JDK 21 or newer, because the published modules target Java 21.

```kotlin
// build.gradle.kts (Gradle Plugin Portal)
plugins {
    id("io.github.testotter") version "0.3.0"
}
```

The plugin adds JUnit Jupiter and `io.github.testotter:testotter-junit:0.3.0` to the managed test source sets. Without Gradle, add `testotter-junit` (Maven Central) to your tests yourself, and use the CLI from [GitHub Releases](https://github.com/Testotter/testotter/releases). See [Getting started](docs/getting-started.md) for the full workflow.

## How it works

1. **Specs** (`specs/**/*.md`): behaviours as clauses with stable IDs (`REFUND-003`) in Given/When/Then style.
2. **Steering** (`testotter/steering/*.md`): layered rules for how tests are written (frameworks, assertion style, patterns), with deterministic lint counterparts.
3. **Generation** (`testotter generate` / `./gradlew testotterGenerate`): a pluggable agent writes one test per clause; guardrails, compilation and test runs validate it.
4. **Verification** (`testotter verify` / `./gradlew check`): hash-locked tests; a hand-edited test, a changed spec or a new untraced test fails the build. **The build never calls an LLM.**
5. **Coverage**: L0–L3 per clause, as HTML, JSON and Cobertura XML.

Phase 1 targets Java + JUnit Jupiter + Gradle, with a CLI for other build systems. Python, TypeScript and Rust follow through language adapters.

## Building Testotter

Requires JDK 21.

```
./gradlew build
```

Contributors and coding agents: see [AGENTS.md](AGENTS.md).

## Documentation

- [Getting started](docs/getting-started.md) and [Generating tests](docs/generating-tests.md)
- Reference: [spec format](docs/spec-format.md), [steering](docs/steering.md), [drivers, probes and fixtures](docs/drivers-and-probes.md), [configuration](docs/configuration.md), [lint and guardrail rules](docs/rules.md), [error codes](docs/errors.md), [FAQ](docs/faq.md)
- Example projects: [payments-unit](examples/payments-unit) (unit level, private extension) and [payments-integration](examples/payments-integration) (drivers, probes, fixtures, LocalStack)
- [Writing an extension](docs/extensions.md) and [adopting Testotter in private environments](docs/private-environments.md)
- [Changelog](CHANGELOG.md)
- [High-level design](docs/HLD.md), [low-level design](docs/LLD.md) and the [implementation & distribution plan](docs/implementation-plan.md)
- [All documentation](docs/README.md)

![Architecture](docs/images/testotter-architecture.png)

## License

[Apache License 2.0](LICENSE)
