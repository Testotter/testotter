plugins {
    id("testotter.maven-central")
}

description = "Testotter deterministic core: parser, lint, steering, lock, verifier, coverage, reporters."

dependencies {
    api(project(":testotter-model"))
    api(project(":testotter-spi"))
    implementation(libs.commonmark)
    implementation(libs.commonmark.ext.gfm.tables)
    implementation(libs.jackson.databind)
    implementation(libs.snakeyaml.engine)
    testImplementation(project(":testotter-tck"))
}

// Integration tests of the deterministic pipeline (plan T4.4, LLD §20): spec parsing, lint, steering,
// discovery with the real Java adapter, hashes and verify on a copy of a fixture project. Part of
// `check`; the coverage gate stays measured on `test`.
val integrationTest: SourceSet = sourceSets.create("integrationTest") {
    compileClasspath += sourceSets.main.get().output
    runtimeClasspath += sourceSets.main.get().output
}

configurations.named(integrationTest.implementationConfigurationName) {
    extendsFrom(configurations.testImplementation.get())
}
configurations.named(integrationTest.runtimeOnlyConfigurationName) {
    extendsFrom(configurations.testRuntimeOnly.get())
}

dependencies {
    "integrationTestImplementation"(project(":testotter-lang-java"))
}

val integrationTestTask = tasks.register<Test>("integrationTest") {
    description = "Runs the deterministic pipeline integration tests."
    group = "verification"
    testClassesDirs = integrationTest.output.classesDirs
    classpath = integrationTest.runtimeClasspath
    shouldRunAfter(tasks.test)
}

tasks.named("check") {
    dependsOn(integrationTestTask)
}

testotterCoverageGate {
    minLine = 0.85
}

tasks.test {
    // The reference pages in docs/ that the tests keep in sync with the code (plan T10.7).
    val docs = layout.projectDirectory.dir("../docs")
    inputs.files(listOf("rules.md").map { docs.file(it) })
        .withPropertyName("docs").withPathSensitivity(PathSensitivity.RELATIVE)
    systemProperty("testotter.docsDir", docs.asFile.absolutePath)
}
