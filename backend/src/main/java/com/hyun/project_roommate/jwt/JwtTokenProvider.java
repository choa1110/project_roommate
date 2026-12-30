package com.hyun.project_roommate.jwt;

import io.jsonwebtoken.*;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

import java.security.Key;
import java.util.Arrays;
import java.util.Collection;
import java.util.Date;
import java.util.stream.Collectors;

@Component
public class JwtTokenProvider {

    private final com.hyun.project_roommate.repository.MemberRepository members;
    private final Key key;
    private final long tokenValidityInMilliseconds;
    private final com.hyun.project_roommate.service.BetaAccess access;

    public JwtTokenProvider(@Value("${jwt.secret}") String secret,
                            @Value("${jwt.expiration}") long tokenValidityInMilliseconds,
                            com.hyun.project_roommate.repository.MemberRepository members,
                            com.hyun.project_roommate.service.BetaAccess access) {
        this.access = access;
        this.members = members;
        byte[] keyBytes = Decoders.BASE64.decode(secret);
        this.key = Keys.hmacShaKeyFor(keyBytes);
        this.tokenValidityInMilliseconds = tokenValidityInMilliseconds;
    }

    public String createToken(String email, String role) {
        var member = members.findByEmail(email).orElseThrow();
        Date now = new Date();
        Date validity = new Date(now.getTime() + this.tokenValidityInMilliseconds);

        return Jwts.builder()
                .setSubject(email)
                .claim("role", role)
                .claim("mid", member.getId())
                .claim("ver", member.getSessionVersion())
                .setIssuedAt(now)
                .setExpiration(validity)
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();
    }

    public Authentication getAuthentication(String token) {
        Claims claims = parseClaims(token);

        Collection<? extends GrantedAuthority> authorities =
                Arrays.stream(new String[]{claims.get("role").toString()})
                        .map(SimpleGrantedAuthority::new)
                        .collect(Collectors.toList());

        UserDetails principal = new User(claims.getSubject(), "", authorities);

        var authentication = new UsernamePasswordAuthenticationToken(principal, "", authorities);
        authentication.setDetails(new Session(claims.get("mid", Long.class), claims.get("ver", Long.class),
                claims.getExpiration().getTime()));
        return authentication;
    }


    public static Long sessionMember(java.security.Principal p) {
        return p instanceof Authentication auth && auth.getDetails() instanceof Session s ? s.id() : null;
    }

    private record Session(long id, long version, long expiry) {}

    public boolean current(java.security.Principal principal, boolean accountOnly) {
        return current(principal, accountOnly, accountOnly);
    }

    public boolean current(java.security.Principal principal, boolean accountOnly, boolean onboarding) {
        if (!(principal instanceof Authentication auth) || !(auth.getDetails() instanceof Session s)
                  || s.expiry() <= System.currentTimeMillis() || !access.allows(auth.getName())) return false;
        return members.matchingSession(s.id(), auth.getName(), s.version(), accountOnly, onboarding, java.time.Instant.now()) == 1;
    }

    // 토큰 유효성 검증
    public boolean validateToken(String token) {
        try {
            Claims c = parseClaims(token);
            return c.get("mid", Long.class) != null && c.get("ver", Long.class) != null && c.getExpiration() != null;
        } catch (JwtException | IllegalArgumentException invalid) {
            return false;
        }
    }

    private Claims parseClaims(String token) {
        return Jwts.parserBuilder()
                .setSigningKey(key)
                .build()
                .parseClaimsJws(token)
                .getBody();
    }
}
