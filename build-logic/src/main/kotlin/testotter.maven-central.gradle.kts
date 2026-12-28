// Released library modules (plan T7.6): Maven publication "maven" with sources, Javadoc and POM,
// signed and uploaded to Maven Central (Sonatype Central Portal) by .github/workflows/release.yml.
// Credentials and the signing key come only from the release workflow (ORG_GRADLE_PROJECT_*):
// mavenCentralUsername, mavenCentralPassword, signingInMemoryKey, signingInMemoryKeyPassword.
// Every build also publishes to the staging repository (stagingRepository()).
plugins {
    id("testotter.java-library")
    id("com.vanniktech.maven.publish")
}

mavenPublishing {
    publishToMavenCentral(automaticRelease = true)
    // Signed only where the key is present (the release workflow), so local builds need no key.
    if (providers.gradleProperty("signingInMemoryKey").isPresent) {
        signAllPublications()
    }
    pom { testotterDefaults(project) }
}

publishing {
    repositories {
        maven {
            name = "staging"
            url = uri(stagingRepository())
        }
    }
}
