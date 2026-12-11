package com.ponleu.service;

import com.ponleu.config.PasswordResetProperties;
import com.ponleu.entity.UserAccount;
import java.net.URI;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class SmtpPasswordResetMailer implements PasswordResetMailer {

    private static final Logger log = LoggerFactory.getLogger(SmtpPasswordResetMailer.class);

    private final JavaMailSender mailSender;
    private final PasswordResetProperties properties;

    public SmtpPasswordResetMailer(JavaMailSender mailSender, PasswordResetProperties properties) {
        this.mailSender = mailSender;
        this.properties = properties;
    }

    @Override
    public void send(UserAccount user, URI resetLink, Duration validFor) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(properties.mailFrom());
        message.setTo(user.getEmail());
        message.setSubject("PONLEU password reset");
        message.setText("""
                Hello %s,

                Someone asked to reset the password of your PONLEU account "%s".
                Open this link within %d minutes to choose a new password:

                %s

                If you did not ask for this, ignore this email. Your password stays the same.
                """.formatted(user.getFullName(), user.getUsername(), validFor.toMinutes(), resetLink));
        try {
            mailSender.send(message);
        } catch (MailException exception) {
            log.warn("Password reset email for user {} could not be sent: {}", user.getId(), exception.getMessage());
        }
    }
}
