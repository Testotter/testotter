---
id: assertj
title: AssertJ assertions
appliesTo: [unit, integration]
rules:
  - id: assertj.no-hamcrest
    lint: { forbidImport: "org.hamcrest.*" }
  - id: assertj.no-junit-asserts
    lint: { forbidCall: "org.junit.jupiter.api.Assertions.assert*" }
---
Use AssertJ for every assertion (`import static org.assertj.core.api.Assertions.assertThat;`). Do not use Hamcrest or the JUnit `Assertions.assert*` methods.

- Start each assertion with `assertThat(actual)` and chain the expectations.
- Exceptions: `assertThatThrownBy(() -> ...).isInstanceOf(...).hasMessageContaining(...)`, or `assertThatExceptionOfType(...)`.
- Collections: `containsExactly`, `containsExactlyInAnyOrder`, and `extracting(...)` with `tuple(...)` instead of reading elements by index.
- Objects: `extracting` or `satisfies` for several properties, `usingRecursiveComparison()` for whole-object equality.
- Decimals: `isEqualByComparingTo("10.00")`, because `isEqualTo` also compares the scale.
- Use `assertSoftly` when one `Then` step checks several independent values, so a failure reports all of them.
- Add `as("...")` only when the failure message would otherwise not explain what was checked.
