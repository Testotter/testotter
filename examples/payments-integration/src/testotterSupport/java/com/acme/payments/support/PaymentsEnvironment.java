package com.acme.payments.support;

import java.net.URI;
import java.util.UUID;
import org.testcontainers.localstack.LocalStackContainer;
import org.testcontainers.utility.DockerImageName;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.sqs.SqsClient;

/**
 * The test environment, shared by the driver and the probes of one test JVM: an SQS endpoint and
 * a payment-events queue with a unique name, so runs never see each other's events.
 *
 * <p>The endpoint is LocalStack in a container (Testcontainers, needs Docker), or the endpoint of
 * the system property {@code payments.sqs.endpoint}, such as a LocalStack you started yourself.
 * The system property {@code payments.localstack.image} selects another LocalStack image.
 */
final class PaymentsEnvironment {

    /** The last LocalStack release that runs without an auth token. */
    private static final String IMAGE = "localstack/localstack:4.14.0";

    private static final PaymentsEnvironment SHARED = new PaymentsEnvironment();

    private final SqsClient sqs;
    private final String queueUrl;

    private PaymentsEnvironment() {
        final String endpoint = System.getProperty("payments.sqs.endpoint");
        final URI uri;
        if (endpoint == null) {
            final LocalStackContainer localStack = new LocalStackContainer(
                    DockerImageName.parse(System.getProperty("payments.localstack.image", IMAGE))
                            .asCompatibleSubstituteFor("localstack/localstack"))
                    .withServices("sqs");
            localStack.start();
            uri = localStack.getEndpoint();
        } else {
            uri = URI.create(endpoint);
        }
        sqs = SqsClient.builder()
                .endpointOverride(uri)
                .region(Region.US_EAST_1)
                .credentialsProvider(
                        StaticCredentialsProvider.create(AwsBasicCredentials.create("test", "test")))
                .build();
        queueUrl = sqs.createQueue(request -> request.queueName("payment-events-" + UUID.randomUUID()))
                .queueUrl();
    }

    /** The environment of this JVM, started on first use. */
    static PaymentsEnvironment shared() {
        return SHARED;
    }

    /** The SQS client. */
    SqsClient sqs() {
        return sqs;
    }

    /** The URL of the payment-events queue. */
    String queueUrl() {
        return queueUrl;
    }
}
