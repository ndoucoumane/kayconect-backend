package com.kayconnect.notifications;

/**
 * Canal de livraison. L'adresse du destinataire dépend du canal : email, ou numéro E.164.
 */
public enum Channel {
    EMAIL,
    SMS,
    WHATSAPP
}
