plugins {
    id("testotter.publishing")
}

description = "Testotter AWS credential provider (generation class path only)."

dependencies {
    api(project(":testotter-spi"))
}
