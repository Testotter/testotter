# Security Policy

## Supported Versions

Testotter has not been released yet. Until 1.0, only the latest minor release receives security fixes.

| Version              | Supported          |
| -------------------- | ------------------ |
| latest 0.x minor     | :white_check_mark: |
| older 0.x releases   | :x:                |
| unreleased `main`    | best effort        |

From 1.0 on, this table will list the supported release lines explicitly.

## Reporting a Vulnerability

**Please do not report security issues in public issues, pull requests or discussions.**

Report privately through GitHub: open the **Security** tab of this repository and choose **Report a vulnerability**. Please include:

- the affected component (core, CLI, Gradle plugin, agent adapter, steering pack) and version or commit;
- steps to reproduce, ideally with a minimal spec, steering file or project;
- the impact you observed or expect.

### What to expect

Testotter is maintained by a small team, so timelines are targets, not guarantees:

| Step | Target |
| ---- | ------ |
| Acknowledgement of your report | within 5 business days |
| Initial assessment (accepted or declined, with reasons) | within 14 days |
| Fix or mitigation for accepted reports | within 90 days, coordinated with you |

We will keep you updated at least every 14 days until the report is resolved. Accepted vulnerabilities are published as GitHub Security Advisories (with a CVE where applicable), and reporters are credited unless they prefer otherwise. Please give us the chance to release a fix before disclosing details publicly.

## Scope

Testotter sends specifications, steering and selected source code to LLM providers, runs generated tests and enforces results in the build. Reports in these areas are especially welcome:

- **Data leaving the machine:** secrets or files outside the context allowlist reaching an LLM provider (redaction or `ContextPolicy` bypass).
- **Credentials:** API keys or cloud credentials appearing in logs, reports, lock files or audit records.
- **Guardrail and policy bypass:** generated code writing outside managed test sources, disabling tests, or a `PolicyEnforcer` decision being skipped, including through prompt injection in specs, steering files or source code.
- **Build-time guarantees:** the deterministic path (`verify`, `coverage`, `check`) making network calls or loading generation code.
- **Process and file handling:** command injection in CLI agent adapters, path traversal in spec, lock or report paths.
- **Supply chain:** problems with published artifacts, the Gradle plugin, or the release workflow.

Out of scope:

- vulnerabilities in LLM providers, agent CLIs or other third-party services themselves (please report those to the vendor);
- the behaviour of tests in the environment where you run them — test environments are the user's responsibility;
- the quality or correctness of model output that stays within guardrails and policy;
- private extensions maintained outside this repository.
