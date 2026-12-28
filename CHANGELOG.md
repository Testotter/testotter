# Changelog

Notable changes per release. The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/). Versions follow [Semantic Versioning](https://semver.org/). Before 1.0, `testotter-spi` and `testotter-tck` may change in a minor release, and every SPI change is listed here.

The release workflow publishes the section of the tagged version as the release notes. Its heading must be `## [<version>] - <YYYY-MM-DD>`.

## [0.1.0] - unreleased

First release: the manual workflow, verify only, no AI. See [docs/getting-started.md](docs/getting-started.md).

### Added

- **Specs:** Markdown specs with clauses and stable IDs, lint with auto-fix (`TOL001`), clause hashing and rename markers.
- **Steering:** layered steering files with lint counterparts; repository steering and steering packs.
- **Java and JUnit:** test discovery, `testHash` and `fixtureHash`, support index. `io.github.testotter:testotter-junit` annotations (`@TestotterSpec`, `@TestotterClause`, `@TestotterPending`).
- **Lock and verify:** lock files with manual provenance; the verifier states (`IN_SYNC`, `MISSING_TEST`, `SPEC_CHANGED`, `TEST_EDITED`, `INPUTS_CHANGED`, `RENAME_PENDING`, pending tests and more) with policies; the baseline of hand-written tests.
- **Coverage:** clause coverage L0–L3 from JUnit Open Test Reporting results, as JSON, Cobertura XML and HTML; report sinks.
- **Engine and configuration:** `testotter.yaml`, extension discovery and versioning, credentials, policy and audit SPIs; `TOE-xxx` error codes ([docs/errors.md](docs/errors.md)).
- **CLI:** `lint`, `verify`, `coverage`, `baseline`, `lock`, `impact`, `config`, distributed as a zip/tar on GitHub Releases.
- **Gradle plugin `io.github.testotter`:**
  - managed source sets `testotterTest`, `testotterIntegrationTest` and `testotterSupport`;
  - the `testotter { }` DSL;
  - `testotterLint`, `testotterVerify` and `testotterCoverage` in `check`;
  - `testotterBaseline`, `testotterLock` and `testotterImpact`.
- **Extensions:** `testotter-spi` 0.1 and the compatibility kit `testotter-tck` ([docs/extensions.md](docs/extensions.md)).
- **In the repository, not published yet:** the agent adapters for generation in release 0.2, `scripted`, `anthropic` and `bedrock`, and the `aws` credential provider.
- **Artifacts:**
  - on Maven Central: `testotter-model`, `testotter-spi`, `testotter-tck`, `testotter-core`, `testotter-engine`, `testotter-lang-java` and `testotter-junit`;
  - on the Gradle Plugin Portal: the plugin `io.github.testotter`.
