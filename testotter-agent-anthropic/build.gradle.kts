plugins {
    id("testotter.publishing")
}

description = "Testotter agent adapter for the Anthropic Messages API."

dependencies {
    api(project(":testotter-spi"))
}
