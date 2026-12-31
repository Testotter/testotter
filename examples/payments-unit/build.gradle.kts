plugins {
    id("io.github.testotter") version "0.2.0"
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

dependencies {
    // Assertions of the managed tests. The plugin adds JUnit Jupiter and testotter-junit itself.
    testotterTestImplementation("org.assertj:assertj-core:3.27.7")

    // Steering packs: rule sets for the agent, with lint rules that guardrail G012 enforces.
    // They reach Maven Central with release 0.3.
    testotterSteering("io.github.testotter.steering:junit-core:0.2.0")
    testotterSteering("io.github.testotter.steering:assertj:0.2.0")

    // The Acme sample extension (examples/sample-extension), built in the repository root with
    // ./gradlew :sample-extension:jar. A published extension is a coordinate instead.
    testotterExtensions(files("../sample-extension/build/libs/sample-extension.jar"))
}

// Where the managed tests go: src/testotterTest/java (unit) and src/testotterIntegrationTest/java
// (integration) by default. Like any source set, they can move:
// sourceSets.named("testotterTest") { java.setSrcDirs(listOf("src/specTest/java")) }
