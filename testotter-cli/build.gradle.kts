plugins {
    id("testotter.java-library")
}

description = "Testotter command-line front end."

dependencies {
    implementation(project(":testotter-engine"))
}
