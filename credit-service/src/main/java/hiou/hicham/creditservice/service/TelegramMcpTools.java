package hiou.hicham.creditservice.service;

import hiou.hicham.creditservice.entities.CreditRequest;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;

/**
 * Outils MCP appeles par le chatbot Telegram. L'endpoint /mcp est reserve au role BOT
 * (compte de service Keycloak "ebank-bot"). Aucun outil n'accepte d'identifiant de client :
 * le client est deduit de l'association Telegram enregistree en base.
 */
@Component
public class TelegramMcpTools {

    public record ToolResult(boolean ok, String reference, String message) { }

    private final TelegramService telegram;

    public TelegramMcpTools(TelegramService telegram) {
        this.telegram = telegram;
    }

    @McpTool(name = "telegram_link_account",
            description = "Associe un compte Telegram a l'identite E-Bank du client qui a genere le code de liaison dans l'application web.")
    public ToolResult linkAccount(
            @McpToolParam(description = "Identifiant Telegram de la conversation", required = true) long telegramId,
            @McpToolParam(description = "Code de liaison a usage unique affiche dans l'application web", required = true) String code) {
        try {
            var l = telegram.link(telegramId, code);
            return new ToolResult(true, null, "Compte associe a " + l.getCustomerName());
        } catch (ResponseStatusException e) {
            return new ToolResult(false, null, e.getReason());
        }
    }

    @McpTool(name = "telegram_link_status",
            description = "Indique si ce compte Telegram est associe a un client E-Bank.")
    public ToolResult linkStatus(
            @McpToolParam(description = "Identifiant Telegram de la conversation", required = true) long telegramId) {
        boolean linked = telegram.isLinked(telegramId);
        return new ToolResult(linked, null, linked ? "Compte associe" : "Compte non associe");
    }

    @McpTool(name = "telegram_submit_credit_request",
            description = "Enregistre une demande de credit pour le client associe a ce compte Telegram. "
                    + "A n'appeler qu'APRES la confirmation explicite du client. Retourne la reference de la demande.")
    public ToolResult submitCreditRequest(
            @McpToolParam(description = "Identifiant Telegram de la conversation", required = true) long telegramId,
            @McpToolParam(description = "Montant du credit en MAD", required = true) double amount,
            @McpToolParam(description = "Duree du credit en mois", required = true) int durationMonths) {
        try {
            CreditRequest r = telegram.submit(telegramId, BigDecimal.valueOf(amount), durationMonths);
            return new ToolResult(true, r.getReference(), "Demande enregistree");
        } catch (ResponseStatusException e) {
            return new ToolResult(false, null, e.getReason());
        }
    }
}
