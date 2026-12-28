// The Gradle plugin module (plan T7.6): Gradle Plugin Portal upload by
// .github/workflows/release.yml, whose key and secret come only from the release workflow
// (GRADLE_PUBLISH_KEY, GRADLE_PUBLISH_SECRET). Every build also publishes the plugin and its
// marker to the staging repository (stagingRepository()).
plugins {
    id("testotter.java-library")
    `java-gradle-plugin`
    id("com.gradle.plugin-publish")
}

gradlePlugin {
    website = TESTOTTER_URL
    vcsUrl = "$TESTOTTER_URL.git"
}

publishing {
    publications.withType<MavenPublication>().configureEach {
        pom { testotterDefaults(project) }
    }
    repositories {
        maven {
            name = "staging"
            url = uri(stagingRepository())
        }
    }
}
