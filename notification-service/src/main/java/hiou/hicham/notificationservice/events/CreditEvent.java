package hiou.hicham.notificationservice.events;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Contrat de l'evenement publie par credit-service (copie volontaire : les services restent decouples). */
public record CreditEvent(
        UUID eventId, String type, String reference, String customerId, String customerName,
        BigDecimal amount, int durationMonths, String channel, String status,
        String decisionReason, String decidedBy, Instant submittedAt, Instant decidedAt, Instant occurredAt) {
}
