package com.hyun.project_roommate.service;

import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import java.io.ByteArrayOutputStream;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Base64;
import java.util.Map;
import java.util.Properties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;

@Component
public class GmailDelivery {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(GmailDelivery.class);
    private volatile boolean renewalRequired;
    private final RestClient http;
    private final String clientId, secret, refresh;

    @Autowired
    public GmailDelivery(@Value("${GMAIL_CLIENT_ID:}") String clientId,
                         @Value("${GMAIL_CLIENT_SECRET:}") String secret,
                         @Value("${GMAIL_REFRESH_TOKEN:}") String refresh) {
        this(client(), clientId, secret, refresh);
    }

    private static RestClient client() {
        var transport = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4))
                .followRedirects(HttpClient.Redirect.NEVER).build();
        var factory = new JdkClientHttpRequestFactory(transport);
        factory.setReadTimeout(Duration.ofSeconds(5));
        return RestClient.builder().requestFactory(factory).build();
    }

    GmailDelivery(RestClient http, String clientId, String secret, String refresh) {
        this.http = http;
        this.clientId = clientId;
        this.secret = secret;
        this.refresh = refresh;
    }

    public boolean ready() {
        return !renewalRequired && !clientId.isBlank() && !secret.isBlank() && !refresh.isBlank();
    }

    void send(SimpleMailMessage mail) {
        try {
            if (!ready()) throw new IllegalStateException();
            var message = new MimeMessage(Session.getInstance(new Properties()));
            var helper = new MimeMessageHelper(message, "UTF-8");
            helper.setFrom(mail.getFrom());
            helper.setTo(mail.getTo());
            helper.setSubject(mail.getSubject());
            helper.setText(mail.getText());
            message.saveChanges();
            var bytes = new ByteArrayOutputStream();
            message.writeTo(bytes);
            String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes.toByteArray());

            var form = new LinkedMultiValueMap<String,String>();
            form.add("client_id", clientId);
            form.add("client_secret", secret);
            form.add("refresh_token", refresh);
            form.add("grant_type", "refresh_token");
            org.springframework.http.ResponseEntity<Map> token;
            try {
                token = http.post().uri("https://oauth2.googleapis.com/token")
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form)
                    .retrieve().toEntity(Map.class);
            } catch (org.springframework.web.client.HttpClientErrorException e) {
                if (e.getStatusCode().value() == 400 &&
                        "invalid_grant".equals(e.getResponseBodyAs(Map.class).get("error"))) {
                    renewalRequired = true;
                    log.warn("GMAIL_REAUTH_REQUIRED");
                }
                throw new IllegalStateException();
            }
            if (!token.getStatusCode().is2xxSuccessful() || token.getBody() == null ||
                    !(token.getBody().get("access_token") instanceof String access) || access.isBlank())
                throw new IllegalStateException();
            var sent = http.post().uri("https://gmail.googleapis.com/gmail/v1/users/me/messages/send")
                    .headers(h -> h.setBearerAuth(access)).contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("raw",raw)).retrieve().toEntity(Map.class);
            if (!sent.getStatusCode().is2xxSuccessful() || sent.getBody() == null ||
                    !(sent.getBody().get("id") instanceof String id) || id.isBlank())
                throw new IllegalStateException();
        } catch (Exception failure) {
            // Never propagate a provider response or a request containing credentials.
            throw new IllegalStateException("Mail delivery unavailable");
        }
    }
}
