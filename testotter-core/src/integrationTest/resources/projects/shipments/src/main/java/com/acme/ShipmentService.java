package com.acme;

/** Ships orders. */
public final class ShipmentService {

    /** Requests the shipment of an order and returns its tracking ID. */
    public String ship(String orderId) {
        return "track-" + orderId;
    }
}
