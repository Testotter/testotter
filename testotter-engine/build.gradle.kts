plugins {
    id("testotter.maven-central")
}

description = "Testotter engine API, configuration loading and extension discovery."

dependencies {
    api(project(":testotter-spi"))
    // The engine results expose core types (lint findings, verify and coverage reports).
    api(project(":testotter-core"))
    implementation(libs.snakeyaml.engine)
    // The built-in audit-file sink writes JSON lines (LLD §28.2).
    implementation(libs.jackson.databind)

    // Architecture rules (LLD §3.1) analyse the whole deterministic path, including the language adapter.
    testImplementation(project(":testotter-lang-java"))
    testImplementation(libs.archunit)
    // The built-in credential provider and audit sink run their contracts (LLD §29).
    testImplementation(project(":testotter-tck"))
}

// The engine reports its own version (TestotterVersion); every module shares the project version.
tasks.processResources {
    val version = project.version.toString()
    inputs.property("version", version)
    filesMatching("**/version.properties") {
        expand("version" to version)
    }
}

// Engine tests run on the fixture projects and goldens of the core pipeline tests (plan T4.4).
tasks.test {
    val fixtures = layout.projectDirectory.dir("../testotter-core/src/integrationTest/resources")
    inputs.dir(fixtures).withPropertyName("pipelineFixtures").withPathSensitivity(PathSensitivity.RELATIVE)
    systemProperty("testotter.pipelineFixtures", fixtures.asFile.absolutePath)
}

testotterCoverageGate {
    minLine = 0.85
}
