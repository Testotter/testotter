---
testotter: 1
level: unit
subject: com.acme.payment.RefundService
---
# Refund limits

## LIMIT-001 Refund amount must be positive and within the captured amount
Given a captured payment of 100 EUR
When a refund of `amount` EUR is requested
Then the result is `result`

| amount | result             |
|-------:|:-------------------|
| 0      | INVALID_AMOUNT     |
| 100    | ACCEPTED           |
| 100.01 | EXCEEDS_REFUNDABLE |

A second table is plain content:

| note |
|------|
| ignored |
