// Maven publication with sources, Javadoc and POM metadata, for modules that are not released yet.
// Released modules use testotter.maven-central instead (plan T7.6). Every build also publishes to
// the staging repository.
plugins {
    id("testotter.java-library")
    `maven-publish`
}

java {
    withSourcesJar()
    withJavadocJar()
}

publishing {
    publications {
        create<MavenPublication>("maven") {
            from(components["java"])
            pom { testotterDefaults(project) }
        }
    }
}

// The staging repository (stagingRepository()), so the functional tests and the example projects
// resolve these modules by coordinate before they are released (plan T10.5).
publishing {
    repositories {
        maven {
            name = "staging"
            url = uri(stagingRepository())
        }
    }
}
