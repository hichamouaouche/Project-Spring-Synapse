package hiou.hicham.customerservice.onboarding;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

/**
 * API d'administration Keycloak avec un compte de service dédié (rôle manage-users seulement).
 * Le seul rôle jamais attribué par ce code est CLIENT. L'opération est idempotente.
 */
@Component
public class KeycloakIdentityProvider implements IdentityProvider {
    private final RestClient http = RestClient.create();
    private final String baseUrl, clientId, clientSecret, roleId;

    public KeycloakIdentityProvider(@Value("${keycloak.base-url}") String baseUrl,
                                    @Value("${keycloak.client-id}") String clientId,
                                    @Value("${keycloak.client-secret}") String clientSecret,
                                    @Value("${keycloak.client-role-id}") String roleId) {
        this.baseUrl = baseUrl;
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.roleId = roleId;
    }

    @Override
    public void grantClientRole(String userId) {
        var form = new LinkedMultiValueMap<String, String>();
        form.add("grant_type", "client_credentials");
        form.add("client_id", clientId);
        form.add("client_secret", clientSecret);
        Map<?, ?> token = http.post().uri(baseUrl + "/realms/ebank/protocol/openid-connect/token")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form).retrieve().body(Map.class);
        http.post().uri(baseUrl + "/admin/realms/ebank/users/{id}/role-mappings/realm", userId)
                .headers(h -> h.setBearerAuth((String) token.get("access_token")))
                .contentType(MediaType.APPLICATION_JSON)
                .body(List.of(Map.of("id", roleId, "name", "CLIENT")))
                .retrieve().toBodilessEntity();
    }
}
