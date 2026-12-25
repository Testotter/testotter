---
testotter: 1
level: unit
subject: A
---
## REFUND-005 Refund amount validation
- When a refund of `amount` EUR is requested
- Given a captured payment of 100 EUR
- Then the result is `result`

| amount | result |
|--------|--------|
| 0 | INVALID_AMOUNT |
| 101 | EXCEEDS_REFUNDABLE |
