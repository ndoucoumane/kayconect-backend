package com.kayconnect.mailing.infrastructure;

import com.kayconnect.mailing.MailMessage;
import com.kayconnect.mailing.Mailer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

@Component
public class SmtpMailer implements Mailer {

    private final JavaMailSender mailSender;
    private final String from;

    public SmtpMailer(JavaMailSender mailSender, @Value("${kayconnect.mail.from}") String from) {
        this.mailSender = mailSender;
        this.from = from;
    }

    @Override
    public void send(MailMessage message) {
        SimpleMailMessage mail = new SimpleMailMessage();
        mail.setFrom(from);
        mail.setTo(message.to());
        mail.setSubject(message.subject());
        mail.setText(message.text());
        mailSender.send(mail);
    }
}
