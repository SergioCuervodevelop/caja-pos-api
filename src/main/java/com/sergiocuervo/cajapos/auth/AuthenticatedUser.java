package com.sergiocuervo.cajapos.auth;

import com.sergiocuervo.cajapos.user.Role;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.List;

/**
 * Datos del usuario que vienen dentro del token: evita consultar la base en cada petición.
 */
public record AuthenticatedUser(Long id, String username, Role role) {

    public static AuthenticatedUser from(Jwt jwt) {
        List<String> roles = jwt.getClaimAsStringList(TokenService.ROLES_CLAIM);
        return new AuthenticatedUser(
                Long.valueOf(jwt.getSubject()),
                jwt.getClaimAsString(TokenService.USERNAME_CLAIM),
                Role.valueOf(roles.get(0)));
    }

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }
}
