// Base convention for every Testotter module: Java 21 toolchain, Spotless (google-java-format),
// Error Prone, Checkstyle, JUnit Jupiter + AssertJ, JaCoCo coverage gate (LLD §3, §20, §21).
import net.ltgt.gradle.errorprone.errorprone

plugins {
    `java-library`
    id("com.diffplug.spotless")
    id("net.ltgt.errorprone")
    jacoco
    checkstyle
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

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}

// Checkstyle (LLD §20): non-formatting rules on main and test sources; any violation fails `check`.
checkstyle {
    toolVersion = libs.findVersion("checkstyle").get().requiredVersion
    configDirectory = rootProject.layout.projectDirectory.dir("config/checkstyle")
    isIgnoreFailures = false
    maxWarnings = 0
    maxErrors = 0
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
