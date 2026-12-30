package com.hyun.project_roommate;

import com.hyun.project_roommate.domain.Member;
import com.hyun.project_roommate.jwt.JwtTokenProvider;
import com.hyun.project_roommate.repository.MemberRepository;
import com.hyun.project_roommate.service.LoginCodes;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.simp.stomp.*;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.messaging.support.AbstractMessageChannel;
import org.springframework.beans.factory.annotation.Qualifier;
import static org.junit.jupiter.api.Assertions.*;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "server.address=127.0.0.1",
        "APP_REVIEWER_EMAIL=other@example.invalid",
        "spring.datasource.url=jdbc:h2:mem:unihouse;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa", "spring.datasource.password=",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop", "spring.jpa.properties.hibernate.hbm2ddl.halt_on_error=true",
        "spring.security.oauth2.client.registration.google.client-id=test",
        "spring.security.oauth2.client.registration.google.client-secret=test",
        "spring.jpa.defer-datasource-initialization=true",
        "spring.sql.init.schema-locations=classpath:campus-test.sql",
        "APP_CAMPUS_DOMAINS=campus.invalid=Test,new.invalid=New",
        "AWS_CLOUDFRONT_URL=https://media.example.invalid",
        "app.video.enabled=false"
})
class ProjectRoommateApplicationTests {

    @org.springframework.test.context.DynamicPropertySource
    static void testKey(org.springframework.test.context.DynamicPropertyRegistry registry) {
        if (System.getenv("UNIHOUSE_TEST_PG_PASSWORD") != null) {
            registry.add("spring.datasource.url", () -> "jdbc:postgresql://127.0.0.1:55483/unihouse_test");
            registry.add("spring.datasource.username", () -> "unihouse_test");
            registry.add("spring.datasource.password", () -> System.getenv("UNIHOUSE_TEST_PG_PASSWORD"));
            registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
            registry.add("spring.jpa.database-platform", () -> "org.hibernate.dialect.PostgreSQLDialect");
            registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
            registry.add("spring.jpa.defer-datasource-initialization", () -> "false");
            registry.add("spring.flyway.enabled", () -> "true");
            registry.add("spring.jpa.open-in-view", () -> "false");
        }
        byte[] bytes = new byte[32];
        new java.security.SecureRandom().nextBytes(bytes);
        registry.add("APP_CAMPUS_KEY", () -> java.util.Base64.getEncoder().encodeToString(bytes));
        registry.add("jwt.secret", () -> java.util.Base64.getEncoder().encodeToString(bytes));
    }

    @org.springframework.test.context.bean.override.mockito.MockitoBean
    com.hyun.project_roommate.service.CampusMailer mailer;

    @Autowired WebApplicationContext context;
    @Autowired MemberRepository members;
    @Autowired JwtTokenProvider tokens;
    @Autowired LoginCodes codes;
    @Autowired com.hyun.project_roommate.service.ChatService chat;

    @Autowired @Qualifier("clientInboundChannel") AbstractMessageChannel inbound;

    private void checkSubscription(String token, String destination, boolean allowed) {
        var guard = inbound.getInterceptors().stream()
                .filter(i -> i.getClass().getEnclosingClass() == com.hyun.project_roommate.config.WebSocketConfig.class)
                .findFirst().orElseThrow();
        var frame = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        frame.setUser(tokens.getAuthentication(token.substring(7)));
        frame.setDestination(destination);
        frame.setLeaveMutable(true);
        var message = MessageBuilder.createMessage(new byte[0], frame.getMessageHeaders());
        if (allowed) assertSame(message, guard.preSend(message, inbound));
        else assertThrows(org.springframework.security.access.AccessDeniedException.class,
                () -> guard.preSend(message, inbound));
    }

    private Member account(String name) {
        var m = Member.builder().name(name).provider("google").providerId(name)
                .email(name + "@example.invalid").campus("Test").gender(com.hyun.project_roommate.domain.Gender.FEMALE).build();
        if (!name.equals("campus")) m.verifyCampus(name,"campus.invalid");
        return members.save(m);
    }

    @Autowired com.hyun.project_roommate.service.CampusDirectory directory;
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;

    @Test
    @org.springframework.transaction.annotation.Transactional
    void cleanupAndPrivacy() {
        var cleanup=context.getBean(com.hyun.project_roommate.service.VideoCleanup.class);
        String asset="78_"+java.util.UUID.randomUUID();
        String url="https://media.example.invalid/hls/"+asset+"/index.m3u8";
        cleanup.retire(79,url);
        cleanup.retire(78,url.replace("media.","other."));
        cleanup.retire(78,url.replace(asset,"78_../another"));
        assertEquals(0,jdbc.queryForObject("select count(*) from video_cleanup",Integer.class));
        cleanup.retire(78,url);
        cleanup.retire(78,url);
        assertEquals(asset,jdbc.queryForObject("select asset from video_cleanup",String.class));
        assertThrows(org.springframework.web.server.ResponseStatusException.class,()->
            com.hyun.project_roommate.service.ListingRules.check("test","private@example.invalid"));
        assertThrows(org.springframework.web.server.ResponseStatusException.class,()->
            com.hyun.project_roommate.domain.Habits.normalize("아침형,저녁형"));
    }

    @Test
    void studentDirectoryAndRevocation() throws Exception {
        var mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        var student = account("expiry");
        String token = "Bearer " + tokens.createToken(student.getEmail(), "ROLE_USER");
        assertTrue(directory.schools().size() >= 418);
        assertEquals(3, jdbc.queryForObject("select count(*) from campus_domain where enabled=true and ((school='한동대학교' and domain='handong.ac.kr') or (school='동의대학교' and domain in ('deu.ac.kr','office.deu.ac.kr')))",Integer.class));
        assertEquals(303, jdbc.queryForObject("select count(*) from campus_review",Integer.class));
        assertEquals(0, jdbc.queryForObject("""
            select count(*) from campus_review r left join campus_domain d on d.school=r.school
            where (r.finding='SUPPORTED' and d.domain is null) or (r.finding<>'SUPPORTED' and d.domain is not null)
            """,Integer.class));
        assertTrue(directory.domains("국립순천대학교").contains("s.scnu.ac.kr"));
        assertTrue(directory.domains("한려대학교").isEmpty());
        assertTrue(directory.domains("성균관대학교").containsAll(java.util.List.of("skku.edu","g.skku.edu")));
        assertEquals(java.util.List.of("stud.kbc.ac.kr"),directory.domains("경북전문대학교"));
        mvc.perform(get("/api/members/campus/admin").header("Authorization",token)).andExpect(status().isForbidden());
        mvc.perform(post("/api/members/campus/suggest").header("Authorization",token)
            .contentType("application/json").content("{\"school\":\"테스트대학교\"}")).andExpect(status().isOk());
        assertTrue(directory.pending().contains("테스트대학교"));
        jdbc.update("update member set campus_verified_until=? where id=?", java.sql.Timestamp.from(java.time.Instant.EPOCH),student.getId());
        mvc.perform(get("/api/houses").header("Authorization",token)).andExpect(status().isForbidden());
        assertFalse(tokens.current(tokens.getAuthentication(token.substring(7)),false));
        mvc.perform(get("/api/members/me").header("Authorization",token)).andExpect(jsonPath("$.campusVerified").value(false));
        var entry = new com.hyun.project_roommate.service.CampusDirectory.Entry("테스트대학교","student.example.invalid","https://example.invalid/mail",true);
        directory.manage(entry);
        assertFalse(directory.pending().contains("테스트대학교"));
        jdbc.update("update member set campus=?, campus_domain=?, campus_verified_until=? where id=?",
                entry.school(),entry.domain(),java.sql.Timestamp.from(java.time.Instant.now().plusSeconds(300)),student.getId());
        assertTrue(tokens.current(tokens.getAuthentication(token.substring(7)),false));
        directory.manage(new com.hyun.project_roommate.service.CampusDirectory.Entry(entry.school(),entry.domain(),entry.evidence(),false));
        assertFalse(tokens.current(tokens.getAuthentication(token.substring(7)),false));
        assertTrue(directory.domains(entry.school()).isEmpty());
    }

    @Test
    void verificationAndPhotoFlow() throws Exception {
        var mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        var account = account("campus");
        org.mockito.Mockito.when(mailer.ready()).thenReturn(true);
        String auth = "Bearer " + tokens.createToken(account.getEmail(), "ROLE_USER");
        mvc.perform(get("/api/houses").header("Authorization",auth)).andExpect(status().isForbidden());
        mvc.perform(get("/api/members/campus/schools").header("Authorization",auth)).andExpect(jsonPath("$.Test[0]").value("campus.invalid"));
        mvc.perform(post("/api/members/campus/request").header("Authorization",auth).contentType("application/json")
                .content("{\"address\":\"owner@other.campus.invalid\"}")).andExpect(status().isBadRequest());
        var sent = new java.util.concurrent.atomic.AtomicReference<String>();
        org.mockito.Mockito.when(mailer.ready()).thenReturn(true);
        org.mockito.Mockito.doAnswer(call -> { sent.set(call.getArgument(1)); return null; })
                .when(mailer).deliver(org.mockito.Mockito.anyString(), org.mockito.Mockito.anyString());
        mvc.perform(post("/api/members/campus/request").header("Authorization", auth)
                .contentType("application/json").content("""
                {"address":"owner@campus.invalid"}
                """)).andExpect(status().isAccepted()).andExpect(content().string(""));
        mvc.perform(post("/api/members/campus/confirm").header("Authorization", auth)
                .contentType("application/json").content("""
                {"code":"%s"}
                """.formatted(sent.get()))).andExpect(status().isNoContent());
        mvc.perform(get("/api/members/me").header("Authorization", auth))
                .andExpect(jsonPath("$.campusVerified").value(true))
                .andExpect(jsonPath("$.campusEmailHash").doesNotExist());


        var out = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(16,16,1),"png",out);
        var photo = java.util.Base64.getEncoder().encodeToString(out.toByteArray());
        String body = """
                {"photo":"%s","title":"test"}
                """.formatted(photo);
        mvc.perform(put("/api/members/photo").header("Authorization",auth)
                .contentType("application/json").content(body)).andExpect(status().isNoContent());
        mvc.perform(get("/api/members/me").header("Authorization",auth))
                .andExpect(jsonPath("$.profileImageUrl").isString());
        String id = mvc.perform(post("/api/houses").header("Authorization",auth)
                .contentType("application/json").content(body)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        mvc.perform(get("/api/houses/" + id + "/photo").header("Authorization",auth)).andExpect(status().isOk());
        mvc.perform(get("/api/houses/" + id).header("Authorization",auth)).andExpect(jsonPath("$.hasPhoto").value(true));
        mvc.perform(put("/api/members/photo").header("Authorization",auth)
                .contentType("application/json").content("""
                {"photo":"invalid"}
                """)).andExpect(status().isBadRequest());
        mvc.perform(post("/api/members/campus/select").header("Authorization",auth)
                .contentType("application/json").content("{\"school\":\"New\"}")).andExpect(status().isOk());
        assertFalse(members.findByEmail(account.getEmail()).orElseThrow().isCampusVerified());
        mvc.perform(get("/api/houses").header("Authorization",auth)).andExpect(status().isForbidden());
    }

    @Test
    void restrictedAccountCanWithdrawWithoutRestoringAccess() throws Exception {
        var mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        var member = account("withdraw");
        member.restrict(null, "SPAM");
        members.save(member);
        var token = "Bearer " + tokens.createToken(member.getEmail(), "ROLE_USER");
        mvc.perform(get("/api/chats").header("Authorization", token)).andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/members/me").header("Authorization", token).contentType("application/json")
                .content("{\"memberId\":" + member.getId() + ",\"confirmation\":\"회원 탈퇴\"}"))
                .andExpect(status().isNoContent());
        assertFalse(members.existsById(member.getId()));
        mvc.perform(get("/api/members/me").header("Authorization", token)).andExpect(status().isUnauthorized());
    }

    @org.springframework.beans.factory.annotation.Value("${local.server.port}")
    int httpPort;

    @Test
    @org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(named="UNIHOUSE_LOCAL_LOAD", matches="yes")
    void localReadLoad() throws Exception {
        var client=java.net.http.HttpClient.newBuilder().version(java.net.http.HttpClient.Version.HTTP_1_1).build();
        String origin="http://127.0.0.1:"+httpPort;
        var readers=new java.util.ArrayList<String>();
        for(int n=0;n<100;n++) readers.add("Bearer "+tokens.createToken(account("load"+n).getEmail(),"ROLE_USER"));
        var mvc=MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        for(int n=0;n<12;n++) mvc.perform(post("/api/free-posts").header("Authorization",readers.get(n))
                .contentType("application/json").content("{\"title\":\"fixture "+n+"\"}")).andExpect(status().isOk());
        var pool=java.util.concurrent.Executors.newFixedThreadPool(100);
        try {
            for(int users:new int[]{5,50,100}){
                var start=new java.util.concurrent.CountDownLatch(1);
                var ready=new java.util.concurrent.CountDownLatch(users);
                var tasks=new java.util.ArrayList<java.util.concurrent.Future<java.util.List<Long>>>();
                for(String auth:readers.subList(0,users)) tasks.add(pool.submit(()->{
                    var times=new java.util.ArrayList<Long>();
                    ready.countDown();
                    start.await();
                    for(String path:java.util.List.of("/api/free-posts","/api/houses","/api/roommates","/api/chats")){
                        var req=java.net.http.HttpRequest.newBuilder(java.net.URI.create(origin+path))
                                .timeout(java.time.Duration.ofSeconds(30)).header("Authorization",auth).build();
                        long before=System.nanoTime();
                        int status=client.send(req,java.net.http.HttpResponse.BodyHandlers.discarding()).statusCode();
                        assertEquals(200,status);
                        times.add((System.nanoTime()-before)/1000000);
                    }
                    return times;
                }));
                assertTrue(ready.await(10,java.util.concurrent.TimeUnit.SECONDS));
                long begin=System.nanoTime();
                start.countDown();
                var ms=new java.util.ArrayList<Long>();
                for(var task:tasks) ms.addAll(task.get(130,java.util.concurrent.TimeUnit.SECONDS));
                java.util.Collections.sort(ms);
                System.out.printf("LOCAL_READ users=%d requests=%d p50=%d p95=%d max=%d wall=%d ms%n",
                        users,ms.size(),ms.get(ms.size()/2),ms.get((int)Math.ceil(ms.size()*.95)-1),
                        ms.get(ms.size()-1),(System.nanoTime()-begin)/1000000);
            }
        } finally {pool.shutdownNow();}
    }

    @Test
    void realBoardSocketReceivesCommittedChangeFromAnotherUser() throws Exception {
        var mvc=MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        var reader=account("boardSocketReader");
        var writer=account("boardSocketWriter");
        String auth="Bearer "+tokens.createToken(writer.getEmail(),"ROLE_USER");
        var messages=new java.util.concurrent.LinkedBlockingQueue<String>();
        var ws=java.net.http.HttpClient.newHttpClient().newWebSocketBuilder()
                .buildAsync(java.net.URI.create("ws://127.0.0.1:"+httpPort+"/ws-chat"),new java.net.http.WebSocket.Listener(){
                    final StringBuilder pending=new StringBuilder();
                    @Override public java.util.concurrent.CompletionStage<?> onText(java.net.http.WebSocket socket,CharSequence data,boolean last) {
                        pending.append(data);
                        if(last){messages.add(pending.toString());pending.setLength(0);}
                        socket.request(1);
                        return null;
                    }
                }).get(10,java.util.concurrent.TimeUnit.SECONDS);
        try {
            ws.sendText("CONNECT\naccept-version:1.2\nhost:localhost\nAuthorization:Bearer "+
                    tokens.createToken(reader.getEmail(),"ROLE_USER")+"\n\n\0",true).join();
            String connected=messages.poll(8,java.util.concurrent.TimeUnit.SECONDS);
            assertTrue(connected!=null && connected.startsWith("CONNECTED"));
            ws.sendText("SUBSCRIBE\nid:feed\ndestination:/sub/boards\n\n\0",true).join();
            String id=mvc.perform(post("/api/free-posts").header("Authorization",auth)
                    .contentType("application/json").content("{\"title\":\"synthetic\"}"))
                    .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
            String signal=messages.poll(5,java.util.concurrent.TimeUnit.SECONDS);
            assertTrue(signal!=null && signal.startsWith("MESSAGE") && signal.endsWith("\n\nfree-posts\0"));
            mvc.perform(delete("/api/free-posts/"+id).header("Authorization",auth)).andExpect(status().isOk());
            assertNotNull(messages.poll(5,java.util.concurrent.TimeUnit.SECONDS));
        } finally {ws.abort();}
    }

    @Test
    void boardVisibilityCountsAndDelete() throws Exception {
        var hints = new java.util.concurrent.atomic.AtomicInteger();
        var broker = context.getBean("brokerChannel",AbstractMessageChannel.class);
        var spy = new org.springframework.messaging.support.ChannelInterceptor(){
            @Override public org.springframework.messaging.Message<?> preSend(org.springframework.messaging.Message<?> m,
                    org.springframework.messaging.MessageChannel channel){
                if ("/sub/boards".equals(m.getHeaders().get("simpDestination"))) {
                    assertTrue(java.util.Set.of("free-posts","houses","roommates","refresh").contains(new String((byte[])m.getPayload(),java.nio.charset.StandardCharsets.UTF_8)));
                    hints.incrementAndGet();
                }
                return m;
            }
        };
        broker.addInterceptor(spy);
        try {
        var mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        var owner=account("boardOwner");
        var viewer=account("boardViewer");
        var outsider=account("boardElse");
        outsider.updateCampus("Elsewhere");
        outsider.verifyCampus("boardElse","elsewhere.invalid");
        members.save(outsider);
        String a="Bearer "+tokens.createToken(owner.getEmail(),"ROLE_USER");
        String b="Bearer "+tokens.createToken(viewer.getEmail(),"ROLE_USER");
        String c="Bearer "+tokens.createToken(outsider.getEmail(),"ROLE_USER");
        checkSubscription(a,"/sub/boards",true);
        checkSubscription(b,"/sub/boards/other",false);
        for(String board:java.util.List.of("houses","roommates","free-posts")) {
            String path="/api/"+board;
            String id=mvc.perform(post(path).header("Authorization",a).contentType("application/json")
                    .content("{\"title\":\"board fixture\"}")).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
            String base="/api/boards/"+board+"/"+id;
            int before = hints.get();
            assertTrue(before>0);
            mvc.perform(get(base)).andExpect(status().isUnauthorized());
            mvc.perform(get(base).header("Authorization",c)).andExpect(status().isNotFound());
            mvc.perform(post(base+"/comments").header("Authorization",c).contentType("application/json")
                    .content("{\"body\":\"test\"}")).andExpect(status().isNotFound());
            mvc.perform(post(base+"/comments").header("Authorization",b).contentType("application/json")
                    .content("{\"body\":\"user@example.invalid\"}")).andExpect(status().isUnprocessableEntity());
            mvc.perform(post(base+"/comments").header("Authorization",b).contentType("application/json")
                    .content("{\"body\":\"test\"}")).andExpect(status().isOk());
            mvc.perform(post(base+"/comments").header("Authorization",b).contentType("application/json")
                    .content("{\"body\":\"test\"}")).andExpect(status().isTooManyRequests());
            assertEquals(before+1,hints.get());
            if (!board.equals("houses")) {
                for(int n=0;n<2;n++) mvc.perform(put(base+"/like?active=true").header("Authorization",b)).andExpect(status().isOk());
                mvc.perform(get(base).header("Authorization",b)).andExpect(jsonPath("$.counts.likes").value(1))
                        .andExpect(jsonPath("$.counts.liked").value(true));
            }
            mvc.perform(get(base).header("Authorization",a)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.counts.comments").value(1)).andExpect(jsonPath("$.replies[0].mine").value(false));
            mvc.perform(get("/api/boards/inbox").header("Authorization",a)).andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].title").value("board fixture")).andExpect(jsonPath("$[0].body").doesNotExist());
            mvc.perform(get("/api/boards/inbox").header("Authorization",c)).andExpect(content().string("[]"));
            String counts="/api/boards/"+board+"/counts?ids="+id;
            mvc.perform(get(counts).header("Authorization",a)).andExpect(jsonPath("$['"+id+"'].comments").value(1));
            mvc.perform(get(counts).header("Authorization",c)).andExpect(content().string("{}"));
            Long reply=jdbc.queryForObject("select max(id) from board_activity where author_id=? and body is not null",Long.class,viewer.getId());
            mvc.perform(delete(base+"/comments/"+reply).header("Authorization",a)).andExpect(status().isNotFound());
            mvc.perform(delete(base+"/comments/"+reply).header("Authorization",b)).andExpect(status().isOk());
            mvc.perform(post(base+"/comments").header("Authorization",b).contentType("application/json")
                    .content("{\"body\":\"second\"}")).andExpect(status().isOk());
            mvc.perform(delete(path+"/"+id).header("Authorization",a)).andExpect(status().isOk());
            assertEquals(0,jdbc.queryForObject("select count(*) from board_activity where author_id=?",Integer.class,viewer.getId()));
        }
        } finally {broker.removeInterceptor(spy);}
    }

    @Test
    void authenticatedFlow() throws Exception {
        var mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        var seller = account("seller");
        var buyer = account("buyer");
        var other = account("other");
        String a = "Bearer " + tokens.createToken(seller.getEmail(), "ROLE_USER");
        String b = "Bearer " + tokens.createToken(buyer.getEmail(), "ROLE_USER");
        String c = "Bearer " + tokens.createToken(other.getEmail(), "ROLE_USER");
        mvc.perform(get("/api/members/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/members/me").header("Authorization", a)).andExpect(status().isOk());
        String verifier = "c".repeat(64);
        String digest = java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                .digest(verifier.getBytes()));
        String code = codes.issue(seller.getEmail(), digest);
        String request = """
                {"code":"%s","verifier":"%s"}
                """.formatted(code, verifier);
        mvc.perform(post("/login/exchange").contentType("application/json").content(request))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.token").isString());
        mvc.perform(post("/login/exchange").contentType("application/json").content(request))
                .andExpect(status().isUnauthorized());
        mvc.perform(put("/api/members/profile").header("Authorization", a).contentType("application/json")
                .content("""
                        {"campus":"  ","gender":"MALE"}
                        """)).andExpect(status().isBadRequest());
        for (String path : java.util.List.of("/api/roommates", "/api/free-posts")) {
            String post = mvc.perform(post(path).header("Authorization", a).contentType("application/json")
                    .content("""
                            {"title":"test","lifestyle":"아침형,청소 분담"}
                            """)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
            mvc.perform(get(path + "/" + post).header("Authorization", b)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.writerEmail").doesNotExist())
                    .andExpect(jsonPath("$.writerId").value(seller.getId().intValue()));
            mvc.perform(delete(path + "/" + post).header("Authorization", c)).andExpect(status().isForbidden());
            String moderation="/api/safety/content"+path.substring(4)+"/"+post;
            mvc.perform(put(moderation+"?hide=true").header("Authorization",b)).andExpect(status().isForbidden());
            mvc.perform(put(moderation+"?hide=true").header("Authorization",c)).andExpect(status().isOk());
            mvc.perform(get(path+"/"+post).header("Authorization",b)).andExpect(status().isNotFound());
            if(path.endsWith("free-posts")){
                String newest=mvc.perform(post(path).header("Authorization",a).contentType("application/json")
                    .content("""
                        {"title":"pagination"}
                        """)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
                mvc.perform(put(moderation+"?hide=false").header("Authorization",c)).andExpect(status().isOk());
                mvc.perform(put("/api/safety/content/free-posts/"+newest+"?hide=true").header("Authorization",c)).andExpect(status().isOk());
                mvc.perform(get(path+"?size=1").header("Authorization",b)).andExpect(jsonPath("$[0].id").value(Integer.parseInt(post)));
                mvc.perform(delete(path+"/"+newest).header("Authorization",a)).andExpect(status().isOk());
            }
            mvc.perform(put(moderation+"?hide=false").header("Authorization",c)).andExpect(status().isOk());
            if (path.endsWith("free-posts")) {
                String edit = """
                        {"title":"updated","content":"test"}
                        """;
                mvc.perform(put(path + "/" + post).header("Authorization", c)
                        .contentType("application/json").content(edit)).andExpect(status().isForbidden());
                mvc.perform(put(path + "/" + post).header("Authorization", a)
                        .contentType("application/json").content(edit)).andExpect(status().isOk());
                mvc.perform(get(path + "/" + post).header("Authorization", b))
                        .andExpect(jsonPath("$.title").value("updated"));
            }
            if (path.endsWith("roommates")) {
                mvc.perform(get(path + "/" + post).header("Authorization", b))
                        .andExpect(jsonPath("$.lifestyle").value("아침형,청소 분담"));
                chat.createOrGetChatRoom(Long.valueOf(post), "ROOMMATE", seller.getId(), buyer.getEmail());
            }
        }
        String house = mvc.perform(post("/api/houses").header("Authorization", a)
                        .contentType("application/json").content("""
                                {"title":"test"}
                                """)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        var outsider=account("outsider");
        outsider.updateCampus("Elsewhere");
        outsider.verifyCampus("outsider","elsewhere.invalid");
        members.save(outsider);
        String foreign="Bearer "+tokens.createToken(outsider.getEmail(),"ROLE_USER");
        mvc.perform(get("/api/houses/"+house).header("Authorization",foreign)).andExpect(status().isNotFound());
        mvc.perform(post("/api/houses/"+house+"/like").header("Authorization",foreign)).andExpect(status().isNotFound());
        String ops="/api/safety/operations", notices="/api/safety/notices";
        mvc.perform(get(ops).header("Authorization",b)).andExpect(status().isForbidden());
        mvc.perform(post(notices).header("Authorization",c).contentType("application/json")
            .content("""
                {"title":"test","body":"sample"}
                """)).andExpect(status().isOk());
        mvc.perform(get(notices).header("Authorization",b)).andExpect(jsonPath("$[0]").doesNotExist());
        mvc.perform(get(ops).header("Authorization",c)).andExpect(status().isOk())
            .andExpect(jsonPath("$.notices[0].published").value(false)).andExpect(jsonPath("$.metrics.requests").isNumber());
        mvc.perform(put(notices+"/1?publish=true").header("Authorization",b)).andExpect(status().isForbidden());
        mvc.perform(put(notices+"/1?publish=true").header("Authorization",c)).andExpect(status().isOk());
        mvc.perform(get(notices).header("Authorization",b)).andExpect(jsonPath("$[0].published").value(true));
        mvc.perform(put(notices+"/1?publish=false").header("Authorization",c)).andExpect(status().isOk());
        mvc.perform(get(notices).header("Authorization",b)).andExpect(jsonPath("$[0]").doesNotExist());
        mvc.perform(get("/api/safety/dashboard").header("Authorization",b)).andExpect(status().isForbidden());
        mvc.perform(get("/api/safety/dashboard").header("Authorization",c)).andExpect(status().isOk());
        String flag="/api/safety/flagged/"+house;
        mvc.perform(post("/api/safety/reports/HOUSE/"+house+"/FRAUD").header("Authorization",b)).andExpect(status().isNoContent());
        mvc.perform(put(flag+"?hide=true").header("Authorization",b)).andExpect(status().isForbidden());
        mvc.perform(put(flag+"?hide=true").header("Authorization",c)).andExpect(status().isOk());
        mvc.perform(get("/api/houses/"+house).header("Authorization",b)).andExpect(status().isNotFound());
        mvc.perform(put(flag+"?hide=false").header("Authorization",c)).andExpect(status().isOk());
        jdbc.update("delete from safety_report where kind='HOUSE' and resource_id=?",Long.valueOf(house));
        String likePath = "/api/houses/" + house + "/like";
        mvc.perform(post(likePath).header("Authorization", b)).andExpect(status().isOk());
        mvc.perform(get("/api/my/favorites").header("Authorization", b))
                .andExpect(jsonPath("$[0].isLiked").value(true));
        mvc.perform(get("/api/houses").header("Authorization", b))
                .andExpect(jsonPath("$[0].isLiked").value(true));
        mvc.perform(get("/api/my/favorites").header("Authorization", c))
                .andExpect(jsonPath("$").isEmpty());
        mvc.perform(post(likePath).header("Authorization", b)).andExpect(status().isOk());
        mvc.perform(get("/api/my/favorites").header("Authorization", b))
                .andExpect(jsonPath("$").isEmpty());
        mvc.perform(delete(likePath).header("Authorization",b)).andExpect(status().isOk());
        String room = """
                {"postId":%s,"postType":"HOUSE","sellerId":%d}
                """;
        mvc.perform(post("/api/chats/room").header("Authorization", b).contentType("application/json")
                .content(room.formatted(house, other.getId()))).andExpect(status().isForbidden());
        mvc.perform(post("/api/chats/room").header("Authorization",foreign).contentType("application/json")
                .content(room.formatted(house,seller.getId()))).andExpect(status().isForbidden());
        String id = mvc.perform(post("/api/chats/room").header("Authorization", b).contentType("application/json")
                .content(room.formatted(house, seller.getId()))).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        checkSubscription(a, "/sub/chat/room/" + id, true);
        checkSubscription(b, "/sub/chat/room/" + id, true);
        checkSubscription(c, "/sub/chat/room/" + id, false);
        checkSubscription(c, "/sub/chat/room/*", false);
        checkSubscription(c, "/sub/user/" + seller.getId() + "/list", false);
        var saved = chat.saveMessage(com.hyun.project_roommate.dto.ChatMessageDto.builder()
                .roomId(Long.valueOf(id)).senderId(other.getId()).message("").build(), seller.getEmail());
        org.junit.jupiter.api.Assertions.assertEquals(seller.getId(), saved.getSenderId());
        String path = "/api/chats/room/" + id;
        mvc.perform(get(path + "/messages").header("Authorization", a)).andExpect(status().isOk());
        mvc.perform(patch(path + "/read?through=0").header("Authorization", b)).andExpect(status().isOk());
        assertFalse(jdbc.queryForObject("select is_read from chat_message where id=?", Boolean.class,saved.getId()));
        mvc.perform(patch(path + "/read").header("Authorization", b)).andExpect(status().isOk());
        mvc.perform(get(path + "/messages").header("Authorization", c)).andExpect(status().isForbidden());
        mvc.perform(patch(path + "/read").header("Authorization", c)).andExpect(status().isForbidden());
        String safety = "/api/safety";
        String block = safety + "/rooms/" + id + "/block";
        String reports = safety + "/reports";
        String report = reports + "/CHAT/" + id + "/FRAUD";
        mvc.perform(put(block).header("Authorization", c)).andExpect(status().isForbidden());
        mvc.perform(post(report).header("Authorization", c)).andExpect(status().isForbidden());
        mvc.perform(post(reports + "/HOUSE/" + house + "/SPAM").header("Authorization", a)).andExpect(status().isForbidden());
        for (int n = 0; n < 2; n++) {
            mvc.perform(post(report).header("Authorization", b)).andExpect(status().isNoContent());
            mvc.perform(put(block).header("Authorization", b)).andExpect(status().isNoContent());
        }
        mvc.perform(get(reports).header("Authorization", a)).andExpect(status().isForbidden());
        mvc.perform(get(reports).header("Authorization", c)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].reporterId").doesNotExist());
        Long reportId = context.getBean(com.hyun.project_roommate.repository.SafetyReportRepository.class)
                .findTop50ByReviewedAtIsNullOrderByIdAsc().get(0).getId();
        String review = reports + "/" + reportId + "/review";
        mvc.perform(put(review).header("Authorization", b)).andExpect(status().isForbidden());
        String suspend = reports + "/" + reportId + "/suspend";
        String restore = safety + "/suspensions/" + seller.getId();
        mvc.perform(put(suspend).header("Authorization", b)).andExpect(status().isForbidden());
        mvc.perform(put(suspend).header("Authorization", c)).andExpect(status().isNoContent());
        mvc.perform(get("/api/members/me").header("Authorization", a)).andExpect(status().isUnauthorized());
        checkSubscription(a, "/sub/user/" + seller.getId() + "/list", false);
        String restricted = "Bearer " + tokens.createToken(seller.getEmail(), "ROLE_USER");
        mvc.perform(get("/api/members/me").header("Authorization", restricted))
                .andExpect(status().isOk()).andExpect(jsonPath("$.suspended").value(true))
                .andExpect(jsonPath("$.suspensionReason").value("FRAUD"));
        mvc.perform(get("/api/houses").header("Authorization", restricted)).andExpect(status().isUnauthorized());
        mvc.perform(get(safety + "/suspensions").header("Authorization", c)).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(delete(restore).header("Authorization", b)).andExpect(status().isForbidden());
        mvc.perform(delete(restore).header("Authorization", c)).andExpect(status().isNoContent());
        mvc.perform(get("/api/members/me").header("Authorization", restricted)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/members/me").header("Authorization", a)).andExpect(status().isUnauthorized());
        a = "Bearer " + tokens.createToken(seller.getEmail(), "ROLE_USER");
        mvc.perform(put(review).header("Authorization", c)).andExpect(status().isNoContent());
        mvc.perform(get(reports).header("Authorization", c)).andExpect(jsonPath("$").isEmpty());
        mvc.perform(get(safety).header("Authorization", b)).andExpect(jsonPath("$.blocked.length()").value(1));
        checkSubscription(a, "/sub/chat/room/" + id, false);
        for (String token : java.util.List.of(a,b)) {
            mvc.perform(get(path + "/messages").header("Authorization", token)).andExpect(status().isForbidden());
            mvc.perform(get("/api/chats").header("Authorization", token)).andExpect(jsonPath("$").isEmpty());
        }
        mvc.perform(post("/api/chats/room").header("Authorization", b).contentType("application/json")
                .content(room.formatted(house, seller.getId()))).andExpect(status().isForbidden());
        mvc.perform(get("/api/houses/"+house).header("Authorization",b)).andExpect(status().isNotFound());
        mvc.perform(delete(safety + "/blocks/" + buyer.getId()).header("Authorization", a)).andExpect(status().isNoContent());
        mvc.perform(get(path + "/messages").header("Authorization", a)).andExpect(status().isForbidden());
        mvc.perform(delete(safety + "/blocks/" + seller.getId()).header("Authorization", b)).andExpect(status().isNoContent());
        mvc.perform(get(path + "/messages").header("Authorization", a)).andExpect(status().isOk());
        mvc.perform(post("/api/houses/" + house + "/video-upload-url").header("Authorization", a))
                .andExpect(status().isServiceUnavailable());
        String me = "/api/members/me";
        String confirmation = "{\"memberId\":" + seller.getId() + ",\"confirmation\":\"회원 탈퇴\"}";
        mvc.perform(delete(me).header("Authorization", b).contentType("application/json").content(confirmation))
                .andExpect(status().isBadRequest());
        mvc.perform(delete(me).header("Authorization", a).contentType("application/json").content("{}"))
                .andExpect(status().isBadRequest());
        chat.saveMessage(com.hyun.project_roommate.dto.ChatMessageDto.builder()
                .roomId(Long.valueOf(id)).message("").build(), buyer.getEmail());
        String pending = codes.issue(seller.getEmail(), digest);
        mvc.perform(delete(me).header("Authorization", a).contentType("application/json").content(confirmation))
                .andExpect(status().isNoContent());
        assertFalse(codes.consume(pending, verifier).isPresent());
        assertFalse(members.findByEmail(seller.getEmail()).isPresent());
        var sql = context.getBean(org.springframework.jdbc.core.JdbcTemplate.class);
        for (String table : java.util.List.of("house","post","free_post","house_like"))
            org.junit.jupiter.api.Assertions.assertEquals(0,sql.queryForObject("select count(*) from " + table + " where member_id=?",Integer.class,seller.getId()));
        org.junit.jupiter.api.Assertions.assertEquals(0,sql.queryForObject("select count(*) from chat_message where sender_id=?",Integer.class,seller.getId()));
        mvc.perform(get(path + "/messages").header("Authorization", b))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].senderId").value(buyer.getId().intValue()));
        var replacement = account("seller");
        mvc.perform(get(me).header("Authorization", a)).andExpect(status().isUnauthorized());
        mvc.perform(get(me).header("Authorization", "Bearer " + tokens.createToken(replacement.getEmail(), "ROLE_USER")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.suspended").value(false));
    }

}
