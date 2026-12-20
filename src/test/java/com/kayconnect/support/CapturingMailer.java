package com.kayconnect.support;

import com.kayconnect.mailing.MailMessage;
import com.kayconnect.mailing.Mailer;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.mail.MailSendException;

/**
 * Remplace l'envoi SMTP dans les tests d'intégration : les emails sont conservés en mémoire.
 */
public class CapturingMailer implements Mailer {

    private static final Pattern TOKEN = Pattern.compile("token=([^\\s]+)");

    private final List<MailMessage> sent = new CopyOnWriteArrayList<>();
    private final Set<String> unreachable = ConcurrentHashMap.newKeySet();

    @Override
    public void send(MailMessage message) {
        if (unreachable.contains(message.to().toLowerCase(Locale.ROOT))) {
            throw new MailSendException("Simulated SMTP failure for " + message.to());
        }
        sent.add(message);
    }

    /** Simule un serveur SMTP qui refuse les emails adressés à {@code recipient}. */
    public void failFor(String recipient) {
        unreachable.add(recipient.toLowerCase(Locale.ROOT));
    }

    public void recover(String recipient) {
        unreachable.remove(recipient.toLowerCase(Locale.ROOT));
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
