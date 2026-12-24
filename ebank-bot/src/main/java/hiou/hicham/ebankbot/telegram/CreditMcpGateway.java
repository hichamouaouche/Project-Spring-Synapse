package hiou.hicham.ebankbot.telegram;

import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.spec.McpSchema;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** Appelle les outils MCP de credit-service (telegram_*) avec le jeton du compte de service du bot. */
@Component
public class CreditMcpGateway implements CreditPort {

    private static final Logger log = LoggerFactory.getLogger(CreditMcpGateway.class);

    private final List<McpSyncClient> clients;
    private final JsonMapper json;
    private volatile McpSyncClient creditClient;

    public CreditMcpGateway(List<McpSyncClient> clients, JsonMapper json) {
        this.clients = clients;
        this.json = json;
    }

    @Override
    public boolean isLinked(long telegramId) {
        return call("telegram_link_status", Map.of("telegramId", telegramId)).ok();
    }

    @Override
    public Result link(long telegramId, String code) {
        return call("telegram_link_account", Map.of("telegramId", telegramId, "code", code));
    }

    @Override
    public Result submit(long telegramId, BigDecimal amount, int durationMonths) {
        return call("telegram_submit_credit_request",
                Map.of("telegramId", telegramId, "amount", amount.doubleValue(), "durationMonths", durationMonths));
    }

    private Result call(String tool, Map<String, Object> args) {
        try {
            McpSchema.CallToolResult r = client(tool).callTool(new McpSchema.CallToolRequest(tool, args));
            if (Boolean.TRUE.equals(r.isError())) {
                log.warn("Outil MCP {} en erreur : {}", tool, r.content());
                return new Result(false, null, "Le service de credit a refuse la demande.");
            }
            for (McpSchema.Content c : r.content()) {
                if (c instanceof McpSchema.TextContent t) {
                    return json.readValue(t.text(), Result.class);
                }
            }
            return new Result(false, null, "Reponse vide du service de credit.");
        } catch (Exception e) {
            log.error("Appel MCP {} impossible : {}", tool, e.getMessage());
            throw new CreditServiceUnavailableException(e);
        }
    }

    private McpSyncClient client(String tool) {
        McpSyncClient c = creditClient;
        if (c != null) return c;
        for (McpSyncClient candidate : clients) {
            if (candidate.listTools().tools().stream().anyMatch(t -> t.name().equals(tool))) {
                creditClient = candidate;
                return candidate;
            }
        }
        throw new IllegalStateException("Aucun serveur MCP n'expose l'outil " + tool);
    }

    public static class CreditServiceUnavailableException extends RuntimeException {
        public CreditServiceUnavailableException(Throwable cause) {
            super(cause);
        }
    }
}
