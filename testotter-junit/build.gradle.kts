plugins {
    id("testotter.publishing")
}

description = "Testotter runtime annotations for user projects."

dependencies {
    // Oldest supported JUnit API, so a JUnit-6-only API fails to compile (LLD O3, §15).
    compileOnly(libs.junit.jupiter.api.min)
}
