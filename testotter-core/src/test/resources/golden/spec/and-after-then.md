---
testotter: 1
level: unit
subject: com.acme.payment.RefundService
---
## REFUND-020 Refund of a refunded payment
And nothing happened before
Given a payment refunded in full
When another refund is requested
And the request is retried
Then it is rejected
And no money moves
But the request is logged
The rejection reason is shown to the customer.
And the audit log has one entry
<!-- testotter:pending ticket=PAY-123 until=2027-01-31 -->
<!-- testotter:renamed-from REFUND-002 -->
> impl: reuse the refund fixture
> a quote that is not a note

### Notes
Extra prose.
