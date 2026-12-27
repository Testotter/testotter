plugins {
    id("testotter.publishing")
}

description = "Testotter engine API, configuration loading and extension discovery."

dependencies {
    api(project(":testotter-spi"))
    implementation(project(":testotter-core"))
    implementation(libs.snakeyaml.engine)
    // The built-in audit-file sink writes JSON lines (LLD §28.2).
    implementation(libs.jackson.databind)

    // Architecture rules (LLD §3.1) analyse the whole deterministic path, including the language adapter.
    testImplementation(project(":testotter-lang-java"))
    testImplementation(libs.archunit)
    // The built-in credential provider and audit sink run their contracts (LLD §29).
    testImplementation(project(":testotter-tck"))
}

testotterCoverageGate {
    minLine = 0.85
}
