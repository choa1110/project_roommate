package com.hyun.project_roommate.handler;

import com.hyun.project_roommate.service.LoginCodes;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;
import org.jspecify.annotations.NonNull;

import java.io.IOException;

@Component
public class OAuth2SuccessHandler extends SimpleUrlAuthenticationSuccessHandler {

    private final LoginCodes codes;

    public OAuth2SuccessHandler(LoginCodes codes) {
        this.codes = codes;
    }

    @Override
    public void onAuthenticationSuccess(@NonNull HttpServletRequest request, @NonNull HttpServletResponse response, @NonNull Authentication authentication) throws IOException {

        OAuth2User user = (OAuth2User) authentication.getPrincipal();
        String email = user == null ? null : user.getAttribute("email");
        String challenge = (String) request.getAttribute(LoginRequests.CHALLENGE);
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("Referrer-Policy", "no-referrer");
        var target = UriComponentsBuilder.fromUriString(LoginRequests.callback(request, callback));
        if (email == null || challenge == null) {
            target.queryParam("error", "auth_failed");
        } else {
            target.queryParam("code", codes.issue(email, challenge));
        }
        response.sendRedirect(target.build().toUriString());
    }

    @org.springframework.beans.factory.annotation.Value("${APP_LOGIN_CALLBACK:unihouse://oauth2/callback}")
    private String callback;

}
