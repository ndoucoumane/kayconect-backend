package com.kayconnect.physicalcards.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.util.Objects;

/**
 * Destinataire de la commande et, pour une livraison, son adresse.
 */
@Embeddable
public class DeliveryDetails {

    @Column(name = "recipient_name", nullable = false)
    private String recipientName;

    @Column(name = "recipient_phone", nullable = false)
    private String recipientPhone;

    @Column(name = "address_line")
    private String addressLine;

    @Column(name = "city")
    private String city;

    @Column(name = "country_code")
    private String countryCode;

    @Column(name = "delivery_notes")
    private String notes;

    protected DeliveryDetails() {
    }

    public DeliveryDetails(String recipientName, String recipientPhone, String addressLine, String city,
            String countryCode, String notes) {
        this.recipientName = Objects.requireNonNull(recipientName, "recipientName");
        this.recipientPhone = Objects.requireNonNull(recipientPhone, "recipientPhone");
        this.addressLine = addressLine;
        this.city = city;
        this.countryCode = countryCode;
        this.notes = notes;
    }

    public boolean hasAddress() {
        return addressLine != null && city != null && countryCode != null;
    }

    public String getRecipientName() {
        return recipientName;
    }

    public String getRecipientPhone() {
        return recipientPhone;
    }

    public String getAddressLine() {
        return addressLine;
    }

    public String getCity() {
        return city;
    }

    public String getCountryCode() {
        return countryCode;
    }

    public String getNotes() {
        return notes;
    }
}
