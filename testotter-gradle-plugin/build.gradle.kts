plugins {
    id("testotter.plugin-portal")
    // The generate tests merge with the Java adapter, which formats in process (LLD §10.6).
    id("testotter.formatter-exports")
}

description = "Testotter Gradle plugin."

dependencies {
    implementation(project(":testotter-engine"))
    // The built-in language adapter, found by the engine on the plugin class path (LLD §16.5).
    runtimeOnly(project(":testotter-lang-java"))
    // ProjectBuilder unit tests run against the Gradle API (java-gradle-plugin only adds it to
    // the compile class path).
    testImplementation(gradleApi())
    // GenerateRunTest runs the worker's work in process with the scripted agent (plan T9.9). The
    // plugin itself never depends on the generation modules: testotterGenerator brings them.
    testRuntimeOnly(project(":testotter-generate"))
    testRuntimeOnly(project(":testotter-agent-scripted"))
}

// The class path of the generated tests in GenerateRunTest (LLD §9.5): what a user's
// testotterTest source set sees, without the project's own classes.
val generatedTestClasspath = configurations.create("generatedTestClasspath") {
    isCanBeConsumed = false
}

dependencies {
    generatedTestClasspath(platform(libs.junit.bom))
    generatedTestClasspath(libs.junit.jupiter)
    generatedTestClasspath(libs.junit.platform.launcher)
    generatedTestClasspath(libs.assertj.core)
    generatedTestClasspath(project(":testotter-junit"))
}

class GenerateTestInputs(@get:Classpath val classpath: FileCollection) : CommandLineArgumentProvider {
    override fun asArguments() = listOf(
        "-Dtestotter.generatedTestClasspath=${classpath.asPath}",
        // FormatterFlagsTest compares the worker's flags with the build's (LLD §10.6).
        "-Dtestotter.formatterExports=${FormatterExports.JVM_ARGS.joinToString(" ")}",
    )
}

tasks.test {
    jvmArgumentProviders.add(GenerateTestInputs(generatedTestClasspath))
}

gradlePlugin {
    plugins {
        create("testotter") {
            id = "io.github.testotter"
            implementationClass = "io.github.testotter.gradle.TestotterPlugin"
            displayName = "Testotter"
            description = "Spec-based testing: managed test source sets, test generation with agents, lint, verify and coverage."
            tags = listOf("testing", "specification", "junit", "test-generation")
        }
    }
}

// The plugin adds the JUnit version it was built with to user projects (LLD §16.2).
tasks.processResources {
    val junit = libs.versions.junit.asProvider().get()
    inputs.property("junit", junit)
    filesMatching("**/plugin.properties") {
        expand("junit" to junit)
    }
}

// Functional tests (LLD §20): Gradle TestKit builds of the projects under
// src/functionalTest/resources/projects/. They resolve testotter-junit from the staging repository
// under build/ and pinned third-party artifacts (JUnit) from Maven Central, like this build does.
// The release smoke test builds examples/getting-started against the published artifacts (plan
// T7.6). Run with ./gradlew functionalTest (AGENTS.md); they are not part of `check`.
val functionalTest: SourceSet = sourceSets.create("functionalTest")

configurations.named(functionalTest.implementationConfigurationName) {
    extendsFrom(configurations.testImplementation.get())
}
configurations.named(functionalTest.runtimeOnlyConfigurationName) {
    extendsFrom(configurations.testRuntimeOnly.get())
}

dependencies {
    "functionalTestImplementation"(gradleTestKit())
    // testotter verify on the same project, for the comparison with testotterVerify (plan T7.3).
    "functionalTestImplementation"(project(":testotter-cli"))
}

gradlePlugin {
    testSourceSets(functionalTest)
}

val stagingRepo = stagingRepository()
// The modules released to Maven Central (plan T7.6), published with the plugin to the staging
// repository before the functional tests.
val releasedModules = listOf(
    "testotter-model", "testotter-spi", "testotter-tck", "testotter-core", "testotter-engine",
    "testotter-lang-java", "testotter-junit", "testotter-generate", "testotter-agent-scripted",
    "testotter-agent-anthropic", "testotter-agent-bedrock", "testotter-agent-claude-code",
    "testotter-credentials-aws",
)
val sample = rootProject.layout.projectDirectory.dir("examples/getting-started")
val cliZip = rootProject.layout.projectDirectory.file("testotter-cli/build/distributions/testotter-$version.zip")

tasks.register<Test>("functionalTest") {
    description = "Runs the Gradle TestKit functional tests of the plugin."
    group = "verification"
    testClassesDirs = functionalTest.output.classesDirs
    classpath = functionalTest.runtimeClasspath
    releasedModules.forEach { dependsOn(":$it:publishMavenPublicationToStagingRepository") }
    dependsOn("publishAllPublicationsToStagingRepository", ":testotter-cli:distZip")
    inputs.dir(stagingRepo).withPropertyName("stagingRepo").withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.dir(sample).withPropertyName("sample").withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.file(cliZip).withPropertyName("cliZip").withPathSensitivity(PathSensitivity.NONE)
    systemProperty("testotter.stagingRepo", stagingRepo.get().asFile.absolutePath)
    systemProperty("testotter.sample", sample.asFile.absolutePath)
    systemProperty("testotter.cliZip", cliZip.asFile.absolutePath)
    systemProperty("testotter.version", project.version.toString())
    // Versions for the build scripts of the fixture projects.
    systemProperty("testotter.junit", libs.versions.junit.asProvider().get())
    systemProperty("testotter.assertj", libs.versions.assertj.get())
    shouldRunAfter(tasks.test)
}

// The release smoke test against the published artifacts (plan T7.6 acceptance; generation with
// the scripted agent from T9.9), run by
// release.yml after the upload: ./gradlew releaseSmokeTest -Ptestotter.smoke.version=<v>
// -Ptestotter.smoke.cliZip=<downloaded CLI zip>. The plugin comes from the Gradle Plugin Portal,
// the libraries from Maven Central.
tasks.register<Test>("releaseSmokeTest") {
    description = "Builds examples/getting-started with a released plugin and CLI."
    group = "verification"
    testClassesDirs = functionalTest.output.classesDirs
    classpath = functionalTest.runtimeClasspath
    filter { includeTestsMatching("io.github.testotter.gradle.ReleaseSmokeFunctionalTest") }
    inputs.dir(sample).withPropertyName("sample").withPathSensitivity(PathSensitivity.RELATIVE)
    systemProperty("testotter.sample", sample.asFile.absolutePath)
    systemProperty("testotter.smoke.public", "true")
    // The build script of the generation scenario (plan T9.9).
    systemProperty("testotter.junit", libs.versions.junit.asProvider().get())
    systemProperty("testotter.assertj", libs.versions.assertj.get())
    val smokeVersion = providers.gradleProperty("testotter.smoke.version")
    val smokeCli = providers.gradleProperty("testotter.smoke.cliZip")
    jvmArgumentProviders.add(CommandLineArgumentProvider {
        listOf(
            "-Dtestotter.version=" + (smokeVersion.orNull ?: error("set -Ptestotter.smoke.version")),
            "-Dtestotter.cliZip=" + (smokeCli.orNull ?: error("set -Ptestotter.smoke.cliZip")),
        )
    })
    outputs.upToDateWhen { false }
}

// The fixture projects of the deterministic pipeline (plan T4.4), shared with testotter-core.
val fixtures = rootProject.layout.projectDirectory.dir("testotter-core/src/integrationTest/resources/projects")

tasks.withType<Test>().configureEach {
    inputs.dir(fixtures).withPropertyName("fixtures").withPathSensitivity(PathSensitivity.RELATIVE)
    systemProperty("testotter.fixtures", fixtures.asFile.absolutePath)
}
