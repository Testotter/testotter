plugins {
    id("testotter.maven-central")
}

description = "Testotter AWS credential provider (generation class path only)."

dependencies {
    api(project(":testotter-spi"))
    // The default credential chain and named profiles (LLD §3.1, §23.7).
    implementation(libs.aws.auth)
    // Lets the default chain and profiles use web identity (STS) and IAM Identity Center (SSO).
    runtimeOnly(libs.aws.sts)
    runtimeOnly(libs.aws.sso)
    runtimeOnly(libs.aws.ssooidc)

    testImplementation(project(":testotter-tck"))
    // AwsClassesNotLoadedByVerifyTest runs `verify` with this provider on the class path (plan T8.5).
    testImplementation(project(":testotter-engine"))
    testRuntimeOnly(project(":testotter-lang-java"))
}

// ... on a copy of the fixture project of the core pipeline tests (plan T4.4).
tasks.test {
    val fixtures = layout.projectDirectory.dir("../testotter-core/src/integrationTest/resources")
    inputs.dir(fixtures).withPropertyName("pipelineFixtures").withPathSensitivity(PathSensitivity.RELATIVE)
    systemProperty("testotter.pipelineFixtures", fixtures.asFile.absolutePath)
}
