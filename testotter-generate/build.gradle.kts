plugins {
    id("testotter.publishing")
}

description = "Testotter generation pipeline (AI path, isolated class path)."

dependencies {
    api(project(":testotter-spi"))
    implementation(project(":testotter-core"))
}
