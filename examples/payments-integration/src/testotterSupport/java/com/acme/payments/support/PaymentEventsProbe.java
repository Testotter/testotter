package com.acme.payments.support;

import io.github.testotter.junit.TestotterProbe;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentSkipListSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.Message;

/** Reads the PaymentCaptured events of the payment-events queue. */
@TestotterProbe("payment-events")
public class PaymentEventsProbe {

    private static final Pattern CAPTURED =
            Pattern.compile("\"type\":\"PaymentCaptured\",\"paymentId\":\"([^\"]+)\"");

    /** Every payment ID received in this JVM: a received message leaves the queue. */
    private static final Set<String> RECEIVED = new ConcurrentSkipListSet<>();

    /**
     * The IDs of the payments whose PaymentCaptured event has arrived so far. Reads the queue once
     * without waiting; call it inside a bounded wait.
     */
    public List<String> capturedPaymentIds() {
        final PaymentsEnvironment environment = PaymentsEnvironment.shared();
        final SqsClient sqs = environment.sqs();
        final List<Message> messages = sqs.receiveMessage(request -> request
                        .queueUrl(environment.queueUrl())
                        .maxNumberOfMessages(10)
                        .waitTimeSeconds(1))
                .messages();
        for (final Message message : messages) {
            final Matcher matcher = CAPTURED.matcher(message.body());
            if (matcher.find()) {
                RECEIVED.add(matcher.group(1));
            }
            sqs.deleteMessage(request ->
                    request.queueUrl(environment.queueUrl()).receiptHandle(message.receiptHandle()));
        }
        return List.copyOf(RECEIVED);
    }
}
