package com.boilerplate.app.module.auth.security;

import com.boilerplate.app.module.auth.entity.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class JwtService {

    private static final String CLAIM_TYPE = "type";
    private static final String CLAIM_ROLE = "role";
    private static final String CLAIM_UID = "uid";
    private static final String TYPE_ACCESS = "access";
    private static final String TYPE_REFRESH = "refresh";

    private final JwtProperties jwtProperties;

    public String generateAccessToken(User user) {
        return buildToken(
                user,
                Map.of(
                        CLAIM_TYPE, TYPE_ACCESS,
                        CLAIM_ROLE, user.getRole().name(),
                        CLAIM_UID, user.getId().toString()
                ),
                jwtProperties.accessTokenExpirationMs()
        );
    }

    public String generateRefreshToken(User user) {
        return buildToken(
                user,
                Map.of(
                        CLAIM_TYPE, TYPE_REFRESH,
                        CLAIM_UID, user.getId().toString()
                ),
                jwtProperties.refreshTokenExpirationMs()
        );
    }

    public String extractSubject(String token) {
        return parseClaims(token).getSubject();
    }

    public String extractUserId(String token) {
        return parseClaims(token).get(CLAIM_UID, String.class);
    }

    public boolean isAccessTokenValid(String token, String expectedSubject) {
        return isTokenValid(token, expectedSubject, TYPE_ACCESS);
    }

    public boolean isRefreshTokenValid(String token) {
        try {
            Claims claims = parseClaims(token);
            return TYPE_REFRESH.equals(claims.get(CLAIM_TYPE, String.class))
                    && claims.getExpiration().after(new Date());
        } catch (JwtException | IllegalArgumentException ex) {
            return false;
        }
    }

    public long getAccessTokenExpirationSeconds() {
        return jwtProperties.accessTokenExpirationMs() / 1000;
    }

    private boolean isTokenValid(String token, String expectedSubject, String expectedType) {
        try {
            Claims claims = parseClaims(token);
            return expectedSubject.equalsIgnoreCase(claims.getSubject())
                    && expectedType.equals(claims.get(CLAIM_TYPE, String.class))
                    && claims.getExpiration().after(new Date());
        } catch (JwtException | IllegalArgumentException ex) {
            return false;
        }
    }

    private String buildToken(User user, Map<String, Object> extraClaims, long expirationMs) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + expirationMs);

        return Jwts.builder()
                .claims(extraClaims)
                .subject(user.getEmail())
                .issuer(jwtProperties.issuer())
                .issuedAt(now)
                .expiration(expiry)
                .signWith(signingKey())
                .compact();
    }

    private Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(signingKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    private SecretKey signingKey() {
        byte[] keyBytes;
        try {
            keyBytes = Decoders.BASE64.decode(jwtProperties.secret());
        } catch (IllegalArgumentException ex) {
            keyBytes = jwtProperties.secret().getBytes(StandardCharsets.UTF_8);
        }
        return Keys.hmacShaKeyFor(keyBytes);
    }
}
