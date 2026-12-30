package com.eliteproperties.controller;

import com.eliteproperties.dto.AuthDtos.*;
import com.eliteproperties.dto.UserDto;
import com.eliteproperties.security.AuthPrincipal;
import com.eliteproperties.security.CookieService;
import com.eliteproperties.service.AuthService;
import com.eliteproperties.service.AuthService.Session;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users")
public class AuthController {
    private final AuthService auth;
    private final CookieService cookies;

    public AuthController(AuthService auth, CookieService cookies) {
        this.auth = auth;
        this.cookies = cookies;
    }

    private Map<String, Object> sessionBody(Session s, boolean withUser) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("success", true);
        m.put("token", s.accessToken());
        if (withUser) m.put("user", UserDto.of(s.user()));
        return m;
    }

    @PostMapping("/register")
    public Map<String, Object> register(@Valid @RequestBody RegisterRequest r, HttpServletResponse res) {
        Session s = auth.register(r);
        cookies.set(res, "user", s.refreshToken(), s.refreshTtl());
        Map<String, Object> m = sessionBody(s, true);
        m.put("message", "Account created. Welcome to Elite Properties!");
        return m;
    }

    @PostMapping("/login")
    public Map<String, Object> login(@Valid @RequestBody LoginRequest r, HttpServletRequest req, HttpServletResponse res) {
        Session s = auth.login(r, req.getRemoteAddr(), false);
        cookies.set(res, "user", s.refreshToken(), s.refreshTtl());
        return sessionBody(s, true);
    }

    @PostMapping("/admin")
    public Map<String, Object> adminLogin(@Valid @RequestBody LoginRequest r, HttpServletRequest req, HttpServletResponse res) {
        Session s = auth.login(r, req.getRemoteAddr(), true);
        cookies.set(res, "admin", s.refreshToken(), s.refreshTtl());
        return sessionBody(s, false);
    }

    @PostMapping("/refresh")
    public Map<String, Object> refresh(HttpServletRequest req, HttpServletResponse res) {
        return doRefresh("user", req, res);
    }

    @PostMapping("/admin/refresh")
    public Map<String, Object> adminRefresh(HttpServletRequest req, HttpServletResponse res) {
        return doRefresh("admin", req, res);
    }

    private Map<String, Object> doRefresh(String scope, HttpServletRequest req, HttpServletResponse res) {
        try {
            Session s = auth.refresh(cookies.read(req, scope), scope);
            cookies.set(res, scope, s.refreshToken(), s.refreshTtl());
            return sessionBody(s, false);
        } catch (RuntimeException e) {
            cookies.clear(res, scope);
            throw e;
        }
    }

    @PostMapping("/logout")
    public Map<String, Object> logout(HttpServletRequest req, HttpServletResponse res) {
        auth.logout(cookies.read(req, "user"));
        cookies.clear(res, "user");
        return Map.of("success", true, "message", "Logged out");
    }

    @PostMapping("/admin/logout")
    public Map<String, Object> adminLogout(HttpServletRequest req, HttpServletResponse res) {
        auth.logout(cookies.read(req, "admin"));
        cookies.clear(res, "admin");
        return Map.of("success", true, "message", "Logged out");
    }

    @GetMapping("/me")
    public UserDto me(@AuthenticationPrincipal AuthPrincipal p) {
        return auth.me(p.userId());
    }

    @PutMapping("/me")
    public Map<String, Object> updateProfile(@AuthenticationPrincipal AuthPrincipal p, @Valid @RequestBody ProfileRequest r,
                                             HttpServletResponse res) {
        Object[] result = auth.updateProfile(p.userId(), r);
        boolean passwordChanged = (boolean) result[1];
        if (passwordChanged) {
            cookies.clear(res, "user");
            return Map.of("success", true, "sessionRevoked", true, "message", "Password changed. Please sign in again.", "user", result[0]);
        }
        return Map.of("success", true, "message", "Profile updated successfully", "user", result[0]);
    }

    @PostMapping("/forgot")
    public Map<String, Object> forgot(@Valid @RequestBody EmailRequest r) {
        auth.forgotPassword(r.email());
        return Map.of("success", true, "message", "If an account with that email exists, a reset link has been sent.");
    }

    @PostMapping("/reset/{token}")
    public Map<String, Object> reset(@PathVariable String token, @Valid @RequestBody ResetRequest r) {
        auth.resetPassword(token, r);
        return Map.of("success", true, "message", "Password reset successful");
    }

    /** Accounts are verified at sign-up, so these endpoints exist only for older links and clients. */
    @GetMapping("/verify/{token}")
    public Map<String, Object> verify(@PathVariable String token) {
        return Map.of("success", true, "message", "Your account is already verified. You can sign in.");
    }

    @PostMapping("/resend-verification")
    public Map<String, Object> resend(@Valid @RequestBody EmailRequest r) {
        return Map.of("success", true, "message", "Your account is already verified. You can sign in.");
    }
}
