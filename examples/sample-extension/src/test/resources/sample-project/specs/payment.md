---
testotter: 1
level: unit
subject: com.acme.payments.PaymentService
---
# Payments

## PAY-001 A captured payment can be refunded
- Given a captured payment of 100 EUR
- When a refund of 40 EUR is requested
- Then 40 EUR are refunded
