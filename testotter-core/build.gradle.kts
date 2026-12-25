plugins {
    id("testotter.publishing")
}

description = "Testotter deterministic core: parser, lint, steering, lock, verifier, coverage, reporters."

dependencies {
    api(project(":testotter-model"))
    api(project(":testotter-spi"))
}

testotterCoverageGate {
    minLine = 0.85
}
