package com.kayconnect.invoicing.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
public class InvoiceLine {

    @Column(name = "description", nullable = false)
    private String description;

    @Column(name = "quantity", nullable = false)
    private int quantity;

    @Column(name = "unit_amount", nullable = false)
    private long unitAmount;

    @Column(name = "amount", nullable = false)
    private long amount;

    protected InvoiceLine() {
    }

    public InvoiceLine(String description, int quantity, long unitAmount) {
        this.description = description;
        this.quantity = quantity;
        this.unitAmount = unitAmount;
        this.amount = Math.multiplyExact(unitAmount, quantity);
    }

    public String getDescription() {
        return description;
    }

    public int getQuantity() {
        return quantity;
    }

    public long getUnitAmount() {
        return unitAmount;
    }

    public long getAmount() {
        return amount;
    }
}
