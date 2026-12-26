plugins {
    id("testotter.publishing")
}

description = "Testotter deterministic core: parser, lint, steering, lock, verifier, coverage, reporters."

dependencies {
    api(project(":testotter-model"))
    api(project(":testotter-spi"))
    implementation(libs.commonmark)
    implementation(libs.commonmark.ext.gfm.tables)
    implementation(libs.jackson.databind)
    implementation(libs.snakeyaml.engine)
    testImplementation(project(":testotter-tck"))
}

testotterCoverageGate {
    minLine = 0.85
}
