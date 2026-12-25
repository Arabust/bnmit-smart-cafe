package com.bnmit.cafe.model.enums;

public enum OrderType {
    IMMEDIATE("Immediate"),
    PRE_ORDER("Pre-Order");

    private final String label;

    OrderType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
