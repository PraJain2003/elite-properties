package com.eliteproperties.security;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/** Refresh tokens live in httpOnly cookies so page scripts can never read them. */
@Component
public class CookieService {
    private final boolean secure;
    private final String sameSite;

    public CookieService(@Value("${app.cookie.secure}") boolean secure, @Value("${app.cookie.same-site}") String sameSite) {
        this.secure = secure;
        this.sameSite = sameSite;
    }

    public static String name(String scope) {
        return "admin".equals(scope) ? "admin_refresh" : "user_refresh";
    }

    private static String path(String scope) {
        return "admin".equals(scope) ? "/api/users/admin" : "/api/users";
    }

    public void set(HttpServletResponse res, String scope, String value, Duration ttl) {
        add(res, ResponseCookie.from(name(scope), value).httpOnly(true).secure(secure).sameSite(sameSite)
                .path(path(scope)).maxAge(ttl).build());
    }

    public void clear(HttpServletResponse res, String scope) {
        add(res, ResponseCookie.from(name(scope), "").httpOnly(true).secure(secure).sameSite(sameSite)
                .path(path(scope)).maxAge(0).build());
    }

    public String read(HttpServletRequest req, String scope) {
        if (req.getCookies() == null) return null;
        for (Cookie c : req.getCookies()) if (c.getName().equals(name(scope))) return c.getValue();
        return null;
    }

    private static void add(HttpServletResponse res, ResponseCookie c) {
        res.addHeader(HttpHeaders.SET_COOKIE, c.toString());
    }
}
