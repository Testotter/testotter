// Maven publication with sources, Javadoc and POM metadata. Signing and Maven Central
// upload are added with the release workflow (T7.6).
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
            pom {
                name = project.name
                description = provider { project.description }
                url = "https://github.com/Testotter/testotter"
                licenses {
                    license {
                        name = "Apache License, Version 2.0"
                        url = "https://www.apache.org/licenses/LICENSE-2.0.txt"
                    }
                }
                scm {
                    url = "https://github.com/Testotter/testotter"
                    connection = "scm:git:https://github.com/Testotter/testotter.git"
                    developerConnection = "scm:git:https://github.com/Testotter/testotter.git"
                }
            }
        }
    }
}
