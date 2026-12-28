plugins {
    id("testotter.maven-central")
}

description = "Testotter compatibility kits (contract tests) for every SPI."

dependencies {
    api(project(":testotter-spi"))
    // SteeringSourceContract parses documents with the core steering parser (LLD §29).
    implementation(project(":testotter-core"))
    // Contracts are JUnit tests run by extension projects: compile against the oldest supported
    // JUnit API (LLD O3, §3.1) and expose AssertJ, which the contracts use.
    api(libs.junit.jupiter.api.min)
    api(libs.assertj.core)
}
