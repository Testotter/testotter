plugins {
    id("testotter.java-library")
    `java-gradle-plugin`
}

description = "Testotter Gradle plugin."

dependencies {
    implementation(project(":testotter-engine"))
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
    shouldRunAfter(tasks.test)
}
