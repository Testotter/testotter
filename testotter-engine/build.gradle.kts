plugins {
    id("testotter.publishing")
}

description = "Testotter engine API, configuration loading and extension discovery."

dependencies {
    api(project(":testotter-spi"))
    implementation(project(":testotter-core"))
    implementation(libs.snakeyaml.engine)

    // Architecture rules (LLD §3.1) analyse the whole deterministic path, including the language adapter.
    testImplementation(project(":testotter-lang-java"))
    testImplementation(libs.archunit)
}

testotterCoverageGate {
    minLine = 0.85
}
