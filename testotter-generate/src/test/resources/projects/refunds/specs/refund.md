---
testotter: 1
level: unit
subject: com.acme.RefundService
testClass: com.acme.RefundSpecTest
---
# Refunds

## REFUND-001 Full refund inside the window
- Given an order paid 10 days ago
- When a refund of the full amount is requested
- Then the full amount is refunded

## REFUND-002 No refund after the window
- Given an order paid 31 days ago
- When a refund is requested
- Then nothing is refunded
