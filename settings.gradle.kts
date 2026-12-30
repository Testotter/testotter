pluginManagement {
    includeBuild("build-logic")
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        mavenCentral()
    }
}

rootProject.name = "testotter"

include(
    "testotter-model",
"testotter-spi",
"testotter-core",
"testotter-engine",
"testotter-cli",
"testotter-tck",
"testotter-lang-java",
"testotter-agent-anthropic",
"testotter-agent-bedrock",
"testotter-agent-claude-code",
"testotter-agent-scripted",
"testotter-credentials-aws",
"testotter-generate",
"testotter-junit",
"testotter-gradle-plugin",
"testotter-steering:junit-core",
"testotter-steering:assertj",
"testotter-steering:awaitility",
"testotter-steering:aws-integration",
)

// The sample private extension (plan T10.6): built and tested with the repository, never published.
include("sample-extension")
project(":sample-extension").projectDir = file("examples/sample-extension")
