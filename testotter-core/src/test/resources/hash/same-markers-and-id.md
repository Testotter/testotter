---
testotter: 1
level: unit
subject: A
---
## REFUND-105 Refund amount validation
<!-- testotter:renamed-from REFUND-005 -->
- GIVEN a captured payment of 100 EUR
- when a refund of `amount` EUR is requested
- Then the result is `result` <!-- testotter:pending ticket=PAY-1 until=2027-01-31 -->

| amount | result |
|--------|--------|
| 0 | INVALID_AMOUNT |
| 101 | EXCEEDS_REFUNDABLE |
