plugins {
    id("testotter.publishing")
}

description = "Testotter compatibility kits (contract tests) for every SPI."

dependencies {
    api(project(":testotter-spi"))
    // Contracts are JUnit tests run by extension projects: compile against the oldest supported
    // JUnit API (LLD O3, §3.1) and expose AssertJ, which the contracts use.
    api(libs.junit.jupiter.api.min)
    api(libs.assertj.core)
}
