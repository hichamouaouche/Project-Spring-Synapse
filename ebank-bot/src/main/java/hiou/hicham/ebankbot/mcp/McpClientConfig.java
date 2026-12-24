package hiou.hicham.ebankbot.mcp;

import hiou.hicham.ebankbot.security.KeycloakTokenProvider;
import io.modelcontextprotocol.client.transport.customizer.McpSyncHttpClientRequestCustomizer;
import org.springframework.ai.mcp.McpToolFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class McpClientConfig {

    /** Prefixe des outils de credit-service reserves au code Java du bot (jamais proposes au LLM). */
    public static final String RESTRICTED_PREFIX = "telegram_";

    /** Chaque requete MCP porte un jeton Keycloak frais du compte de service "ebank-bot". */
    @Bean
    McpSyncHttpClientRequestCustomizer bearerTokenCustomizer(KeycloakTokenProvider tokens) {
        return (builder, method, endpoint, body, context) ->
                builder.header("Authorization", "Bearer " + tokens.token());
    }

    /**
     * Le LLM ne voit que les outils clients/comptes : les outils de depot de credit sont exclus,
     * pour qu'aucune conversation libre ne puisse creer une demande sans confirmation explicite.
     */
    @Bean
    McpToolFilter hideRestrictedTools() {
        return (connection, tool) -> !tool.name().startsWith(RESTRICTED_PREFIX);
    }
}
