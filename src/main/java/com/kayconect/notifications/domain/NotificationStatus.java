package com.kayconect.notifications.domain;

public enum NotificationStatus {
    /** À délivrer : première tentative ou nouvelle tentative programmée. */
    PENDING,
    SENT,
    /** Toutes les tentatives ont échoué. */
    ABANDONED
}
