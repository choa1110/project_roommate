package com.hyun.project_roommate.service;

import org.junit.jupiter.api.Test;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.http.MediaType;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class PrivateBetaTest {
    @Test void pilotDeadlineAppliesToAlreadyIssuedSessionsAndMailButNotHost() {
        var clock = org.mockito.Mockito.mock(java.time.Clock.class);
        var end = java.time.Instant.parse("2027-01-01T13:30:00Z");
        var now = new java.util.concurrent.atomic.AtomicReference<>(end.minusMillis(1));
        org.mockito.Mockito.when(clock.instant()).thenAnswer(invocation -> now.get());
        String host = "host@example.invalid";
        String first = "one@gachon.ac.kr", second = "two@gachon.ac.kr";
        var gate = new BetaAccess(true, String.join(",",host,first,second),
                host+"=host@gachon.ac.kr,"+first+"="+first+","+second+"="+second,"",true,clock);
        var members = org.mockito.Mockito.mock(com.hyun.project_roommate.repository.MemberRepository.class);
        byte[] key = new byte[32];
        new java.security.SecureRandom().nextBytes(key);
        var tokens = new com.hyun.project_roommate.jwt.JwtTokenProvider(
                java.util.Base64.getEncoder().encodeToString(key),600000,members,gate);
        var sessions = new java.util.HashMap<String,java.security.Principal>();
        var broker = new com.hyun.project_roommate.config.WebSocketConfig(tokens,
                org.mockito.Mockito.mock(ChatService.class), members);
        class Registration extends ChannelRegistration {
            org.springframework.messaging.support.ChannelInterceptor guard() {
                return getInterceptors().get(0);
            }
        }
        var in = new Registration();
        var out = new Registration();
        broker.configureClientInboundChannel(in);
        broker.configureClientOutboundChannel(out);
        for (String login : java.util.List.of(host, first, second)) {
            var member = org.mockito.Mockito.mock(com.hyun.project_roommate.domain.Member.class);
            long id = sessions.size()+1L;
            org.mockito.Mockito.when(member.getId()).thenReturn(id);
            org.mockito.Mockito.when(members.findByEmail(login)).thenReturn(java.util.Optional.of(member));
            org.mockito.Mockito.when(members.matchingSession(org.mockito.ArgumentMatchers.eq(id),
                    org.mockito.ArgumentMatchers.eq(login),org.mockito.ArgumentMatchers.eq(0L),
                    org.mockito.ArgumentMatchers.anyBoolean(),org.mockito.ArgumentMatchers.anyBoolean(),
                    org.mockito.ArgumentMatchers.any())).thenReturn(1L);
            var token = tokens.createToken(login, "ROLE_USER");
            var session = tokens.getAuthentication(token);
            sessions.put(login, session);
            assertTrue(tokens.current(session,false));
            var connect = StompHeaderAccessor.create(StompCommand.CONNECT);
            connect.setSessionId("socket-" + id);
            connect.setNativeHeader("Authorization", "Bearer " + token);
            connect.setLeaveMutable(true);
            assertNotNull(in.guard().preSend(MessageBuilder.createMessage(
                    new byte[0],connect.getMessageHeaders()),null));
        }
        java.util.function.LongPredicate delivered = id -> {
            var frame = StompHeaderAccessor.create(StompCommand.MESSAGE);
            frame.setSessionId("socket-" + id);
            frame.setDestination("/sub/user/" + id + "/list");
            return out.guard().preSend(MessageBuilder.createMessage(
                    new byte[0],frame.getMessageHeaders()),null) != null;
        };
        assertTrue(delivered.test(2));
        assertTrue(delivered.test(3));
        assertTrue(gate.permitsRecipient(first,first));
        for (var time : java.util.List.of(end,end.plusSeconds(86400))) {
            now.set(time);
            assertTrue(delivered.test(1));
            assertFalse(delivered.test(2));
            assertFalse(delivered.test(3));
            for (String student : java.util.List.of(first,second)) {
                var frame = StompHeaderAccessor.create(StompCommand.SEND);
                frame.setUser(sessions.get(student));
                frame.setDestination("/pub/chat/message");
                frame.setLeaveMutable(true);
                assertThrows(org.springframework.security.access.AccessDeniedException.class,
                        () -> in.guard().preSend(MessageBuilder.createMessage(
                                new byte[0],frame.getMessageHeaders()),null));
                assertFalse(gate.allows(student.toUpperCase(java.util.Locale.ROOT)));
                assertFalse(gate.permitsRecipient(student,student));
                assertFalse(tokens.current(sessions.get(student),false));
                assertFalse(tokens.current(sessions.get(student),true,true));
                assertFalse(tokens.current(sessions.get(student),false,true));
            }
            assertTrue(tokens.current(sessions.get(host),false));
            assertTrue(gate.permitsRecipient(host,"host@gachon.ac.kr"));
            assertFalse(gate.allows("other@example.invalid"));
        }
    }
    @Test void pilotRosterIsIsolatedAndWithdrawalClosesAccess() {
        var users = new java.util.ArrayList<String>();
        var pairs = new java.util.ArrayList<String>();
        for (int i = 0; i < 10; i++) {
            users.add("fixture" + i + "@example.invalid");
            pairs.add(users.get(i) + "=fixture" + i + "@gachon.ac.kr");
        }
        for (int size : new int[]{10, 9, 5, 4, 3, 2, 1}) {
            var gate = new BetaAccess(true, String.join(",", users.subList(0, size)),
                    String.join(",", pairs.subList(0, size)), "", true);
            for (int i = 0; i < 10; i++) {
                assertEquals(i < size, gate.allows(users.get(i)));
                for (int j = 0; j < 10; j++) {
                    assertEquals(i < size && i == j,
                            gate.permitsRecipient(users.get(i), "fixture" + j + "@gachon.ac.kr"));
                }
            }
        }
    }
    @Test void onlyThePairedRecipientCanReceiveMail() {
        String users="a@example.invalid,b@example.invalid";
        String pairs="a@example.invalid=a@gachon.ac.kr,b@example.invalid=b@gachon.ac.kr";
        var gate=new BetaAccess(true,users,pairs,"",true);
        assertTrue(gate.permitsRecipient("A@example.invalid","a@gachon.ac.kr"));
        assertFalse(gate.permitsRecipient("a@example.invalid","b@gachon.ac.kr"));
        assertFalse(gate.permitsRecipient("c@example.invalid","a@gachon.ac.kr"));
        for (String bad : new String[]{"", pairs.split(",")[0], pairs.replace("b@gachon","a@gachon"),
                pairs.replace("gachon.ac.kr","gachon.ac.kr.invalid")})
            assertThrows(IllegalArgumentException.class,()->new BetaAccess(true,users,bad,"",true));
        assertThrows(IllegalArgumentException.class,()->new BetaAccess(true,users,pairs,"a@gachon.ac.kr",true));
        assertTrue(new BetaAccess(true,"a@example.invalid","","a@gachon.ac.kr",true)
                .permitsRecipient("a@example.invalid","a@gachon.ac.kr"));
    }

    @Test void revokedGrantStopsDeliveryUntilReconfiguration() {
        var builder = RestClient.builder();
        var server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://oauth2.googleapis.com/token"))
                .andRespond(withBadRequest().contentType(MediaType.APPLICATION_JSON).body("{\"error\":\"invalid_grant\"}"));
        var client=new GmailDelivery(builder.build(),"test","test","test");
        assertThrows(IllegalStateException.class,()->client.send(sample()));
        assertFalse(client.ready());
        assertThrows(IllegalStateException.class,()->client.send(sample()));
        server.verify();
    }
    @Test void inviteListMustBeExplicit() {
        assertThrows(IllegalArgumentException.class, () -> new BetaAccess(true, ""));
        assertThrows(IllegalArgumentException.class, () -> new BetaAccess(true, "*@campus.invalid"));
        var gate = new BetaAccess(true,"One@campus.invalid, two@campus.invalid");
        assertTrue(gate.allows("one@campus.invalid"));
        assertFalse(gate.allows("one@campus.invalid.net"));
        assertFalse(gate.allows(null));
        assertTrue(new BetaAccess(false,"").allows("dev@example.invalid"));
    }

    private SimpleMailMessage sample() {
        var mail = new SimpleMailMessage();
        mail.setFrom("from@example.invalid");
        mail.setTo("to@example.invalid");
        mail.setSubject("테스트");
        mail.setText("fixture");
        return mail;
    }

    @Test void refreshThenSendWithoutSmtp() {
        var builder = RestClient.builder();
        var server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://oauth2.googleapis.com/token"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_FORM_URLENCODED))
                .andRespond(withSuccess("{\"access_token\":\"fixture\"}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://gmail.googleapis.com/gmail/v1/users/me/messages/send"))
                .andExpect(header("Authorization","Bearer fixture"))
                .andExpect(jsonPath("$.raw").isNotEmpty())
                .andRespond(withSuccess("{\"id\":\"ok\"}", MediaType.APPLICATION_JSON));
        new GmailDelivery(builder.build(),"test","test","test").send(sample());
        server.verify();
    }

    @Test void providerErrorsAreNotExposedOrRetried() {
        var builder = RestClient.builder();
        var server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://oauth2.googleapis.com/token"))
                .andRespond(withBadRequest().body("provider-response"));
        var client = builder.build();
        assertFalse(new GmailDelivery(client, "test","test","").ready());
        var failure = assertThrows(IllegalStateException.class,
                () -> new GmailDelivery(client,"test","test","test").send(sample()));
        assertNull(failure.getCause());
        assertEquals("Mail delivery unavailable", failure.getMessage());
        server.verify();
    }
}
