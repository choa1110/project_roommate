package com.hyun.project_roommate;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.*;
import static org.junit.jupiter.api.Assertions.*;

class NeonStagingTest {
    @Test void connection() {
        String url = "postgresql://test:a%3Ab@ep-test.c1.ap-southeast-1.aws.neon.tech/neondb?sslmode=disable";
        assertEquals("a:b", NeonStaging.connection(url).get("DB_PASSWORD"));
        assertEquals("neondb", NeonStaging.connection(url.replace(".c1.", ".c-2.")).get("NEON_DATABASE"));
        assertThrows(IllegalArgumentException.class, () -> NeonStaging.connection(url.replace("ap-southeast-1", "us-east-1")));
        for (String bad : new String[]{url.replace("ep-test", "ep-test-pooler"),
                url.replace(".tech", ".tech.invalid"), url.replace("a%3", "a%Z")}) {
            var e = assertThrows(IllegalArgumentException.class, () -> NeonStaging.connection(bad));
            assertNull(e.getCause());
            assertFalse(e.getMessage().contains("test:"));
        }
    }

    @Test void gate() throws Exception {
        for (String uri : new String[]{"/healthz", "/oauth2/authorization/google", "/api/staging/app", "/members/me", "/"}) {
            var res = new MockHttpServletResponse();
            new LockedStagingFilter().doFilter(new MockHttpServletRequest("GET", uri), res,
                    (a,b) -> fail("Unexpected fallthrough"));
            assertEquals(uri.equals("/healthz") ? 200 : 403, res.getStatus());
        }
    }
}
