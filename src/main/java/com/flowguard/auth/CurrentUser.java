package com.flowguard.auth;

import org.springframework.security.oauth2.jwt.Jwt;

/** The user who sent the request, read from a token that Spring Security has already checked. */
public record CurrentUser(Long id, boolean isAdmin) {

    public static CurrentUser from(Jwt jwt) {
        boolean isAdmin = Role.ADMIN.name().equals(jwt.getClaimAsString(SecurityConfig.ROLE_CLAIM));
        return new CurrentUser(Long.valueOf(jwt.getSubject()), isAdmin);
    }
}
