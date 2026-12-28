plugins {
    id("testotter.java-library")
    application
}

description = "Testotter command-line front end."

dependencies {
    implementation(project(":testotter-engine"))
    implementation(libs.picocli)
    // JSON of the baseline, lock, impact and config results (LLD §27).
    implementation(libs.jackson.databind)
    // The distribution ships the Java adapter in lib/, so `language: java` works out of the box.
    runtimeOnly(project(":testotter-lang-java"))

    testImplementation(project(":testotter-spi"))
}

application {
    mainClass = "io.github.testotter.cli.TestotterCli"
    applicationName = "testotter"
    // google-java-format formats managed test classes in process (LLD §10.6); the start scripts
    // for Linux, macOS and Windows pass the jdk.compiler exports it needs.
    applicationDefaultJvmArgs = FormatterExports.JVM_ARGS
}

// testotter-<version>.zip and .tar.gz, attached to the GitHub Release (plan §8.1, T7.6).
tasks.distTar {
    compression = Compression.GZIP
    archiveExtension = "tar.gz"
}

// CLI tests run on the fixture projects of the core pipeline tests (plan T4.4), like the engine's.
tasks.test {
    val fixtures = layout.projectDirectory.dir("../testotter-core/src/integrationTest/resources")
    inputs.dir(fixtures).withPropertyName("pipelineFixtures").withPathSensitivity(PathSensitivity.RELATIVE)
    systemProperty("testotter.pipelineFixtures", fixtures.asFile.absolutePath)
}

// ... and compare their JSON with the engine's goldens (plan T6.5: identical JSON).
tasks.test {
    val engineResources = layout.projectDirectory.dir("../testotter-engine/src/test/resources")
    inputs.dir(engineResources).withPropertyName("engineTestResources").withPathSensitivity(PathSensitivity.RELATIVE)
    systemProperty("testotter.engineTestResources", engineResources.asFile.absolutePath)
}

// ErrorCodesDocumentedTest scans the main sources of every module and the docs (plan T6.6).
tasks.test {
    val repo = rootProject.layout.projectDirectory
    inputs.files(repo.asFileTree.matching { include("*/src/main/**/*.java", "docs/errors.md", "docs/LLD.md") })
        .withPropertyName("errorCodeSources").withPathSensitivity(PathSensitivity.RELATIVE)
    systemProperty("testotter.repoRoot", repo.asFile.absolutePath)
}
