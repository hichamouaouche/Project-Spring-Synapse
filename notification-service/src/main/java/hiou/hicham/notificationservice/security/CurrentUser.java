package hiou.hicham.notificationservice.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;

/** Identite verifiee extraite du JWT. */
public record CurrentUser(String id, String name, boolean advisor) {

    public static CurrentUser from(Authentication auth) {
        Jwt jwt = (Jwt) auth.getPrincipal();
        String name = jwt.getClaimAsString("name");
        if (name == null || name.isBlank()) name = jwt.getClaimAsString("preferred_username");
        boolean advisor = auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_CONSEILLER"));
        return new CurrentUser(jwt.getSubject(), name, advisor);
    }
}
