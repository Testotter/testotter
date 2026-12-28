// Maven publication with sources, Javadoc and POM metadata, for modules that are not released yet.
// Released modules use testotter.maven-central instead (plan T7.6).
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
