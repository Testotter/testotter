---
testotter: 1
level: unit
subject: com.acme.RefundService
---
# Refunds

Refunds follow the payment terms.
This paragraph moves every clause down.

## REFUND-001 Full refund inside the window
Refunds go back to the original payment method.
- Given an order paid 10 days ago
- And the order is not refunded yet
- When a refund of the full amount is requested
- Then the full amount is refunded
- And the customer is notified

## REFUND-002 No refund after the window
- Given an order paid 31 days ago
- When a refund is requested
- Then nothing is refunded
