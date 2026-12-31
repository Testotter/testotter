---
testotter: 1
level: integration
driver: shipments-api
probes: [shipment-events]
testClass: com.acme.ShipmentSpecTest
fixtures: [shipping-data]
---
# Shipments

## SHIP-001 A requested shipment publishes an event
- Given a paid order
- When a shipment is requested for the order
- Then the response status is 202
- And a ShipmentRequested event for the order appears within 10 seconds
