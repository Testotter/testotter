plugins {
    id("testotter.java-library")
    `java-gradle-plugin`
}

description = "Testotter Gradle plugin."

dependencies {
    implementation(project(":testotter-engine"))
    // The built-in language adapter, found by the engine on the plugin class path (LLD §16.5).
    runtimeOnly(project(":testotter-lang-java"))
    // ProjectBuilder unit tests run against the Gradle API (java-gradle-plugin only adds it to
    // the compile class path).
    testImplementation(gradleApi())
}

gradlePlugin {
    plugins {
        create("testotter") {
            id = "io.github.testotter"
            implementationClass = "io.github.testotter.gradle.TestotterPlugin"
            displayName = "Testotter"
            description = "Spec-based testing: managed test source sets, lint, verify and coverage."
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
// src/functionalTest/resources/projects/. They resolve testotter-junit from a repository under
// build/ and pinned third-party artifacts (JUnit) from Maven Central, like this build does.
// Run with ./gradlew functionalTest (AGENTS.md); they are not part of `check`.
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

val functionalRepo = rootProject.layout.buildDirectory.dir("functional-repo")

tasks.register<Test>("functionalTest") {
    description = "Runs the Gradle TestKit functional tests of the plugin."
    group = "verification"
    testClassesDirs = functionalTest.output.classesDirs
    classpath = functionalTest.runtimeClasspath
    dependsOn(":testotter-junit:publishMavenPublicationToFunctionalTestRepository")
    inputs.dir(functionalRepo).withPropertyName("functionalRepo").withPathSensitivity(PathSensitivity.RELATIVE)
    systemProperty("testotter.functionalRepo", functionalRepo.get().asFile.absolutePath)
    systemProperty("testotter.version", project.version.toString())
    // Versions for the build scripts of the fixture projects.
    systemProperty("testotter.junit", libs.versions.junit.asProvider().get())
    systemProperty("testotter.assertj", libs.versions.assertj.get())
    shouldRunAfter(tasks.test)
}

// The fixture projects of the deterministic pipeline (plan T4.4), shared with testotter-core.
val fixtures = rootProject.layout.projectDirectory.dir("testotter-core/src/integrationTest/resources/projects")

tasks.withType<Test>().configureEach {
    inputs.dir(fixtures).withPropertyName("fixtures").withPathSensitivity(PathSensitivity.RELATIVE)
    systemProperty("testotter.fixtures", fixtures.asFile.absolutePath)
}
