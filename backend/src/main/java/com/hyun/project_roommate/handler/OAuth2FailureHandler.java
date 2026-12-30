package com.hyun.project_roommate.handler;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;
import org.jspecify.annotations.NonNull;
import java.io.IOException;

@Component
public class OAuth2FailureHandler implements AuthenticationFailureHandler {

    @Override
    public void onAuthenticationFailure(@NonNull HttpServletRequest request,@NonNull HttpServletResponse response, @NonNull AuthenticationException exception) throws IOException {


        response.setHeader("Cache-Control", "no-store");
        response.setHeader("Referrer-Policy", "no-referrer");
        String targetUrl = LoginRequests.callback(request, callback);
        String finalUrl = UriComponentsBuilder.fromUriString(targetUrl)
                .queryParam("error", "auth_failed")
                .build().toUriString();


        response.sendRedirect(finalUrl);
    }

    @org.springframework.beans.factory.annotation.Value("${APP_LOGIN_CALLBACK:unihouse://oauth2/callback}")
    private String callback;

}
