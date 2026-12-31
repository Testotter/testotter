---
id: acme-conventions
title: Acme test conventions
rules:
  - id: acme.no-internal-hosts
---
Reach Acme environments only through the drivers and probes of the support code. Never write an
Acme internal host (`*.acme.internal`) into a test; guardrail X-ACME-001 rejects it.

Use the known-good data of the support code (customer, order and account IDs) instead of inventing
values, and never copy customer IDs from production data.
