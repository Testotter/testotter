plugins {
    id("testotter.java-library")
    application
    // The generate tests merge with the Java adapter, which formats in process (LLD §10.6).
    id("testotter.formatter-exports")
}

description = "Testotter command-line front end."

// The generation class path of the distribution, lib/generate/ (LLD §25.3, §27): loaded only by
// `testotter generate`, never part of the CLI's own class path.
val generation = configurations.create("generation") {
    isCanBeConsumed = false
}

// The class path of the generated tests in the generate tests (LLD §9.5).
val generatedTestClasspath = configurations.create("generatedTestClasspath") {
    isCanBeConsumed = false
}

dependencies {
    implementation(project(":testotter-engine"))
    implementation(libs.picocli)
    // JSON of the baseline, lock, impact and config results (LLD §27).
    implementation(libs.jackson.databind)
    // The distribution ships the Java adapter in lib/, so `language: java` works out of the box.
    runtimeOnly(project(":testotter-lang-java"))

    testImplementation(project(":testotter-spi"))

    generation(project(":testotter-generate"))
    generation(project(":testotter-agent-scripted"))
    generation(project(":testotter-agent-anthropic"))
    generation(project(":testotter-agent-bedrock"))
    generation(project(":testotter-agent-claude-code"))
    generation(project(":testotter-credentials-aws"))

    generatedTestClasspath(platform(libs.junit.bom))
    generatedTestClasspath(libs.junit.jupiter)
    generatedTestClasspath(libs.junit.platform.launcher)
    generatedTestClasspath(libs.assertj.core)
    generatedTestClasspath(project(":testotter-junit"))
}

// The JARs of lib/generate/: the generation class path without what lib/ already has.
val generationJars = generation.minus(configurations.runtimeClasspath.get())

distributions {
    main {
        contents {
            into("lib/generate") {
                from(generationJars)
            }
        }
    }
}

// The in-process generate tests load the generation class path from this directory.
val generationClassPath = tasks.register<Sync>("generationClassPath") {
    from(generationJars)
    into(layout.buildDirectory.dir("generation-class-path"))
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

// The generate tests: the generation class path, the class path of the generated tests and the
// installed distribution, whose start scripts the end-to-end test runs (plan T9.8).
class GenerateTestInputs(
    @get:Classpath val generationClassPath: FileCollection,
    @get:Classpath val generatedTestClasspath: FileCollection,
    @get:InputDirectory @get:PathSensitive(PathSensitivity.RELATIVE) val distribution: Provider<Directory>,
) : CommandLineArgumentProvider {
    override fun asArguments() = listOf(
        "-Dtestotter.generationClassPath=${generationClassPath.singleFile.absolutePath}",
        "-Dtestotter.generatedTestClasspath=${generatedTestClasspath.asPath}",
        "-Dtestotter.distribution=${distribution.get().asFile.absolutePath}",
    )
}

tasks.test {
    jvmArgumentProviders.add(
        GenerateTestInputs(
            files(generationClassPath),
            generatedTestClasspath,
            layout.buildDirectory.dir("install/testotter"),
        ),
    )
    dependsOn(tasks.installDist)
}
