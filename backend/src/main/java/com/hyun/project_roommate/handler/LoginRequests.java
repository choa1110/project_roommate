package com.hyun.project_roommate.handler;

import jakarta.servlet.http.*;
import org.springframework.security.oauth2.client.web.AuthorizationRequestRepository;
import org.springframework.security.oauth2.client.web.HttpSessionOAuth2AuthorizationRequestRepository;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;

// Keep the app challenge in the same state-checked request as the provider login.
public final class LoginRequests implements AuthorizationRequestRepository<OAuth2AuthorizationRequest> {
    public static final String CHALLENGE = "appChallenge";
    private static final String NATIVE = "nativeLogin";

    public static String callback(HttpServletRequest request, String web) {
        if ("beta".equals(request.getAttribute(NATIVE))) return "unihouse-beta://oauth2/callback";
        return Boolean.TRUE.equals(request.getAttribute(NATIVE)) ? "unihouse://oauth2/callback" : web;
    }
    private final HttpSessionOAuth2AuthorizationRequestRepository sessions =
            new HttpSessionOAuth2AuthorizationRequestRepository();

    @Override
    public OAuth2AuthorizationRequest loadAuthorizationRequest(HttpServletRequest request) {
        return sessions.loadAuthorizationRequest(request);
    }

    @Override
    public void saveAuthorizationRequest(OAuth2AuthorizationRequest auth, HttpServletRequest request,
                                         HttpServletResponse response) {
        String challenge = request.getParameter("challenge");
        if (auth != null && challenge != null && challenge.matches("[0-9a-f]{64}")) {
            auth = OAuth2AuthorizationRequest.from(auth).attributes(attrs -> {
                attrs.put(CHALLENGE, challenge);
                String platform = request.getParameter("platform");
                attrs.put(NATIVE, "beta".equals(platform) ? "beta" : "native".equals(platform));
            }).build();
        }
        sessions.saveAuthorizationRequest(auth, request, response);
    }

    @Override
    public OAuth2AuthorizationRequest removeAuthorizationRequest(HttpServletRequest request,
                                                                 HttpServletResponse response) {
        var auth = sessions.removeAuthorizationRequest(request, response);
        if (auth != null) {
            request.setAttribute(CHALLENGE, auth.getAttribute(CHALLENGE));
            request.setAttribute(NATIVE, auth.getAttribute(NATIVE));
        }
        return auth;
    }
}
