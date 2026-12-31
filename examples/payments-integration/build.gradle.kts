plugins {
    id("io.github.testotter") version "0.2.0"
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

dependencies {
    // The service publishes its events to Amazon SQS.
    implementation("software.amazon.awssdk:sqs:2.61.7")

    // Drivers, probes and fixtures (src/testotterSupport/java) start LocalStack with Testcontainers.
    testotterSupportImplementation("org.testcontainers:testcontainers-localstack:2.0.5")

    // What the managed integration tests use besides the support code. testotterGenerate compiles
    // generated integration tests on this class path.
    testotterIntegrationTestImplementation("org.assertj:assertj-core:3.27.7")
    testotterIntegrationTestImplementation("org.awaitility:awaitility:4.4.1")

    // Steering packs: rule sets for the agent, with lint rules that guardrail G012 enforces
    // (aws-integration forbids AWS SDK imports in tests). They reach Maven Central with release 0.3.
    testotterSteering("io.github.testotter.steering:junit-core:0.2.0")
    testotterSteering("io.github.testotter.steering:assertj:0.2.0")
    testotterSteering("io.github.testotter.steering:awaitility:0.2.0")
    testotterSteering("io.github.testotter.steering:aws-integration:0.2.0")
}

testotter {
    generate {
        // The package of integration test classes; specs/payment-capture.md becomes
        // com.acme.payments.integ.PaymentCaptureSpecTest in src/testotterIntegrationTest/java.
        integrationPackage = "com.acme.payments.integ"
    }
}

// The managed integration tests need Docker for LocalStack, so they are not part of `check`. Run
// them with ./gradlew testotterIntegrationTest. System properties of the support code:
// payments.sqs.endpoint (an SQS endpoint that is already running, instead of a container) and
// payments.localstack.image (another LocalStack image).
tasks.named<Test>("testotterIntegrationTest") {
    listOf("payments.sqs.endpoint", "payments.localstack.image").forEach { name ->
        providers.systemProperty(name).orNull?.let { systemProperty(name, it) }
    }
}
