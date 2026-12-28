plugins {
    id("testotter.maven-central")
}

description = "Testotter Java language adapter."

dependencies {
    api(project(":testotter-spi"))
    implementation(libs.javaparser.core)
    testImplementation(project(":testotter-tck"))
}
