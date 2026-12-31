---
id: payments
title: Payments conventions
appliesTo: [unit, integration]
---
Build payments with the `Payments` helpers of the support code. Compare amounts (`Money.amount()`)
with `isEqualByComparingTo`, never with `isEqualTo`, because `100.0` and `100.00` are the same
amount.
