package com.eliteproperties.security;

/** What the JWT filter puts in the SecurityContext. */
public record AuthPrincipal(String userId, String email, String role) {}
