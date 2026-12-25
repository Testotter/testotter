plugins {
    id("testotter.publishing")
}

description = "Testotter extension interfaces (SPIs)."

dependencies {
    api(project(":testotter-model"))
}
