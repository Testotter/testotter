plugins {
    id("testotter.publishing")
}

description = "Testotter runtime annotations for user projects."

dependencies {
    // Oldest supported JUnit API, so a JUnit-6-only API fails to compile (LLD O3, §15).
    compileOnly(libs.junit.jupiter.api.min)
}

// LLD §15: the only dependency is junit-jupiter-api 5.10.x, compileOnly, so user projects get
// nothing on their class path from this artifact.
val declaredDependencies =
    listOf("api", "implementation", "runtimeOnly", "compileOnly").associateWith { name ->
        configurations[name].dependencies.map { "${it.group}:${it.name}:${it.version}" }
    }
val runtimeArtifacts = configurations.runtimeClasspath.flatMap { it.incoming.artifacts.resolvedArtifacts }
val expectedApi = libs.junit.jupiter.api.min.map { "${it.group}:${it.name}:${it.version}" }

val verifyDependencies = tasks.register("verifyDependencies") {
    description = "Checks that testotter-junit depends only on junit-jupiter-api 5.10.x, compileOnly."
    group = "verification"
    val declared = declaredDependencies
    val expected = expectedApi
    val runtime = runtimeArtifacts
    inputs.property("declared", declared)
    inputs.property("expected", expected)
    inputs.files(runtime.map { set -> set.map { it.file } })
    doLast {
        val unexpected = declared.filterKeys { it != "compileOnly" }.filterValues { it.isNotEmpty() }
        check(unexpected.isEmpty()) { "testotter-junit must have no api/implementation/runtimeOnly dependencies: $unexpected" }
        check(declared.getValue("compileOnly") == listOf(expected.get())) {
            "testotter-junit must declare only ${expected.get()} as compileOnly, found ${declared.getValue("compileOnly")}"
        }
        val resolved = runtime.get().map { it.id.componentIdentifier.displayName }
        check(resolved.isEmpty()) { "testotter-junit must have an empty runtime class path, found $resolved" }
        check(expected.get().split(":")[2].startsWith("5.10.")) { "junit-jupiter-api must be 5.10.x (LLD O3)" }
    }
}

tasks.check { dependsOn(verifyDependencies) }

// The plugin's functional tests resolve testotter-junit from this repository (LLD §20).
publishing {
    repositories {
        maven {
            name = "functionalTest"
            url = uri(rootProject.layout.buildDirectory.dir("functional-repo"))
        }
    }
}
