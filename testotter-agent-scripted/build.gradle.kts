plugins {
    id("testotter.publishing")
}

description = "Testotter deterministic scripted agent adapter for tests and demos."

dependencies {
    api(project(":testotter-spi"))
}
