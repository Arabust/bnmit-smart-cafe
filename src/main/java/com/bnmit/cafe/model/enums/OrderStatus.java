package com.bnmit.cafe.model.enums;

public enum OrderStatus {
    PENDING_CONFIRMATION("Pending Confirmation"),
    ACCEPTED("Accepted"),
    PREPARING("Preparing"),
    READY_FOR_PICKUP("Ready for Pickup"),
    COLLECTED("Collected"),
    REJECTED("Rejected"),
    CANCELLED("Cancelled"),
    REFUND_PENDING("Refund Pending"),
    REFUNDED("Refunded");

    private final String label;

    OrderStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public boolean isTerminal() {
        return this == COLLECTED || this == REJECTED || this == CANCELLED || this == REFUNDED;
    }

    public boolean isActive() {
        return this == PENDING_CONFIRMATION || this == ACCEPTED || this == PREPARING || this == READY_FOR_PICKUP;
    }

    public boolean canTransitionTo(OrderStatus next) {
        return switch (this) {
            case PENDING_CONFIRMATION -> next == ACCEPTED || next == REJECTED || next == CANCELLED;
            case ACCEPTED -> next == PREPARING || next == REJECTED || next == CANCELLED;
            case PREPARING -> next == READY_FOR_PICKUP;
            case READY_FOR_PICKUP -> next == COLLECTED;
            case REJECTED, CANCELLED -> next == REFUND_PENDING;
            case REFUND_PENDING -> next == REFUNDED;
            case COLLECTED, REFUNDED -> false;
        };
    }
}
