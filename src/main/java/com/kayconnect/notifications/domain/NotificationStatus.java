package com.kayconnect.notifications.domain;

public enum NotificationStatus {
    /** À délivrer : première tentative ou nouvelle tentative programmée. */
    PENDING,
    SENT,
    /** Toutes les tentatives ont échoué. */
    ABANDONED
}
