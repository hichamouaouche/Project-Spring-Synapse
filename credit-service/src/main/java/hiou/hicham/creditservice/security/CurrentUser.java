package hiou.hicham.creditservice.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;

/** Identite verifiee extraite du JWT. */
public record CurrentUser(String id, String name, boolean advisor, boolean analyst) {

    /** Personnel habilite a voir toutes les demandes de credit. */
    public boolean staff() {
        return advisor || analyst;
    }

    public static CurrentUser from(Authentication auth) {
        Jwt jwt = (Jwt) auth.getPrincipal();
        String name = jwt.getClaimAsString("name");
        if (name == null || name.isBlank()) name = jwt.getClaimAsString("preferred_username");
        return new CurrentUser(jwt.getSubject(), name, has(auth, "ROLE_CONSEILLER"), has(auth, "ROLE_ANALYSTE"));
    }

    private static boolean has(Authentication auth, String role) {
        return auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals(role));
    }
}
