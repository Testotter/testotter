---
testotter: 1
level: integration
driver: payments-api
probes: [payment-events]
fixtures: [payment-data]
idPrefix: PAYINT
tags: [payments]
---
# Payment capture

Capturing a card payment publishes a `PaymentCaptured` event to the payment-events queue, which
the ledger and the notification services consume.

## PAYINT-001 A captured payment publishes a PaymentCaptured event
- Given a known customer
- When a payment of 25.00 EUR is captured for the customer
- Then the capture is accepted with a payment ID
- And a PaymentCaptured event for the payment appears within 10 seconds

## PAYINT-002 A payment without an amount is declined
- Given a known customer
- When a payment of 0.00 EUR is captured for the customer
- Then the capture is declined because the amount is not positive
