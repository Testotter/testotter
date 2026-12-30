plugins {
    id("testotter.maven-central")
}

description = "Testotter agent adapter for the Claude Code CLI."

dependencies {
    api(project(":testotter-spi"))
    // Parses the JSON result of `claude -p --output-format json` (LLD §14.1, §3.1).
    implementation(libs.jackson.databind)
    testImplementation(project(":testotter-tck"))
}
