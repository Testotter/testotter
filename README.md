# Testotter

[![CI](https://github.com/Testotter/testotter/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/Testotter/testotter/actions/workflows/ci.yml?query=branch%3Amain)
[![Quality Gate Status](https://sonarcloud.io/api/project_badges/measure?project=Testotter_testotter&metric=alert_status)](https://sonarcloud.io/summary/new_code?id=Testotter_testotter)
[![Coverage](https://sonarcloud.io/api/project_badges/measure?project=Testotter_testotter&metric=coverage)](https://sonarcloud.io/summary/overall?id=Testotter_testotter)
[![Reliability Rating](https://sonarcloud.io/api/project_badges/measure?project=Testotter_testotter&metric=reliability_rating)](https://sonarcloud.io/summary/overall?id=Testotter_testotter)
[![Security Rating](https://sonarcloud.io/api/project_badges/measure?project=Testotter_testotter&metric=security_rating)](https://sonarcloud.io/summary/overall?id=Testotter_testotter)
[![Maintainability Rating](https://sonarcloud.io/api/project_badges/measure?project=Testotter_testotter&metric=sqale_rating)](https://sonarcloud.io/summary/overall?id=Testotter_testotter)
[![Maven Central](https://img.shields.io/maven-central/v/io.github.testotter/testotter-core)](https://central.sonatype.com/namespace/io.github.testotter)
[![License](https://img.shields.io/github/license/Testotter/testotter)](LICENSE)
[![Java 21](https://img.shields.io/badge/Java-21-blue)](docs/LLD.md)

**Spec-driven test generation.** Describe behaviour as markdown specs, describe how tests should be written as steering, and let an LLM agent generate JUnit tests. A deterministic build-time gate then keeps specs and tests in sync and reports spec coverage per clause and per line (Cobertura-compatible).

> Status: release 0.1, the manual, verify-only workflow. Generation with LLM agents follows in 0.2. See [Getting started](docs/getting-started.md).

## How it works

1. **Specs** (`specs/**/*.md`): behaviours as clauses with stable IDs (`REFUND-003`) in Given/When/Then style.
2. **Steering** (`testotter/steering/*.md`): layered rules for how tests are written (frameworks, assertion style, patterns), with deterministic lint counterparts.
3. **Generation** (`testotter generate` / `./gradlew testotterGenerate`): a pluggable agent writes one test per clause; guardrails, compilation and test runs validate it.
4. **Verification** (`testotter verify` / `./gradlew check`): hash-locked tests; a hand-edited test, a changed spec or a new untraced test fails the build. **The build never calls an LLM.**
5. **Coverage**: L0–L3 per clause, as HTML, JSON and Cobertura XML.

Phase 1 targets Java + JUnit Jupiter + Gradle, with a CLI for other build systems. Python, TypeScript and Rust follow through language adapters.

## Building

Requires JDK 21.

```
./gradlew build
```

Contributors and coding agents: see [AGENTS.md](AGENTS.md).

## Documentation

- [Getting started](docs/getting-started.md)
- [Writing an extension](docs/extensions.md)
- [Changelog](CHANGELOG.md)
- [High-level design](docs/HLD.md)
- [Low-level design](docs/LLD.md)
- [Implementation & distribution plan](docs/implementation-plan.md)

![Architecture](docs/images/testotter-architecture.png)

## License

[Apache License 2.0](LICENSE)
