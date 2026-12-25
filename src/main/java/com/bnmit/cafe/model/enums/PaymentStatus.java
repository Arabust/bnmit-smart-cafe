package com.bnmit.cafe.model.enums;

public enum PaymentStatus {
    PENDING("Pending"),
    PAID("Paid"),
    REFUND_PENDING("Refund Pending"),
    REFUNDED("Refunded"),
    FAILED("Failed");

    private final String label;

    PaymentStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
