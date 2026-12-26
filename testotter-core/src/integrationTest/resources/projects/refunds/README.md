# Fixture project `refunds`

A small project for tests of the deterministic pipeline (plan T4.4, LLD §20): one unit spec with two
clauses, repo steering, a lock file that matches the managed tests, a baseline with one hand-written
test, support code and main sources. Every clause is `IN_SYNC`.

Tests copy this directory before changing it. After an intended change of the spec, steering,
managed tests, support code or main sources, update the hashes in the lock file to the values that
`PipelineIntegrationTest.theFixtureLockMatchesTheCurrentHashes` reports on failure.
