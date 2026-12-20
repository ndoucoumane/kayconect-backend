package com.kayconnect.support;

import com.kayconnect.authentication.application.AccountEmail;
import com.kayconnect.authentication.application.AccountEmailSender;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Conserve en mémoire les emails de compte (avec leur lien d'action) avant de les transmettre au
 * véritable émetteur : ils passent ensuite par les notifications, comme en production.
 */
public class CapturingAccountEmailSender implements AccountEmailSender {

    private final List<AccountEmail> sent = new CopyOnWriteArrayList<>();
    private final AccountEmailSender delegate;

    public CapturingAccountEmailSender(AccountEmailSender delegate) {
        this.delegate = delegate;
    }

    @Override
    public void send(AccountEmail email) {
        sent.add(email);
        delegate.send(email);
    }

    public List<AccountEmail> sentTo(String recipient) {
        return sent.stream().filter(email -> email.recipient().equalsIgnoreCase(recipient)).toList();
    }

    public Optional<AccountEmail> lastSentTo(String recipient, AccountEmail.Type type) {
        List<AccountEmail> matching = sentTo(recipient).stream().filter(email -> email.type() == type).toList();
        return matching.isEmpty() ? Optional.empty() : Optional.of(matching.get(matching.size() - 1));
    }

    /** Extrait le token d'un lien d'action ({@code ...?token=xxx}). */
    public static String tokenOf(AccountEmail email) {
        String url = email.actionUrl();
        return java.net.URLDecoder.decode(url.substring(url.indexOf("token=") + 6), java.nio.charset.StandardCharsets.UTF_8);
    }
}
