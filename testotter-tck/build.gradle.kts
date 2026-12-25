plugins {
    id("testotter.publishing")
}

description = "Testotter compatibility kits (contract tests) for every SPI."

dependencies {
    api(project(":testotter-spi"))
}
