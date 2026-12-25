plugins {
    id("testotter.publishing")
}

description = "Testotter agent adapter for Amazon Bedrock."

dependencies {
    api(project(":testotter-spi"))
}
