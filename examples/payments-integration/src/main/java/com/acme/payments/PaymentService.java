package com.acme.payments;

import java.math.BigDecimal;
import java.util.UUID;
import software.amazon.awssdk.services.sqs.SqsClient;

/** Captures card payments and publishes a PaymentCaptured event for each one to Amazon SQS. */
public final class PaymentService {

    private final SqsClient sqs;
    private final String eventsQueueUrl;

    /** A service that publishes to the queue {@code eventsQueueUrl}. */
    public PaymentService(SqsClient sqs, String eventsQueueUrl) {
        this.sqs = sqs;
        this.eventsQueueUrl = eventsQueueUrl;
    }

    /** Captures a payment of a customer; declines an amount that is not positive. */
    public Capture capture(String customerId, BigDecimal amount, String currency) {
        if (amount.signum() <= 0) {
            return Capture.declined("the amount must be positive");
        }
        final String paymentId = "pay-" + UUID.randomUUID();
        sqs.sendMessage(request -> request.queueUrl(eventsQueueUrl).messageBody(String.join(
                "",
                "{\"type\":\"PaymentCaptured\",\"paymentId\":\"", paymentId,
                "\",\"customerId\":\"", customerId,
                "\",\"amount\":\"", amount.toPlainString(),
                "\",\"currency\":\"", currency, "\"}")));
        return Capture.accepted(paymentId);
    }
}
