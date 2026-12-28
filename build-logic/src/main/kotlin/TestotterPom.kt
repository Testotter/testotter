import org.gradle.api.Project
import org.gradle.api.publish.maven.MavenPom

/** Repository URL of every published artifact. */
const val TESTOTTER_URL = "https://github.com/Testotter/testotter"

/** POM metadata shared by every Testotter publication (Maven Central requires all of it). */
fun MavenPom.testotterDefaults(project: Project) {
    name.set(project.name)
    description.set(project.provider { project.description })
    url.set(TESTOTTER_URL)
    licenses {
        license {
            name.set("Apache License, Version 2.0")
            url.set("https://www.apache.org/licenses/LICENSE-2.0.txt")
        }
    }
    developers {
        developer {
            id.set("sergei-doroshenko")
            name.set("Sergei Doroshenko")
            url.set("https://github.com/sergei-doroshenko")
        }
    }
    scm {
        url.set(TESTOTTER_URL)
        connection.set("scm:git:$TESTOTTER_URL.git")
        developerConnection.set("scm:git:$TESTOTTER_URL.git")
    }
}

/**
 * The local repository under the root build directory that the release artifacts are published to
 * before an upload: the plugin's functional tests and the release smoke test resolve them from it.
 */
fun Project.stagingRepository() = rootProject.layout.buildDirectory.dir("staging-repo")
