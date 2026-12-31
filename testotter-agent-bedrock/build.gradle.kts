plugins {
    id("testotter.maven-central")
}

description = "Testotter agent adapter for Amazon Bedrock."

dependencies {
    api(project(":testotter-spi"))
    // BedrockRuntimeClient.converse (LLD §14.1, §21); the sync Apache HTTP client only, no Netty.
    implementation(libs.aws.bedrockruntime) {
        exclude(group = "software.amazon.awssdk", module = "netty-nio-client")
    }
    // Reads the JSON secret of AWS credentials (LLD §23.7, §3.1).
    implementation(libs.jackson.databind)
    testImplementation(project(":testotter-tck"))
}
