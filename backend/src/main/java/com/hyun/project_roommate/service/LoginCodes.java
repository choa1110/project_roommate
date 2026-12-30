package com.hyun.project_roommate.service;

import org.springframework.stereotype.Service;
import java.security.*;
import java.time.*;
import java.util.*;
import static java.nio.charset.StandardCharsets.US_ASCII;

@Service
public class LoginCodes {
    private record Grant(String email, byte[] digest, Instant expires) {}
    private final Map<String, Grant> pending = new HashMap<>();
    private final SecureRandom random = new SecureRandom();
    private final Clock clock;

    public LoginCodes() { this(Clock.systemUTC()); }
    public LoginCodes(Clock clock) { this.clock = clock; }

    public synchronized void invalidate(String email) {
        pending.values().removeIf(g -> g.email().equals(email));
    }

    public synchronized String issue(String email, String challenge) {
        Instant now = clock.instant();
        pending.values().removeIf(g -> !now.isBefore(g.expires()));
        if (pending.size() >= 4096) throw new IllegalStateException("Login capacity exceeded");
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String code = HexFormat.of().formatHex(bytes);
        pending.put(code, new Grant(email, HexFormat.of().parseHex(challenge), now.plusSeconds(60)));
        return code;
    }

    public synchronized Optional<String> consume(String code, String verifier) {
        if (code == null || code.length() != 64 || verifier == null || !verifier.matches("[0-9a-f]{64}"))
            return Optional.empty();
        Grant grant = pending.remove(code);
        if (grant == null || !clock.instant().isBefore(grant.expires())) return Optional.empty();
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(US_ASCII));
            return MessageDigest.isEqual(grant.digest(), hash) ? Optional.of(grant.email()) : Optional.empty();
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }
}
