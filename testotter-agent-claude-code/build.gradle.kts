plugins {
    id("testotter.publishing")
}

description = "Testotter agent adapter for the Claude Code CLI."

dependencies {
    api(project(":testotter-spi"))
}
