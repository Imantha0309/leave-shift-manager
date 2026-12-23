package com.example.leaveflow.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class MailService {

    private static final Logger log = LoggerFactory.getLogger(MailService.class);

    private final ObjectProvider<JavaMailSender> mailSender;
    private final String host;

    public MailService(ObjectProvider<JavaMailSender> mailSender,
                       @Value("${spring.mail.host:}") String host) {
        this.mailSender = mailSender;
        this.host = host;
    }

    public void send(MailEvent event) {
        JavaMailSender sender = mailSender.getIfAvailable();
        if (host.isBlank() || sender == null) {
            log.info("[mail] to={} subject={} body={}", event.to(), event.subject(), event.body());
            return;
        }
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom("leave-shift-manager@localhost");
            message.setTo(event.to());
            message.setSubject(event.subject());
            message.setText(event.body());
            sender.send(message);
        } catch (Exception ex) {
            log.error("Could not send mail to {}", event.to(), ex);
        }
    }
}
