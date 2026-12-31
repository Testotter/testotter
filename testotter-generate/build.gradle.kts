plugins {
    id("testotter.maven-central")
    // The validation loop tests merge with the Java adapter, which formats in process.
    id("testotter.formatter-exports")
}

description = "Testotter generation pipeline (AI path, isolated class path)."

// The class path of the generated tests in the validation loop tests (LLD §9.5): what a user's
// testotterTest source set sees, without the project's own classes.
val generatedTestClasspath = configurations.create("generatedTestClasspath") {
    isCanBeConsumed = false
}

dependencies {
    api(project(":testotter-spi"))
    implementation(project(":testotter-core"))
    implementation(libs.jackson.databind)
    testImplementation(project(":testotter-tck"))
    testImplementation(project(":testotter-lang-java"))
    testImplementation(project(":testotter-agent-scripted"))
    generatedTestClasspath(platform(libs.junit.bom))
    generatedTestClasspath(libs.junit.jupiter)
    generatedTestClasspath(libs.junit.platform.launcher)
    generatedTestClasspath(libs.assertj.core)
    generatedTestClasspath(libs.awaitility)
    generatedTestClasspath(project(":testotter-junit"))
}

class GeneratedTestClasspath(@get:Classpath val classpath: FileCollection) :
    CommandLineArgumentProvider {
    override fun asArguments() = listOf("-Dtestotter.generatedTestClasspath=${classpath.asPath}")
}

tasks.test {
    jvmArgumentProviders.add(GeneratedTestClasspath(generatedTestClasspath))
}
