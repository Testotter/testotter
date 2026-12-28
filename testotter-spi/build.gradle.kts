plugins {
    id("testotter.maven-central")
}

description = "Testotter extension interfaces (SPIs)."

dependencies {
    api(project(":testotter-model"))
}

// testotter-spi depends on nothing but testotter-model (plan T0.5, LLD §3.1), so extension authors
// pull in no transitive libraries.
val verifySpiDependencies = tasks.register("verifySpiDependencies") {
    group = "verification"
    description = "Fails if testotter-spi depends on anything but testotter-model."
    val allowed = listOf(":testotter-model")
    val resolved = listOf("compileClasspath", "runtimeClasspath").map { name ->
        configurations.named(name).flatMap { classpath ->
            classpath.incoming.resolutionResult.rootComponent.map { root ->
                root.dependencies.map { dependency ->
                    when (val requested = dependency.requested) {
                        is ProjectComponentSelector -> requested.projectPath
                        else -> requested.displayName
                    }
                }.sorted()
            }
        }
    }
    inputs.property("compileDependencies", resolved[0])
    inputs.property("runtimeDependencies", resolved[1])
    doLast {
        resolved.forEach { dependencies ->
            val actual = dependencies.get()
            check(actual == allowed) {
                "testotter-spi may depend only on testotter-model, but depends on $actual"
            }
        }
    }
}

tasks.named("check") {
    dependsOn(verifySpiDependencies)
}
