---
id: assertj
title: AssertJ assertions
appliesTo: [unit, integration]
rules:
  - id: assertj.no-junit-asserts
    lint: { forbidCall: "org.junit.jupiter.api.Assertions.assert*" }
---
Use AssertJ (`assertThat`) for all assertions.
