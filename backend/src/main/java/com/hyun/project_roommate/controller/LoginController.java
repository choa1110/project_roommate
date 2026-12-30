package com.hyun.project_roommate.controller;

import com.hyun.project_roommate.jwt.JwtTokenProvider;
import com.hyun.project_roommate.service.LoginCodes;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class LoginController {
    private final LoginCodes codes;
    private final JwtTokenProvider tokens;

    public record Exchange(String code, String verifier) {
        @Override public String toString() { return "Exchange[redacted]"; }
    }

    @PostMapping(value = "/login/exchange", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, String>> exchange(@RequestBody Exchange input) {
        return codes.consume(input.code(), input.verifier())
                .map(email -> ResponseEntity.ok().cacheControl(CacheControl.noStore())
                        .body(Map.of("token", tokens.createToken(email, "ROLE_USER"))))
                .orElseGet(() -> ResponseEntity.status(401).cacheControl(CacheControl.noStore()).build());
    }
}
