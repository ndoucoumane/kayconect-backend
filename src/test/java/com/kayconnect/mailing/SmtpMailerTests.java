package com.kayconnect.mailing;

import static org.assertj.core.api.Assertions.assertThat;

import com.icegreen.greenmail.junit5.GreenMailExtension;
import com.icegreen.greenmail.util.ServerSetupTest;
import com.kayconnect.authentication.application.AccountEmail;
import com.kayconnect.authentication.infrastructure.NotificationAccountEmailSender;
import com.kayconnect.mailing.infrastructure.SmtpMailer;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.mail.javamail.JavaMailSenderImpl;

/**
 * Envoi SMTP réel d'un email de compte vers un serveur de test en mémoire.
 */
class SmtpMailerTests {

    @RegisterExtension
    static final GreenMailExtension GREEN_MAIL = new GreenMailExtension(ServerSetupTest.SMTP.dynamicPort());

    @Test
    void sendsAnAccountEmailOverSmtp() throws Exception {
        JavaMailSenderImpl mailSender = new JavaMailSenderImpl();
        mailSender.setHost("localhost");
        mailSender.setPort(GREEN_MAIL.getSmtp().getPort());
        mailSender.setDefaultEncoding("UTF-8");
        AccountEmail email = new AccountEmail(AccountEmail.Type.EMAIL_VERIFICATION, "awa@example.sn", "Awa",
                "https://app.kayconnect.test/verify-email?token=abc");

        new SmtpMailer(mailSender, "KayConnect <no-reply@kayconnect.com>").send(new MailMessage(email.recipient(),
                NotificationAccountEmailSender.subject(email.type()), NotificationAccountEmailSender.body(email)));

        MimeMessage[] received = GREEN_MAIL.getReceivedMessages();
        assertThat(received).hasSize(1);
        assertThat(received[0].getAllRecipients()[0].toString()).isEqualTo("awa@example.sn");
        assertThat(received[0].getFrom()[0].toString()).contains("no-reply@kayconnect.com");
        assertThat(received[0].getSubject()).isEqualTo("KayConnect — Confirmez votre adresse email");
        assertThat((String) received[0].getContent())
                .contains("Bonjour Awa")
                .contains("L'équipe KayConnect")
                .contains("https://app.kayconnect.test/verify-email?token=abc");
    }
}
