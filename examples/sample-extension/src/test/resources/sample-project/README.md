# Sample project

A small unit project for the acceptance test of the Acme sample extension (plan T10.6). The test
copies it, writes a `testotter.yaml` that enables the extensions, and runs the installed
`testotter` CLI with the extension JAR in `--extensions-dir`. The subject's Javadoc holds an Acme
customer ID, which the `acme-redaction` policy redacts. The scripted agent answers
`cannot_implement`, so no class is written.
