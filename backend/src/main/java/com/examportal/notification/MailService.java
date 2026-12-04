package com.examportal.notification;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import com.examportal.config.AppProperties;

/** Sends HTML mail. Without a configured SMTP host the application still runs and mail is skipped. */
@Service
public class MailService {

    private static final Logger log = LoggerFactory.getLogger(MailService.class);

    private final JavaMailSender sender;
    private final String from;
    private final boolean enabled;

    public MailService(JavaMailSender sender, AppProperties properties,
            @Value("${spring.mail.host:}") String host) {
        this.sender = sender;
        this.from = properties.mail().from();
        this.enabled = StringUtils.hasText(host);
        if (!enabled) {
            log.info("No SMTP host configured (MAIL_HOST); reminder and report emails will not be sent");
        }
    }

    /** @return {@code true} if the message was handed to the mail server. */
    public boolean send(OutgoingMail mail) {
        if (!enabled) {
            log.info("Mail to {} skipped (\"{}\"): SMTP is not configured", mail.to(), mail.subject());
            return false;
        }
        try {
            MimeMessage message = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, "UTF-8");
            helper.setFrom(from);
            helper.setTo(mail.to());
            helper.setSubject(mail.subject());
            helper.setText(mail.html(), true);
            sender.send(message);
            return true;
        } catch (MessagingException | MailException ex) {
            log.error("Could not send mail to {}: {}", mail.to(), ex.getMessage());
            return false;
        }
    }
}
