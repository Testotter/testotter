// Base convention for every Testotter module: Java 21 toolchain, Spotless (google-java-format),
// Error Prone, Checkstyle, PMD + CPD, JUnit Jupiter + AssertJ, JaCoCo coverage gate (LLD §3, §20, §21).
import net.ltgt.gradle.errorprone.errorprone

plugins {
    `java-library`
    id("com.diffplug.spotless")
    id("net.ltgt.errorprone")
    jacoco
    checkstyle
    pmd
}

val libs = versionCatalogs.named("libs")

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

dependencies {
    errorprone(libs.findLibrary("errorprone-core").get())
    testImplementation(platform(libs.findLibrary("junit-bom").get()))
    testImplementation(libs.findLibrary("junit-jupiter").get())
    testImplementation(libs.findLibrary("assertj-core").get())
    testRuntimeOnly(libs.findLibrary("junit-platform-launcher").get())
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.compilerArgs.addAll(listOf("-Xlint:all,-processing", "-Werror"))
    options.errorprone.disableWarningsInGeneratedCode = true
}

// Real-provider smoke tests are tagged "live" (LLD §14.2): they need credentials and cost money, so
// they run only with -Ptestotter.live=true.
val liveTests = providers.gradleProperty("testotter.live").map { it.toBoolean() }.orElse(false)

tasks.withType<Test>().configureEach {
    useJUnitPlatform {
        if (!liveTests.get()) {
            excludeTags("live")
        }
    }
}

// Checkstyle (LLD §20): non-formatting rules on main and test sources; any violation fails `check`.
checkstyle {
    toolVersion = libs.findVersion("checkstyle").get().requiredVersion
    configDirectory = rootProject.layout.projectDirectory.dir("config/checkstyle")
    isIgnoreFailures = false
    maxWarnings = 0
    maxErrors = 0
}

// PMD (LLD §20): curated rule set on main and test sources; any violation fails `check`.
pmd {
    toolVersion = libs.findVersion("pmd").get().requiredVersion
    ruleSets = listOf()
    ruleSetFiles = files(rootProject.layout.projectDirectory.file("config/pmd/ruleset.xml"))
    isConsoleOutput = true
    isIgnoreFailures = false
}

// CPD (LLD §20): duplicated blocks of 100+ tokens in main sources fail `check`.
val cpd = configurations.create("cpd") {
    isCanBeConsumed = false
}

dependencies {
    cpd(libs.findLibrary("pmd-cli").get())
    cpd(libs.findLibrary("pmd-java").get())
}

val cpdCheck = tasks.register<JavaExec>("cpdCheck") {
    group = "verification"
    description = "Fails on duplicated code blocks of 100 or more tokens in main sources (CPD)."
    val sources = sourceSets.main.get().java.sourceDirectories.filter { it.exists() }
    val report = layout.buildDirectory.file("reports/cpd/cpd.txt")
    inputs.files(sources).withPathSensitivity(PathSensitivity.RELATIVE)
    outputs.file(report)
    onlyIf("module has main sources") { !sources.isEmpty }
    classpath = cpd
    mainClass = "net.sourceforge.pmd.cli.PmdCli"
    argumentProviders.add(CommandLineArgumentProvider {
        listOf("cpd", "--minimum-tokens", "100", "--language", "java", "--format", "text",
            "--report-file", report.get().asFile.absolutePath) +
            sources.files.flatMap { listOf("--dir", it.absolutePath) }
    })
    doFirst { report.get().asFile.parentFile.mkdirs() }
}

tasks.named("check") {
    dependsOn(cpdCheck)
}

// Coverage gate (LLD §20): line coverage per module, enforced in `check`.
val coverageGate = extensions.create<CoverageGateExtension>("testotterCoverageGate")
coverageGate.minLine.convention(0.80)

jacoco {
    toolVersion = libs.findVersion("jacoco").get().requiredVersion
}

tasks.named<Test>("test") {
    finalizedBy(tasks.named("jacocoTestReport"))
}

tasks.named<JacocoReport>("jacocoTestReport") {
    // Modules without production classes have nothing to measure and are skipped.
    val mainClasses = sourceSets.main.get().output.classesDirs
    onlyIf("module has production classes") { !mainClasses.asFileTree.isEmpty }
    reports {
        xml.required = true
        html.required = true
    }
}

tasks.named<JacocoCoverageVerification>("jacocoTestCoverageVerification") {
    // Modules without production classes have nothing to measure and are skipped.
    val mainClasses = sourceSets.main.get().output.classesDirs
    onlyIf("module has production classes") { !mainClasses.asFileTree.isEmpty }
    violationRules {
        rule {
            limit {
                counter = "LINE"
                value = "COVEREDRATIO"
                minimum = coverageGate.minLine.map { it.toBigDecimal() }.get()
            }
        }
    }
}

tasks.named("check") {
    dependsOn(tasks.named("jacocoTestCoverageVerification"))
}

spotless {
    java {
        googleJavaFormat(libs.findVersion("google-java-format").get().requiredVersion)
        formatAnnotations()
    }
}
