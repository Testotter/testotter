plugins {
    id("testotter.maven-central")
}

group = "io.github.testotter.steering"
description = "Testotter steering pack: AWS integration testing with drivers and probes (resources only)."

dependencies {
    // The pack test loads the built JAR through the core steering resolver (LLD §7.3).
    testImplementation(project(":testotter-core"))
}

val packJar = tasks.named<Jar>("jar").flatMap { it.archiveFile }

tasks.named<Test>("test") {
    inputs.files(packJar).withPropertyName("packJar").withPathSensitivity(PathSensitivity.NONE)
    systemProperty(
        "testotter.steering.packJar",
        packJar.get().asFile.relativeTo(projectDir).invariantSeparatorsPath,
    )
}
