package com.hyun.project_roommate.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** Bounded single-instance burst guard. No email, message or post text is retained. */
@Component
public class WriteGuard {
    private record Key(long member, String action) {}
    private record Event(long at, String fingerprint) {}
    private final Map<Key,Deque<Event>> windows=new LinkedHashMap<>();
    private final Clock clock;
    public WriteGuard(){this(Clock.systemUTC());}
    WriteGuard(Clock clock){this.clock=clock;}
    private static String digest(Object... parts) {
        try {
            var hash=MessageDigest.getInstance("SHA-256");
            for(Object part:parts) {
                hash.update(Objects.toString(part,"").strip().toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8));
                hash.update((byte)0);
            }
            return Base64.getEncoder().encodeToString(hash.digest());
        } catch(java.security.NoSuchAlgorithmException e){throw new IllegalStateException(e);}
    }
    public synchronized void check(long member,String action,Object... parts) {
        long now=clock.millis();
        Key key=new Key(member,action);
        if(!windows.containsKey(key)&&windows.size()>=4096) {
            windows.values().removeIf(q->q.isEmpty() || q.getLast().at<=now-60000);
            if(windows.size()>=4096) throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS);
        }
        var events=windows.computeIfAbsent(key,k->new ArrayDeque<>());
        while(!events.isEmpty() && events.getFirst().at<=now-60000) events.removeFirst();
        int limit=switch(action){case "chat"->60;case "reply"->20;case "like"->60;default->10;};
        String fingerprint=digest(parts);
        long gap=switch(action){case "chat"->1000;case "like"->0;case "reply"->4000;default->12000;};
        if(events.size()>=limit || events.stream().anyMatch(e->now-e.at<gap && fingerprint.equals(e.fingerprint)))
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS);
        events.addLast(new Event(now,fingerprint));
    }
}
