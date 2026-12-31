plugins {
    id("testotter.maven-central")
}

description = "Testotter agent adapter for the Anthropic Messages API."

dependencies {
    api(project(":testotter-spi"))
    // Request and response bodies of the Messages API over java.net.http (LLD §14.1, §3.1).
    implementation(libs.jackson.databind)
    testImplementation(project(":testotter-tck"))
}
