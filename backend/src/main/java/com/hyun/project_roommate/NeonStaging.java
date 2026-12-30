package com.hyun.project_roommate;

import java.net.URI;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.MapPropertySource;

final class NeonStaging {
    static Map<String, Object> connection(String raw) {
        try {
            URI url = URI.create(raw.strip());
            String[] auth = url.getUserInfo().split(":", 2);
            if (!"postgresql".equals(url.getScheme())
                    || !url.getHost().matches("ep-[a-z0-9-]+[.](?:c-?[0-9]+[.])?ap-southeast-1[.]aws[.]neon[.]tech")
                    || url.getHost().contains("-pooler.")
                    || (url.getPort() != -1 && url.getPort() != 5432)
                    || !url.getRawPath().matches("/[a-zA-Z0-9_]+")
                    || auth[0].isBlank() || auth[1].isBlank()) throw new IllegalArgumentException();
            return Map.of("NEON_HOST", url.getHost(), "NEON_DATABASE", url.getRawPath().substring(1),
                    "DB_USERNAME", auth[0], "DB_PASSWORD", auth[1]);
        } catch (RuntimeException ignored) {
            // URI parser errors may contain the original password.
            throw new IllegalArgumentException("Expected a direct Singapore Neon connection");
        }
    }

    static void configure(SpringApplication app, String raw) {
        Map<String, Object> values = new HashMap<>(connection(raw));
        app.setAdditionalProfiles("staging");
        if (!"true".equals(System.getenv("APP_STAGING_LOGIN_ENABLED"))) {
            app.setAdditionalProfiles("staging", "locked");
            values.put("GOOGLE_CLIENT_ID", "disabled");
            values.put("GOOGLE_CLIENT_SECRET", "disabled");
            values.put("APP_BETA_INVITES", "closed@example.invalid");
            SecureRandom random = new SecureRandom();
            for (String name : new String[]{"JWT_SECRET", "APP_CAMPUS_KEY"}) {
                byte[] bytes = new byte[48];
                random.nextBytes(bytes);
                values.put(name, Base64.getEncoder().encodeToString(bytes));
            }
            values.put("APP_MAIL_ENABLED", "false");
        }
        app.addInitializers(ctx -> ctx.getEnvironment().getPropertySources()
                .addFirst(new MapPropertySource("stagingConnection", values)));
    }
}
