package com.hyun.project_roommate;

import com.hyun.project_roommate.domain.Member;
import com.hyun.project_roommate.service.CampusMailer;
import com.hyun.project_roommate.service.CampusVerification;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CampusVerificationTest {
    private final Clock clock = mock(Clock.class);
    private final CampusMailer mail = mock(CampusMailer.class);
    private final Member user = mock(Member.class);
    private final String address = "test@campus.invalid";
    private final String mapping = "campus.invalid=University";
    private String sent;

    private CampusVerification service() {
        when(clock.instant()).thenReturn(Instant.EPOCH);
        when(mail.ready()).thenReturn(true);
        doAnswer(inv -> { sent = inv.getArgument(1); return null; })
                .when(mail).deliver(anyString(), anyString());
        when(user.getCampus()).thenReturn("University");
        when(user.getId()).thenReturn(42L);
        byte[] key = new byte[32];
        new java.security.SecureRandom().nextBytes(key);
        return new CampusVerification(mail, mapping, Base64.getEncoder().encodeToString(key), clock);
    }

    @Test void gachonPilotOnlyDeliversToTheInvitedPair() {
        var accounts = new ArrayList<String>();
        var pairs = new ArrayList<String>();
        for (int i=0; i<3; i++) {
            accounts.add(i==0 ? "owner@example.invalid" : "fixture"+i+"@gachon.ac.kr");
            pairs.add(accounts.get(i)+"=fixture"+i+"@gachon.ac.kr");
        }
        var gate = new com.hyun.project_roommate.service.BetaAccess(true,
                String.join(",", accounts), String.join(",", pairs), "", true, clock);
        var inbox = new HashMap<String,String>();
        when(clock.instant()).thenReturn(Instant.EPOCH);
        when(mail.ready()).thenReturn(true);
        doAnswer(inv -> { inbox.put(inv.getArgument(0), inv.getArgument(1)); return null; })
                .when(mail).deliver(anyString(), anyString());
        byte[] key = new byte[32];
        new java.security.SecureRandom().nextBytes(key);
        var service = new CampusVerification(mail, "gachon.ac.kr=가천대학교",
                Base64.getEncoder().encodeToString(key), clock);
        org.springframework.test.util.ReflectionTestUtils.setField(service,"betaAccess",gate);
        when(user.getCampus()).thenReturn("가천대학교");
        for (int i=0; i<accounts.size(); i++) {
            when(user.getEmail()).thenReturn(accounts.get(i));
            when(user.getId()).thenReturn(100L+i);
            String other = "fixture"+((i+1)%3)+"@gachon.ac.kr";
            var denied = assertThrows(ResponseStatusException.class, () -> service.request(user, other));
            assertEquals(403,denied.getStatusCode().value());
            String own = "fixture"+i+"@gachon.ac.kr";
            service.request(user, own);
            String code = inbox.get(own);
            assertTrue(code != null && code.matches("[0-9]{6}"));
            assertNotNull(service.consume(user,code));
            assertThrows(ResponseStatusException.class, () -> service.consume(user,code));
        }
        verify(mail,times(3)).deliver(anyString(),anyString());
    }

    @Test void domainAndIdentityBinding() {
        var service = service();
        assertThrows(ResponseStatusException.class, () -> service.request(user, address + ".invalid"));
        assertThrows(ResponseStatusException.class, () -> service.request(user, "a@other.invalid"));
        assertNull(sent);
        service.request(user, address);
        assertNotNull(sent);
        assertThrows(ResponseStatusException.class, () -> service.request(user, address));
        when(user.getId()).thenReturn(43L);
        assertThrows(ResponseStatusException.class, () -> service.consume(user, sent));
        assertThrows(ResponseStatusException.class, () -> service.request(user, address));
        when(user.getId()).thenReturn(42L);
        assertEquals(64, service.consume(user, sent).hash().length());
        assertThrows(ResponseStatusException.class, () -> service.consume(user, sent));
    }

    @Test void failedAttemptsExpiryAndSchoolChange() {
        var service = service();
        service.request(user, address);
        String wrong = sent.equals("000000") ? "111111" : "000000";
        for (int i=0;i<5;i++) assertThrows(ResponseStatusException.class, () -> service.consume(user, wrong));
        assertThrows(ResponseStatusException.class, () -> service.consume(user, sent));
        when(clock.instant()).thenReturn(Instant.EPOCH.plusSeconds(60));
        service.request(user, address);
        when(clock.instant()).thenReturn(Instant.EPOCH.plusSeconds(360));
        assertThrows(ResponseStatusException.class, () -> service.consume(user, sent));
        service.request(user, address);
        when(user.getCampus()).thenReturn("Other");
        assertThrows(ResponseStatusException.class, () -> service.consume(user, sent));
    }

    @Test void hourlyLimitAndCooldownApplyToNormalizedAddress() {
        var service = service();
        service.request(user, address);
        when(clock.instant()).thenReturn(Instant.EPOCH.plusSeconds(59));
        when(user.getId()).thenReturn(43L);
        var early = assertThrows(ResponseStatusException.class,
                () -> service.request(user, address.toUpperCase(Locale.ROOT)));
        assertEquals(429, early.getStatusCode().value());
        for (int i=1; i<5; i++) {
            when(clock.instant()).thenReturn(Instant.EPOCH.plusSeconds(60L*i));
            service.request(user, address);
        }
        when(clock.instant()).thenReturn(Instant.EPOCH.plusSeconds(3599));
        assertEquals(429, assertThrows(ResponseStatusException.class,
                () -> service.request(user, address)).getStatusCode().value());
        verify(mail, times(5)).deliver(eq(address), anyString());
        when(clock.instant()).thenReturn(Instant.EPOCH.plusSeconds(3600));
        service.request(user, address);
        verify(mail, times(6)).deliver(eq(address), anyString());
    }

    @Test void duplicateCampusEmailCannotBeClaimedOrReplayed() {
        var service = service();
        var repo = mock(com.hyun.project_roommate.repository.MemberRepository.class);
        var members = new com.hyun.project_roommate.service.MemberService(repo, service);
        when(repo.findLockedByEmail("account")).thenReturn(Optional.of(user));
        when(repo.existsByCampusEmailHashAndIdNot(anyString(), eq(42L))).thenReturn(true);
        service.request(user, address);
        assertEquals(409, assertThrows(ResponseStatusException.class,
                () -> members.verify("account", sent)).getStatusCode().value());
        assertEquals(400, assertThrows(ResponseStatusException.class,
                () -> members.verify("account", sent)).getStatusCode().value());
        verify(user, never()).verifyCampus(anyString(), anyString());
        verify(repo, never()).flush();
    }

    @Test void unavailableMailerCannotIssue() {
        var service = service();
        when(mail.ready()).thenReturn(false);
        assertTrue(service.available("University").isEmpty());
        assertThrows(ResponseStatusException.class, () -> service.request(user, address));
        assertNull(sent);
    }
}
