package com.hyun.project_roommate.service;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE;

@Component
public class CampusMailer {
    private final ObjectProvider<JavaMailSender> senders;
    private final String from;
    private final boolean enabled;
    private final String recipient;
    private GmailDelivery gmail;

    @org.springframework.beans.factory.annotation.Autowired
    void configure(GmailDelivery gmail, @Value("${APP_MAIL_TRANSPORT:smtp}") String transport) {
        this.gmail = switch (transport) {
            case "smtp" -> null;
            case "gmail-api" -> gmail;
            default -> throw new IllegalArgumentException("Unknown mail transport");
        };
    }

    public CampusMailer(ObjectProvider<JavaMailSender> senders, @Value("${APP_MAIL_FROM:}") String from,
                        @Value("${APP_MAIL_ENABLED:false}") boolean enabled,
                        @Value("${APP_MAIL_TEST_RECIPIENT:}") String recipient) {
        if (!recipient.isEmpty() && !recipient.matches("[A-Za-z0-9._-]{1,64}@[A-Za-z0-9.-]+[.][A-Za-z]{2,63}"))
            throw new IllegalArgumentException("Invalid mail test recipient");
        this.recipient = recipient;
        this.senders = senders;
        this.from = from;
        this.enabled = enabled;
    }

    public boolean ready() {
        return enabled && !from.isBlank() && (gmail != null ? gmail.ready() : senders.getIfAvailable() != null);
    }

    public void deliver(String address, String code) {
        if (!recipient.isEmpty() && !recipient.equalsIgnoreCase(address))
            throw new ResponseStatusException(org.springframework.http.HttpStatus.FORBIDDEN);
        if (!ready()) throw new ResponseStatusException(SERVICE_UNAVAILABLE);
        var message = new SimpleMailMessage();
        message.setTo(address);
        message.setFrom(from);
        message.setSubject("UniHouse 학교 이메일 인증");
        message.setText("인증번호는 " + code + "입니다. 5분 안에 앱에서 입력해 주세요. 직접 요청하지 않았다면 무시해 주세요.");
        try {
            if (gmail != null) gmail.send(message);
            else senders.getObject().send(message);
        } catch (RuntimeException error) {
            // SMTP errors can contain recipient addresses and provider responses.
            throw new ResponseStatusException(SERVICE_UNAVAILABLE);
        }
    }
}
