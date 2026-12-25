plugins {
    id("testotter.java-library")
}

description = "Testotter Gradle plugin."

dependencies {
    implementation(project(":testotter-engine"))
}
