// The sample private extension of the fictional organisation Acme (plan T10.6, LLD §29): one
// extension per SPI, each tested with its TCK contract. Built as its own JAR, never published.
plugins {
    id("testotter.java-library")
}

description = "Sample private Testotter extension for the fictional organisation Acme."

dependencies {
    // The host (CLI, Gradle plugin) provides the SPI, so the JAR holds only Acme classes.
    compileOnly(project(":testotter-spi"))

    testImplementation(project(":testotter-spi"))
    testImplementation(project(":testotter-tck"))
}

// A fixed file name, so the example projects can name the JAR (examples/payments-unit).
tasks.jar {
    archiveFileName = "sample-extension.jar"
}

// The acceptance test runs the installed CLI with this JAR in --extensions-dir (plan T10.6).
class AcceptanceInputs(
    @get:InputFile @get:PathSensitive(PathSensitivity.NONE) val extensionJar: Provider<RegularFile>,
    @get:InputDirectory @get:PathSensitive(PathSensitivity.RELATIVE) val distribution: Provider<Directory>,
) : CommandLineArgumentProvider {
    override fun asArguments() = listOf(
        "-Dacme.extensionJar=${extensionJar.get().asFile.absolutePath}",
        "-Dtestotter.distribution=${distribution.get().asFile.absolutePath}",
    )
}

val cli = project(":testotter-cli")

tasks.test {
    jvmArgumentProviders.add(
        AcceptanceInputs(
            tasks.jar.flatMap { it.archiveFile },
            cli.layout.buildDirectory.dir("install/testotter"),
        ),
    )
    dependsOn(tasks.jar, ":testotter-cli:installDist")
}
