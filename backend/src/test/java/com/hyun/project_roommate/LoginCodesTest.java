package com.hyun.project_roommate;

import com.hyun.project_roommate.service.LoginCodes;
import org.junit.jupiter.api.Test;
import java.time.*;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.stream.IntStream;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class LoginCodesTest {
    @Test void verifierExpiryAndReplay() throws Exception {
        Clock clock = mock(Clock.class);
        when(clock.instant()).thenReturn(Instant.EPOCH);
        var codes = new LoginCodes(clock);
        String verifier = "a".repeat(64);
        String digest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(verifier.getBytes()));
        String code = codes.issue("user", digest);
        assertEquals(1, IntStream.range(0, 12).parallel()
                .filter(i -> codes.consume(code, verifier).isPresent()).count());
        assertTrue(codes.consume(codes.issue("user", digest), "b".repeat(64)).isEmpty());
        String expired = codes.issue("user", digest);
        when(clock.instant()).thenReturn(Instant.EPOCH.plusSeconds(60));
        assertTrue(codes.consume(expired, verifier).isEmpty());
    }
}
