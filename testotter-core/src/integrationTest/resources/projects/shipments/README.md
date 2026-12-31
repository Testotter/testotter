# Fixture project `shipments`

A small project for tests of the integration level in the deterministic pipeline (plan T10.1,
T10.2, LLD §9.4, §10.2): one integration spec with a driver, a probe and a fixtures class, a second
fixtures class that no spec uses, support code, main sources, a managed integration test and a lock
file that matches it. The clause is `IN_SYNC`.

Tests copy this directory before changing it. After an intended change of the spec, the managed
test or the support code, update the hashes in the lock file to the values that
`IntegrationLevelPipelineTest.theFixtureLockMatchesTheCurrentHashes` reports on failure.
