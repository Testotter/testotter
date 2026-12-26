---
testotter: 1
level: unit
subject: com.acme.ChargebackService
---
# Chargebacks

## CHARGE-001 A chargeback reverses the payment
- Given a settled payment
- When the bank reports a chargeback
- Then the payment is reversed
