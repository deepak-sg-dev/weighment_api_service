package com.suguna.weighment_api_service.security;

import com.suguna.weighment_api_service.config.JwtProperties;
import com.suguna.weighment_api_service.domain.SupervisorProfile;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;

@Service
public class JwtService {

    private static final String CLAIM_DEVICE_ID = "deviceId";
    private static final String CLAIM_SUPERVISOR_CODE = "supervisorCode";
    private static final String CLAIM_SUPERVISOR_NAME = "supervisorName";
    private static final String CLAIM_SUPERVISOR_MOBILE = "supervisorMobile";
    private static final String CLAIM_BRANCH_ID = "branchId";
    private static final String CLAIM_BRANCH_NAME = "branchName";
    private static final String CLAIM_LEDGER_ID = "ledgerId";
    private static final String CLAIM_VEHICLE_NO = "vehicleNo";

    // COMMON CLAIMS
    private static final String CLAIM_USER_TYPE = "userType";
    private static final String CLAIM_USERNAME = "username";
    private static final String CLAIM_ROLE = "role";
    private static final String CLAIM_TOKEN_TYPE = "tokenType";

    // 7 days in milliseconds for refresh token
    private static final long ADMIN_REFRESH_EXPIRATION_MS = 1000L * 60 * 60 * 24 * 7;

    private final JwtProperties jwtProperties;
    private final SecretKey secretKey;

    public JwtService(JwtProperties jwtProperties) {
        this.jwtProperties = jwtProperties;
        this.secretKey = resolveKey(jwtProperties.getSecretKey());
    }

    /**
     * APP JWT TOKEN
     */
    public String generateAccessToken(
            String deviceId,
            SupervisorProfile supervisor) {
        return generateAccessToken(deviceId, supervisor, "APP", null);
    }

    public String generateAccessToken(
            String deviceId,
            SupervisorProfile supervisor,
            String userType,
            String vehicleNo) {

        Instant now = Instant.now();
        Instant expiry =
                now.plusMillis(jwtProperties.getExpirationTime());
        String type = userType == null || userType.isBlank() ? "APP" : userType.trim();

        var builder = Jwts.builder()
                .subject(supervisor.getId())
                .claim(CLAIM_USER_TYPE, type)
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiry))
                .claim(CLAIM_DEVICE_ID, deviceId);
        putClaim(builder, CLAIM_SUPERVISOR_CODE, supervisor.getCode());
        putClaim(builder, CLAIM_SUPERVISOR_NAME, supervisor.getName());
        putClaim(builder, CLAIM_SUPERVISOR_MOBILE, supervisor.getMobile());
        putClaim(builder, CLAIM_BRANCH_ID, supervisor.getBranchId());
        putClaim(builder, CLAIM_BRANCH_NAME, supervisor.getBranchName());
        if (supervisor.getLedgerId() != null) {
            builder.claim(CLAIM_LEDGER_ID, supervisor.getLedgerId());
        }
        putClaim(builder, CLAIM_VEHICLE_NO, vehicleNo);
        return builder.signWith(secretKey).compact();
    }

    private static void putClaim(io.jsonwebtoken.JwtBuilder builder, String name, String value) {
        if (value != null && !value.isBlank()) {
            builder.claim(name, value.trim());
        }
    }

    /**
     * ADMIN JWT TOKEN
     */
    public String generateAdminAccessToken(
            Long userId,
            String username,
            String role) {

        Instant now = Instant.now();
        Instant expiry =
                now.plusMillis(jwtProperties.getExpirationTime());

        return Jwts.builder()
                .subject(String.valueOf(userId))
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiry))
                .claim(CLAIM_USER_TYPE, "ADMIN")
                .claim(CLAIM_USERNAME, username)
                .claim(CLAIM_ROLE, role)
                .signWith(secretKey)
                .compact();
    }

    /**
     * ADMIN REFRESH TOKEN
     */
    public String generateAdminRefreshToken(
            Long userId,
            String username) {

        Instant now = Instant.now();
        Instant expiry = now.plusMillis(ADMIN_REFRESH_EXPIRATION_MS);

        return Jwts.builder()
                .subject(String.valueOf(userId))
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiry))
                .claim(CLAIM_USER_TYPE, "ADMIN")
                .claim(CLAIM_TOKEN_TYPE, "REFRESH")
                .claim(CLAIM_USERNAME, username)
                .signWith(secretKey)
                .compact();
    }

    /**
     * EXTRACT USER ID FROM ADMIN TOKEN
     */
    public Long extractUserId(String token) {
        Claims claims = extractClaims(token);
        String tokenType = claimAsString(claims, CLAIM_TOKEN_TYPE);
        String userType = claimAsString(claims, CLAIM_USER_TYPE);

        if (!"ADMIN".equals(userType) || !"REFRESH".equals(tokenType)) {
            throw new RuntimeException("Invalid refresh token type");
        }

        return Long.valueOf(claims.getSubject());
    }

    /**
     * EXTRACT ISSUED AT TIMESTAMP
     */
    public Date extractIssuedAt(String token) {
        return extractClaims(token).getIssuedAt();
    }

    /**
     * APP TOKEN PARSER
     */
    public Optional<AuthenticatedSupervisor> parseToken(
            String token) {

        try {

            Claims claims = Jwts.parser()
                    .verifyWith(secretKey)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();

            String userType =
                    claimAsString(claims, CLAIM_USER_TYPE);

            if (!"APP".equals(userType) && !"DRIVER".equals(userType)) {
                return Optional.empty();
            }

            SupervisorProfile supervisor =
                    SupervisorProfile.builder()
                            .id(claims.getSubject())
                            .code(claimAsString(
                                    claims,
                                    CLAIM_SUPERVISOR_CODE))
                            .name(claimAsString(
                                    claims,
                                    CLAIM_SUPERVISOR_NAME))
                            .mobile(claimAsString(
                                    claims,
                                    CLAIM_SUPERVISOR_MOBILE))
                            .branchId(claimAsString(
                                    claims,
                                    CLAIM_BRANCH_ID))
                            .branchName(claimAsString(
                                    claims,
                                    CLAIM_BRANCH_NAME))
                            .ledgerId(claimAsLong(claims, CLAIM_LEDGER_ID))
                            .active(true)
                            .build();

            String deviceId =
                    claimAsString(
                            claims,
                            CLAIM_DEVICE_ID);

            return Optional.of(
                    new AuthenticatedSupervisor(
                            deviceId,
                            supervisor,
                            userType,
                            claimAsString(claims, CLAIM_VEHICLE_NO)));

        } catch (RuntimeException ex) {
            return Optional.empty();
        }
    }

    /**
     * COMMON CLAIM EXTRACTION
     */
    public Claims extractClaims(String token) {

        return Jwts.parser()
                .verifyWith(secretKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    /**
     * COMMON TOKEN VALIDATION
     */
    public boolean isTokenValid(String token) {

        try {
            extractClaims(token);
            return true;
        } catch (Exception ex) {
            return false;
        }
    }

    private static String claimAsString(
            Claims claims,
            String name) {

        Object value = claims.get(name);

        return value == null
                ? null
                : String.valueOf(value);
    }

    private static Long claimAsLong(Claims claims, String name) {
        Object value = claims.get(name);
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value == null) {
            return null;
        }
        try {
            return Long.valueOf(String.valueOf(value).trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static SecretKey resolveKey(
            String secret) {

        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException(
                    "security.jwt.secret-key must be configured");
        }

        byte[] keyBytes;

        try {
            keyBytes = Decoders.BASE64.decode(secret);
        } catch (RuntimeException ex) {
            keyBytes = secret.getBytes(
                    StandardCharsets.UTF_8);
        }

        return Keys.hmacShaKeyFor(keyBytes);
    }
}
