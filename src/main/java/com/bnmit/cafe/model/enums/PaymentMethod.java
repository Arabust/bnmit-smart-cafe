package com.bnmit.cafe.model.enums;

public enum PaymentMethod {
    PAY_AT_COUNTER("Pay at Counter"),
    UPI_SIMULATED("UPI (Demo)"),
    CAMPUS_WALLET("Campus Wallet");

    private final String label;

    PaymentMethod(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
