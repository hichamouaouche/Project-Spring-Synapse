package hiou.hicham.creditservice.events;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Evenement publie sur Kafka (JSON). La cle du message est la reference de la demande.
 * eventId est unique : les consommateurs s'en servent pour rester idempotents.
 */
public record CreditEvent(
        UUID eventId,
        String type,            // CREDIT_CREATED | CREDIT_DECIDED
        String reference,
        String customerId,
        String customerName,
        BigDecimal amount,
        int durationMonths,
        String channel,
        String status,
        String decisionReason,
        String decidedBy,
        Instant submittedAt,
        Instant decidedAt,
        Instant occurredAt) {
}
