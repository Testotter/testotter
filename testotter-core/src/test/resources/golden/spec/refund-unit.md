---
testotter: 1
level: unit                      # unit | integration
subject: com.acme.payment.RefundService
steering: [assertj, fixed-clock] # optional, adds to inherited steering
tags: [payments]
---
# Refunds

## REFUND-001 Partial refund reduces refundable amount
Given a captured payment of 100 EUR
When a refund of 40 EUR is requested
Then the refund is accepted
And the remaining refundable amount is 60 EUR

## REFUND-003 Refund rejected after 30 days
Given a payment captured 31 days ago
When a refund is requested
Then it is rejected with REFUND_WINDOW_EXPIRED

> impl: use FixedClock from support code, never Thread.sleep

## REFUND-005 Refund amount validation
| amount | result                 |
|--------|------------------------|
| 0      | INVALID_AMOUNT         |
| -1     | INVALID_AMOUNT         |
| 101    | EXCEEDS_REFUNDABLE     |
