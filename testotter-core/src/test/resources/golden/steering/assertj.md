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
