package com.bnmit.cafe.model.enums;

public enum TicketCategory {
    DELAYED_ORDER("Delayed Order"),
    INCORRECT_ITEM("Incorrect Food Item"),
    PAYMENT_ISSUE("Payment Issue"),
    CANCELLATION_REQUEST("Cancellation Request"),
    GENERAL_ENQUIRY("General Enquiry"),
    OTHER("Other Complaint");

    private final String label;

    TicketCategory(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
