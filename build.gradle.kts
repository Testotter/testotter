// SonarQube Cloud analysis (LLD §20, plan T7.7). The `sonar` task runs only in CI, after
// `build`, when the SONAR_TOKEN secret is available; `./gradlew build` never contacts SonarQube.
plugins {
    alias(libs.plugins.sonarqube)
}

sonar {
    properties {
        property("sonar.host.url", "https://sonarcloud.io")
        property("sonar.organization", "testotter")
        property("sonar.projectKey", "Testotter_testotter")
        property("sonar.projectName", "Testotter")
    }
}

// Coverage from the JaCoCo XML report that the coverage gate already writes (testotter.java-library).
subprojects {
    pluginManager.withPlugin("jacoco") {
        sonar {
            properties {
                property(
                    "sonar.coverage.jacoco.xmlReportPaths",
                    layout.buildDirectory.file("reports/jacoco/test/jacocoTestReport.xml").get().asFile.path,
                )
            }
        }
    }
}
