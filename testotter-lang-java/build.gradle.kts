plugins {
    id("testotter.maven-central")
    id("testotter.formatter-exports")
}

description = "Testotter Java language adapter."

// JUnit class paths of the compile-and-run tests (LLD §9.5): the current release and the oldest
// supported one (O3), to show that the launcher always comes from the user's class path.
val junitCurrent = configurations.create("junitCurrent") {
    isCanBeConsumed = false
}
val junitOldest = configurations.create("junitOldest") {
    isCanBeConsumed = false
}

dependencies {
    api(project(":testotter-spi"))
    implementation(libs.javaparser.core)
    // Formats managed test classes at the pinned version (LLD §10.6); needs FormatterExports.
    implementation(libs.google.java.format)
    // Provided at run time by the user's test runtime class path (LLD §3.1, §9.5).
    compileOnly(libs.junit.platform.launcher.min)
    testImplementation(project(":testotter-tck"))
    junitCurrent(platform(libs.junit.bom))
    junitCurrent(libs.junit.jupiter)
    junitCurrent(libs.junit.platform.launcher)
    junitOldest(libs.junit.jupiter.min)
    junitOldest(libs.junit.platform.launcher.min)
}

class JunitClasspaths(
    @get:Classpath val current: FileCollection,
    @get:Classpath val oldest: FileCollection,
) : CommandLineArgumentProvider {
    override fun asArguments() = listOf(
        "-Dtestotter.junit.current=${current.asPath}",
        "-Dtestotter.junit.oldest=${oldest.asPath}",
    )
}

tasks.test {
    jvmArgumentProviders.add(JunitClasspaths(junitCurrent, junitOldest))
    // The formatter version that managed files are written with is the catalog's (LLD §10.6).
    systemProperty("testotter.googleJavaFormat", libs.versions.google.java.format.get())
    // ... and the flags the build gives the JVMs that run it are those the adapter names (TOE-907).
    systemProperty("testotter.formatterExports", FormatterExports.JVM_ARGS.joinToString(" "))
    // The reference pages in docs/ that the tests keep in sync with the code (plan T10.7).
    val docs = layout.projectDirectory.dir("../docs")
    inputs.files(listOf("rules.md").map { docs.file(it) })
        .withPropertyName("docs").withPathSensitivity(PathSensitivity.RELATIVE)
    systemProperty("testotter.docsDir", docs.asFile.absolutePath)
}
