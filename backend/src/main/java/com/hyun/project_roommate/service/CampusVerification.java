package com.hyun.project_roommate.service;

import com.hyun.project_roommate.domain.Member;
import java.security.*;
import java.time.*;
import java.util.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.*;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.springframework.http.HttpStatus.*;

@Service
public class CampusVerification {
    private final Map<String,String> domains = new TreeMap<>();
    private final Map<Long,Challenge> challenges = new HashMap<>();
    private final Map<String,Deque<Instant>> sends = new HashMap<>();
    @Autowired @org.springframework.context.annotation.Lazy
    private CampusDirectory directory;
    @Autowired
    private BetaAccess betaAccess;
    Map<String,String> configured() { return Map.copyOf(domains); }
    public record Proof(String hash, String domain) {}

    private final CampusMailer mailer;
    private final byte[] key;
    private final SecureRandom random = new SecureRandom();
    private final Clock clock;

    private static class Challenge {
        String domain;
        final String addressId;
        final String campus;
        final Instant expires;
        final byte[] proof;
        int remaining = 5;
        boolean delivered;
        Challenge(String addressId, String campus, Instant expires, byte[] proof) {
            this.addressId = addressId;
            this.campus = campus;
            this.expires = expires;
            this.proof = proof;
        }
    }

    @Autowired
    public CampusVerification(CampusMailer mailer, @Value("${APP_CAMPUS_DOMAINS:}") String mapping,
                              @Value("${APP_CAMPUS_KEY:}") String secret) {
        this(mailer, mapping, secret, Clock.systemUTC());
    }

    public CampusVerification(CampusMailer mailer, String mapping, String secret, Clock clock) {
        this.mailer = mailer;
        this.clock = clock;
        key = Base64.getDecoder().decode(secret);
        for (String entry : mapping.split(",")) {
            if (entry.isBlank()) continue;
            String[] parts = entry.split("=", 2);
            String domain = parts[0].strip().toLowerCase(Locale.ROOT);
            if (parts.length != 2 || parts[1].isBlank() || !domain.matches("[a-z0-9-]+([.][a-z0-9-]+)+")
                    || domains.putIfAbsent(domain, parts[1].strip()) != null)
                throw new IllegalArgumentException("Invalid campus domain mapping");
        }
    }

    public List<String> available(String campus) {
        if (key.length < 32 || !mailer.ready()) return List.of();
        if (directory != null) return directory.domains(campus);
        return domains.entrySet().stream().filter(e -> e.getValue().equals(campus)).map(Map.Entry::getKey).toList();
    }

    private byte[] mac(String input) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            return mac.doFinal(input.getBytes(UTF_8));
        } catch (GeneralSecurityException e) { throw new IllegalStateException(e); }
    }

    private void throttle(String account, String address, Instant now) {
        sends.values().removeIf(times -> {
            while (!times.isEmpty() && !times.peekFirst().isAfter(now.minusSeconds(3600))) times.removeFirst();
            return times.isEmpty();
        });
        if (sends.size() >= 10000) throw new ResponseStatusException(TOO_MANY_REQUESTS);
        for (String id : List.of(account, address)) {
            var times = sends.get(id);
            if (times != null && (times.size() >= 5 || times.peekLast().plusSeconds(60).isAfter(now)))
                throw new ResponseStatusException(TOO_MANY_REQUESTS);
        }
        for (String id : List.of(account,address)) sends.computeIfAbsent(id, k -> new ArrayDeque<>()).addLast(now);
    }

    public void request(Member member, String raw) {
        var allowed = available(member.getCampus());
        if (allowed.isEmpty()) throw new ResponseStatusException(SERVICE_UNAVAILABLE);
        if (raw == null || raw.length() > 254) throw new ResponseStatusException(BAD_REQUEST);
        String address = raw.strip().toLowerCase(Locale.ROOT);
        String[] parts = address.split("@", -1);
        if (parts.length != 2 || !allowed.contains(parts[1]) || !parts[0].matches("[a-z0-9._-]{1,64}")
                || parts[0].startsWith(".") || parts[0].endsWith(".") || parts[0].contains(".."))
            throw new ResponseStatusException(BAD_REQUEST);
        if (betaAccess != null && !betaAccess.permitsRecipient(member.getEmail(), address))
            throw new ResponseStatusException(FORBIDDEN);
        Long id = member.getId();
        String token = HexFormat.of().formatHex(mac("address:" + address));
        String code = String.format(Locale.ROOT, "%06d", random.nextInt(1000000));
        Challenge challenge;
        synchronized (this) {
            Instant now = clock.instant();
            throttle("user:" + id, token, now);
            challenges.values().removeIf(c -> !now.isBefore(c.expires));
            challenge = new Challenge(token, member.getCampus(), now.plusSeconds(300), mac(id+":"+token+":"+code));
            challenge.domain = parts[1];
            challenges.put(id, challenge);
        }
        try {
            mailer.deliver(address, code);
            synchronized (this) { challenge.delivered = true; }
        } catch (RuntimeException error) {
            synchronized (this) { challenges.remove(id, challenge); }
            throw new ResponseStatusException(SERVICE_UNAVAILABLE);
        }
    }

    public synchronized Proof consume(Member member, String input) {
        Long id = member.getId();
        Challenge challenge = challenges.get(id);
        if (challenge == null || !challenge.delivered) throw new ResponseStatusException(BAD_REQUEST);
        if (!clock.instant().isBefore(challenge.expires) || !challenge.campus.equals(member.getCampus())) {
            challenges.remove(id);
            throw new ResponseStatusException(BAD_REQUEST);
        }
        if (input == null || !input.matches("[0-9]{6}") || !MessageDigest.isEqual(challenge.proof,
                mac(id+":"+challenge.addressId+":"+input))) {
            if (--challenge.remaining == 0) challenges.remove(id);
            throw new ResponseStatusException(BAD_REQUEST);
        }
        challenges.remove(id);
        if (!available(member.getCampus()).contains(challenge.domain)) throw new ResponseStatusException(BAD_REQUEST);
        return new Proof(challenge.addressId, challenge.domain);
    }

    public synchronized void invalidate(Long id) { challenges.remove(id); }
}
