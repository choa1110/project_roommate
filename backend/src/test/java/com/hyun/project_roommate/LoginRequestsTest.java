package com.hyun.project_roommate;

import com.hyun.project_roommate.handler.LoginRequests;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.*;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import static org.junit.jupiter.api.Assertions.*;

class LoginRequestsTest {
    @Test void challengeBelongsToValidatedState() {
        checkCallback("native", "unihouse://oauth2/callback");
        checkCallback("beta", "unihouse-beta://oauth2/callback");
        checkCallback("https://ignored.invalid", "web");
    }

    private void checkCallback(String platform, String expected) {
        var repo = new LoginRequests();
        var request = new MockHttpServletRequest();
        var response = new MockHttpServletResponse();
        var auth = OAuth2AuthorizationRequest.authorizationCode()
                .authorizationUri("https://example.invalid").clientId("test").state("original").build();
        String challenge = "a".repeat(64);
        request.setParameter("challenge", challenge);
        request.setParameter("platform", platform);
        repo.saveAuthorizationRequest(auth, request, response);
        request.setParameter("platform", "https://ignored.invalid");
        request.setParameter("challenge", "b".repeat(64));
        request.setParameter("state", "wrong");
        assertNull(repo.removeAuthorizationRequest(request, response));
        assertNull(request.getAttribute(LoginRequests.CHALLENGE));
        assertEquals("web",LoginRequests.callback(request,"web"));
        request.setParameter("state", "original");
        assertNotNull(repo.removeAuthorizationRequest(request, response));
        assertEquals(challenge, request.getAttribute(LoginRequests.CHALLENGE));
        assertEquals(expected,LoginRequests.callback(request,"web"));
        assertNull(repo.removeAuthorizationRequest(request, response));
    }
}
