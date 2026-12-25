package hiou.hicham.ebankbot;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** Le contexte démarre sans clé, sans Keycloak, sans serveur MCP ni connexion à Telegram. */
@SpringBootTest(properties = {
        "spring.ai.openai.api-key=test",
        "spring.ai.mcp.client.initialized=false",
        "spring.ai.mcp.client.toolcallback.enabled=false",
        "spring.cloud.discovery.enabled=false",
        "eureka.client.enabled=false",
        "telegram.enabled=false",
        "telegram.token=test",
        "discord.token=",
        "spring.config.import="
})
class EbankBotApplicationTests {

    @MockitoBean
    com.zgamelogic.discord.components.DiscordBot discord; // pas de connexion à Discord

    /** Aucun outil MCP pendant le test : l'agent IA reçoit une liste vide. */
    @TestConfiguration
    static class SansOutils {
        @Bean
        ToolCallbackProvider outils() {
            return () -> new ToolCallback[0];
        }
    }

    @Test
    void contextLoads() {
    }

}
