package com.kayconect.support;

import com.kayconect.mailing.MailMessage;
import com.kayconect.mailing.Mailer;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Remplace l'envoi SMTP dans les tests d'intégration : les emails sont conservés en mémoire.
 */
public class CapturingMailer implements Mailer {

    private static final Pattern TOKEN = Pattern.compile("token=([^\\s]+)");

    private final List<MailMessage> sent = new CopyOnWriteArrayList<>();

    @Override
    public void send(MailMessage message) {
        sent.add(message);
    }

    public List<MailMessage> sentTo(String recipient) {
        return sent.stream().filter(message -> message.to().equalsIgnoreCase(recipient)).toList();
    }

    public Optional<MailMessage> lastSentTo(String recipient) {
        List<MailMessage> messages = sentTo(recipient);
        return messages.isEmpty() ? Optional.empty() : Optional.of(messages.get(messages.size() - 1));
    }

    /** Token contenu dans le dernier email reçu par l'adresse. */
    public String lastTokenSentTo(String recipient) {
        Matcher matcher = TOKEN.matcher(lastSentTo(recipient).orElseThrow().text());
        if (!matcher.find()) {
            throw new IllegalStateException("No token in the last email sent to " + recipient);
        }
        return URLDecoder.decode(matcher.group(1), StandardCharsets.UTF_8);
    }
}
