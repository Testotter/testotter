---
testotter: 1
level: integration
driver: payments-api
probes: [refund-events]
environment: localstack
---
## REFUND-010 Successful refund publishes an event
Given a captured payment of 100 EUR
When a refund of 40 EUR is requested
Then the response is 202 Accepted
And a RefundRequested event for 40 EUR appears on refund-events within 10 seconds
