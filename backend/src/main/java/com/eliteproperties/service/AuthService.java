package com.eliteproperties.service;

import com.eliteproperties.dto.AuthDtos.*;
import com.eliteproperties.dto.UserDto;
import com.eliteproperties.entity.PasswordResetToken;
import com.eliteproperties.entity.RefreshToken;
import com.eliteproperties.entity.Role;
import com.eliteproperties.entity.User;
import com.eliteproperties.exception.ApiException;
import com.eliteproperties.repository.PasswordResetTokenRepository;
import com.eliteproperties.repository.RefreshTokenRepository;
import com.eliteproperties.repository.UserRepository;
import com.eliteproperties.security.AccountPolicy;
import com.eliteproperties.security.JwtService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final String GENERIC_LOGIN_ERROR = "Invalid email or password.";

    /** Result of a successful sign-in: the short-lived access token plus the refresh token for the cookie. */
    public record Session(String accessToken, String refreshToken, Duration refreshTtl, User user) {}

    private final UserRepository users;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordResetTokenRepository resetTokens;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final LoginThrottle throttle;
    private final ActivityLogService activity;
    private final long refreshDays;
    private final String websiteUrl;

    public AuthService(UserRepository users, RefreshTokenRepository refreshTokens, PasswordResetTokenRepository resetTokens,
                       PasswordEncoder encoder, JwtService jwt, LoginThrottle throttle, ActivityLogService activity,
                       @Value("${app.jwt.refresh-days}") long refreshDays, @Value("${app.website-url}") String websiteUrl) {
        this.users = users;
        this.refreshTokens = refreshTokens;
        this.resetTokens = resetTokens;
        this.encoder = encoder;
        this.jwt = jwt;
        this.throttle = throttle;
        this.activity = activity;
        this.refreshDays = refreshDays;
        this.websiteUrl = websiteUrl;
    }

    @Transactional
    public Session register(RegisterRequest r) {
        String email = r.email().trim().toLowerCase();
        if (users.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflict("An account with this email already exists.");
        }
        User u = new User();
        u.setName(r.name().trim());
        u.setEmail(email);
        u.setPasswordHash(encoder.encode(r.password()));
        u.setRole(Role.USER);
        users.save(u);
        activity.recordAs("user", u.getId(), email, "USER_REGISTERED", "user", u.getId(), null);
        return issue(u, "user", false);
    }

    @Transactional
    public Session login(LoginRequest r, String ip, boolean admin) {
        String email = r.email().trim().toLowerCase();
        String key = (admin ? "admin:" : "user:") + email + "|" + ip;
        throttle.check(key);
        User u = users.findByEmailIgnoreCase(email).orElse(null);
        boolean roleOk = u != null && (admin ? u.getRole() == Role.ADMIN : u.getRole() == Role.USER);
        if (!roleOk || !encoder.matches(r.password(), u.getPasswordHash())) {
            throttle.failed(key);
            activity.recordAs("system", null, email, admin ? "ADMIN_LOGIN_FAILED" : "LOGIN_FAILED", "user", u == null ? null : u.getId(), null);
            throw new ApiException(HttpStatus.UNAUTHORIZED, GENERIC_LOGIN_ERROR, "INVALID_CREDENTIALS", java.util.Map.of());
        }
        String denial = AccountPolicy.denial(u);
        if (denial != null) throw ApiException.forbidden(denial);
        throttle.succeeded(key);
        activity.recordAs(admin ? "admin" : "user", u.getId(), email, admin ? "ADMIN_LOGIN" : "USER_LOGIN", "session", u.getId(), null);
        return issue(u, admin ? "admin" : "user", Boolean.TRUE.equals(r.rememberMe()) || admin);
    }

    private Session issue(User u, String scope, boolean remember) {
        Duration ttl = Duration.ofDays(remember ? Math.max(refreshDays, 30) : refreshDays);
        String raw = JwtService.randomToken();
        RefreshToken t = new RefreshToken();
        t.setUser(u);
        t.setScope(scope);
        t.setTokenHash(sha256(raw));
        t.setExpiresAt(Instant.now().plus(ttl));
        refreshTokens.save(t);
        return new Session(jwt.issueAccessToken(u), raw, ttl, u);
    }

    /** Exchanges a refresh cookie for a new access token and rotates the refresh token. */
    @Transactional
    public Session refresh(String rawToken, String scope) {
        if (rawToken == null || rawToken.isBlank()) throw ApiException.unauthorized("Session expired. Please sign in again.");
        RefreshToken t = refreshTokens.findByTokenHash(sha256(rawToken)).orElse(null);
        if (t == null || t.isRevoked() || !t.getScope().equals(scope) || t.getExpiresAt().isBefore(Instant.now())) {
            throw ApiException.unauthorized("Session expired. Please sign in again.");
        }
        User u = t.getUser();
        String denial = AccountPolicy.denial(u);
        if (denial != null) {
            t.setRevoked(true);
            throw ApiException.forbidden(denial);
        }
        t.setRevoked(true);
        Duration remaining = Duration.between(Instant.now(), t.getExpiresAt());
        String raw = JwtService.randomToken();
        RefreshToken next = new RefreshToken();
        next.setUser(u);
        next.setScope(scope);
        next.setTokenHash(sha256(raw));
        next.setExpiresAt(t.getExpiresAt());
        refreshTokens.save(next);
        return new Session(jwt.issueAccessToken(u), raw, remaining, u);
    }

    @Transactional
    public void logout(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) return;
        refreshTokens.findByTokenHash(sha256(rawToken)).ifPresent(t -> {
            t.setRevoked(true);
            activity.recordAs("admin".equals(t.getScope()) ? "admin" : "user", t.getUser().getId(), t.getUser().getEmail(),
                    "LOGOUT", "session", t.getUser().getId(), null);
        });
    }

    @Transactional(readOnly = true)
    public UserDto me(String userId) {
        return UserDto.of(users.findById(userId).orElseThrow(() -> ApiException.notFound("User not found")));
    }

    @Transactional
    public Object[] updateProfile(String userId, ProfileRequest r) {
        User u = users.findById(userId).orElseThrow(() -> ApiException.notFound("User not found"));
        if (r.name() != null) {
            if (r.name().isBlank()) throw ApiException.badRequest("Name cannot be empty", "name");
            u.setName(r.name().trim());
        }
        boolean passwordChanged = false;
        if (r.newPassword() != null && !r.newPassword().isEmpty()) {
            if (r.currentPassword() == null || !encoder.matches(r.currentPassword(), u.getPasswordHash())) {
                throw ApiException.badRequest("Current password is incorrect", "currentPassword");
            }
            u.setPasswordHash(encoder.encode(r.newPassword()));
            refreshTokens.revokeAllForUser(u.getId());
            passwordChanged = true;
        }
        users.save(u);
        activity.recordAs("user", u.getId(), u.getEmail(), passwordChanged ? "PASSWORD_CHANGED" : "PROFILE_UPDATED", "user", u.getId(), null);
        return new Object[]{UserDto.of(u), passwordChanged};
    }

    /** Always succeeds from the caller's view so accounts cannot be discovered. The link is logged (no email provider is configured). */
    @Transactional
    public void forgotPassword(String emailRaw) {
        users.findByEmailIgnoreCaseAndRole(emailRaw.trim(), Role.USER).ifPresent(u -> {
            String raw = JwtService.randomToken();
            PasswordResetToken t = new PasswordResetToken();
            t.setUser(u);
            t.setTokenHash(sha256(raw));
            t.setExpiresAt(Instant.now().plus(Duration.ofHours(1)));
            resetTokens.save(t);
            log.info("Password reset link for {}: {}/reset/{}", u.getEmail(), websiteUrl, raw);
            activity.recordAs("user", u.getId(), u.getEmail(), "PASSWORD_RESET_REQUESTED", "user", u.getId(), null);
        });
    }

    @Transactional
    public void resetPassword(String rawToken, ResetRequest r) {
        PasswordResetToken t = resetTokens.findByTokenHash(sha256(rawToken)).orElse(null);
        if (t == null || t.isUsed() || t.getExpiresAt().isBefore(Instant.now())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid or expired token", "INVALID_TOKEN", java.util.Map.of());
        }
        User u = t.getUser();
        u.setPasswordHash(encoder.encode(r.password()));
        t.setUsed(true);
        refreshTokens.revokeAllForUser(u.getId());
        activity.recordAs("user", u.getId(), u.getEmail(), "PASSWORD_RESET", "user", u.getId(), null);
    }

    static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
