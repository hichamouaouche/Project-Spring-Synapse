package hiou.hicham.ebankbot.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.util.Map;

/** Jeton d'acces du compte de service "ebank-bot" (flux client_credentials), renouvele avant son expiration. */
@Component
public class KeycloakTokenProvider {

    private final RestClient http = RestClient.create();
    private final String tokenUrl;
    private final String clientId;
    private final String clientSecret;

    private String token;
    private Instant expiresAt = Instant.EPOCH;

    public KeycloakTokenProvider(@Value("${bot.keycloak.token-url}") String tokenUrl,
                                 @Value("${bot.keycloak.client-id}") String clientId,
                                 @Value("${bot.keycloak.client-secret}") String clientSecret) {
        this.tokenUrl = tokenUrl;
        this.clientId = clientId;
        this.clientSecret = clientSecret;
    }

    public synchronized String token() {
        if (token == null || Instant.now().isAfter(expiresAt.minusSeconds(30))) {
            MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
            form.add("grant_type", "client_credentials");
            form.add("client_id", clientId);
            form.add("client_secret", clientSecret);
            @SuppressWarnings("unchecked")
            Map<String, Object> body = http.post().uri(tokenUrl)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form)
                    .retrieve().body(Map.class);
            token = (String) body.get("access_token");
            expiresAt = Instant.now().plusSeconds(((Number) body.get("expires_in")).longValue());
        }
        return token;
    }
}
