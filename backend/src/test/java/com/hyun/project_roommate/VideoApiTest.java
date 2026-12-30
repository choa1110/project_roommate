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

@SpringBootTest(properties = {
        "APP_REVIEWER_EMAIL=other@example.invalid",
        "spring.datasource.url=jdbc:h2:mem:video_test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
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
        "app.video.enabled=true", "app.video.cleanup-enabled=false",
        "cloud.aws.region.static=ap-northeast-2", "cloud.aws.s3.bucket.source=test-source",
        "cloud.aws.cloudfront.url=https://media.example.invalid", "AWS_S3_BUCKET_OUTPUT=test-output"
})
class VideoApiTest {


    @org.springframework.test.context.DynamicPropertySource
    static void keys(org.springframework.test.context.DynamicPropertyRegistry registry) {
        byte[] bytes = new byte[32];
        new java.security.SecureRandom().nextBytes(bytes);
        registry.add("APP_CAMPUS_KEY", () -> java.util.Base64.getEncoder().encodeToString(bytes));
        registry.add("jwt.secret", () -> java.util.Base64.getEncoder().encodeToString(bytes));
    }

    @Autowired WebApplicationContext context;
    @Autowired MemberRepository members;
    @Autowired JwtTokenProvider tokens;
    @Autowired org.springframework.jdbc.core.JdbcTemplate db;
    @org.springframework.test.context.bean.override.mockito.MockitoBean
    software.amazon.awssdk.services.s3.S3Client storage;
    @org.springframework.test.context.bean.override.mockito.MockitoBean
    software.amazon.awssdk.services.s3.presigner.S3Presigner signer;

    private Member account(String name) {
        var m = Member.builder().name(name).provider("google").providerId(name)
                .email(name + "@example.invalid").campus("Test").gender(com.hyun.project_roommate.domain.Gender.FEMALE).build();
        if (!name.equals("campus")) m.verifyCampus(name,"campus.invalid");
        return members.save(m);
    }


    @Test
    @org.springframework.transaction.annotation.Transactional
    void listingVisibilityAndCleanup() throws Exception {
        var mvc=MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        String a="Bearer "+tokens.createToken(account("videoowner").getEmail(),"ROLE_USER");
        String b="Bearer "+tokens.createToken(account("viewer").getEmail(),"ROLE_USER");
        String id=mvc.perform(post("/api/houses").header("Authorization",a)
                .contentType("application/json").content("{\"title\":\"video sample\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String path="/api/houses/"+id;
        var signed=org.mockito.Mockito.mock(software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest.class);
        org.mockito.Mockito.when(signed.url()).thenReturn(java.net.URI.create("https://storage.invalid/example").toURL());
        org.mockito.Mockito.when(signer.presignPutObject(org.mockito.Mockito.any(
                software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest.class))).thenReturn(signed);
        mvc.perform(post(path+"/video-upload-url").param("bytes","42").header("Authorization",b)).andExpect(status().isForbidden());
        mvc.perform(post(path+"/video-upload-url").param("bytes","42").header("Authorization",a))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store"));
        mvc.perform(post(path+"/video-complete").header("Authorization",a)).andExpect(status().isOk());
        mvc.perform(get(path).header("Authorization",b)).andExpect(jsonPath("$.videoUrl").doesNotExist())
                .andExpect(jsonPath("$.videoStatus").value("PROCESSING"));
        org.mockito.Mockito.when(storage.headObject(org.mockito.Mockito.any(software.amazon.awssdk.services.s3.model.HeadObjectRequest.class)))
                .thenReturn(software.amazon.awssdk.services.s3.model.HeadObjectResponse.builder().contentLength(214L).build());
        mvc.perform(post(path+"/video-refresh").header("Authorization",a)).andExpect(content().string("COMPLETED"));
        mvc.perform(get(path).header("Authorization",b)).andExpect(jsonPath("$.videoUrl").isString());
        mvc.perform(delete(path+"/video").header("Authorization",b)).andExpect(status().isForbidden());
        mvc.perform(delete(path+"/video").header("Authorization",a)).andExpect(status().isNoContent());
        mvc.perform(get(path).header("Authorization",a)).andExpect(status().isOk())
                .andExpect(jsonPath("$.videoStatus").value("NONE")).andExpect(jsonPath("$.videoUrl").doesNotExist());
        assertEquals(1,db.queryForObject("select count(*) from video_cleanup",Integer.class));
    }
}
