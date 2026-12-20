package com.kayconnect.mailing;

import java.util.Objects;

/**
 * Email transactionnel en texte brut.
 */
public record MailMessage(String to, String subject, String text) {

    public MailMessage {
        Objects.requireNonNull(to, "to");
        Objects.requireNonNull(subject, "subject");
        Objects.requireNonNull(text, "text");
    }
}
