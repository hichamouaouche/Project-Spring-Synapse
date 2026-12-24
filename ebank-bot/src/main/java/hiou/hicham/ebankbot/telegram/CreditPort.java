package hiou.hicham.ebankbot.telegram;

import java.math.BigDecimal;

/** Acces au microservice de credit (implementation reelle : outils MCP). */
public interface CreditPort {

    record Result(boolean ok, String reference, String message) { }

    boolean isLinked(long telegramId);

    Result link(long telegramId, String code);

    Result submit(long telegramId, BigDecimal amount, int durationMonths);
}
