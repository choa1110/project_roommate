package com.hyun.project_roommate.service;

import java.time.Clock;
import java.time.Instant;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class BetaAccess {
    // First Gachon pilot. Only school logins expire; the host signs in with Gmail.
    private static final Instant PILOT_END = Instant.parse("2027-01-01T22:30:00+09:00");
    private final Clock clock;
    private final boolean restricted;
    private final Set<String> invited = new HashSet<>();
    private final Map<String,String> recipients = new HashMap<>();

    @org.springframework.beans.factory.annotation.Autowired
    public BetaAccess(@Value("${app.invite-only:false}") boolean restricted,
                      @Value("${APP_BETA_INVITES:}") String addresses,
                      @Value("${APP_BETA_MAIL_PAIRS:}") String pairs,
                      @Value("${APP_MAIL_TEST_RECIPIENT:}") String single,
                      @Value("${APP_MAIL_ENABLED:false}") boolean enabled) {
        this(restricted, addresses, pairs, single, enabled, Clock.systemUTC());
    }

    public BetaAccess(boolean restricted, String addresses, String pairs, String single,
                      boolean enabled, Clock clock) {
        this(restricted, addresses, clock);
        if (!restricted || !enabled) return;
        if (pairs.isBlank()) {
            if (invited.size() != 1 || single.isBlank())
                throw new IllegalArgumentException("Missing beta recipient mapping");
            recipients.put(invited.iterator().next(), single.toLowerCase(Locale.ROOT));
            return;
        }
        if (!single.isBlank()) throw new IllegalArgumentException("Conflicting beta recipient modes");
        Set<String> unique = new HashSet<>();
        for (String item : pairs.split(",", -1)) {
            String[] pair = item.toLowerCase(Locale.ROOT).strip().split("=", -1);
            if (pair.length != 2 || !invited.contains(pair[0])
                    || !pair[1].matches("[a-z0-9._-]{1,64}@gachon[.]ac[.]kr")
                    || !unique.add(pair[1]) || recipients.putIfAbsent(pair[0],pair[1]) != null)
                throw new IllegalArgumentException("Invalid beta recipient mapping");
        }
        if (!invited.equals(recipients.keySet())) throw new IllegalArgumentException("Incomplete beta roster");
    }

    boolean permitsRecipient(String email, String address) {
        return !restricted || (allows(email) && address != null &&
                address.equalsIgnoreCase(recipients.get(email.toLowerCase(Locale.ROOT))));
    }

    public BetaAccess(boolean restricted, String addresses) {
        this(restricted, addresses, Clock.systemUTC());
    }

    private BetaAccess(boolean restricted, String addresses, Clock clock) {
        this.clock = Objects.requireNonNull(clock);
        this.restricted = restricted;
        if (!restricted) return;
        for (String entry : addresses.split(",", -1)) {
            String email = entry.strip().toLowerCase(Locale.ROOT);
            if (!email.matches("[a-z0-9._+%-]+@[a-z0-9.-]+[.][a-z]{2,63}"))
                throw new IllegalArgumentException("Missing or invalid beta invite list");
            invited.add(email);
        }
    }

    public boolean allows(String email) {
        if (!restricted) return true;
        if (email == null) return false;
        String login = email.toLowerCase(Locale.ROOT);
        return invited.contains(login)
                && (!login.endsWith("@gachon.ac.kr") || clock.instant().isBefore(PILOT_END));
    }
}
