plugins {
    id("testotter.publishing")
}

description = "Testotter Java language adapter."

dependencies {
    api(project(":testotter-spi"))
    implementation(libs.javaparser.core)
    testImplementation(project(":testotter-tck"))
}
