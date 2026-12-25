plugins {
    id("testotter.publishing")
}

description = "Testotter engine API, configuration loading and extension discovery."

dependencies {
    api(project(":testotter-spi"))
    implementation(project(":testotter-core"))
}

testotterCoverageGate {
    minLine = 0.85
}
