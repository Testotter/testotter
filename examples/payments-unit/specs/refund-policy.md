---
testotter: 1
level: unit
subject: com.acme.payments.RefundPolicy
idPrefix: PAY
tags: [payments]
---
# Refund policy

Refunds of captured card payments. The refund window is 30 days after the capture.

## PAY-001 A refund inside the window is paid in full
- Given a payment of 100.00 EUR captured on 2026-12-01
- When 100.00 EUR are requested on 2026-12-20
- Then 100.00 EUR are refundable

## PAY-002 Nothing is refundable after the window
- Given a payment of 100.00 EUR captured on 2026-11-01
- When 100.00 EUR are requested on 2026-12-20
- Then nothing is refundable

## PAY-003 A refund never exceeds the captured amount
- Given a payment of 40.00 EUR captured on 2026-12-01
- When 100.00 EUR are requested on 2026-12-05
- Then 40.00 EUR are refundable

## PAY-004 A refund in another currency is rejected
- Given a payment of 100.00 EUR captured on 2026-12-01
- When 10.00 USD are requested on 2026-12-05
- Then the request is rejected because the currencies differ
