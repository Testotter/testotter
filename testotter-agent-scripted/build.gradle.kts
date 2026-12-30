plugins {
    id("testotter.maven-central")
}

description = "Testotter deterministic scripted agent adapter for tests and demos."

dependencies {
    api(project(":testotter-spi"))
    // Reads the JSON envelope of the scripted responses (LLD §14.1, §3.1).
    implementation(libs.jackson.databind)
    testImplementation(project(":testotter-tck"))
}
