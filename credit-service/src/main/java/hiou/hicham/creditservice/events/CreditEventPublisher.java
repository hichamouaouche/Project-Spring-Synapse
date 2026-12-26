package hiou.hicham.creditservice.events;

import hiou.hicham.creditservice.entities.CreditRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.UUID;

/**
 * Publie les evenements Kafka APRES le commit de la transaction : un evenement n'est jamais
 * emis pour une demande qui n'a pas ete enregistree. Cle Kafka = reference de la demande
 * (tous les evenements d'une meme demande restent ordonnes dans la meme partition).
 */
@Component
public class CreditEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(CreditEventPublisher.class);

    public record CreditCreated(CreditRequest request) { }
    public record CreditDecided(CreditRequest request) { }
    public record CreditAdvised(CreditRequest request) { }

    private final KafkaTemplate<String, String> kafka;
    private final JsonMapper json;
    private final String createdTopic;
    private final String decidedTopic;
    private final String advisedTopic;

    public CreditEventPublisher(KafkaTemplate<String, String> kafka, JsonMapper json,
                                @Value("${ebank.kafka.topic.created}") String createdTopic,
                                @Value("${ebank.kafka.topic.decided}") String decidedTopic,
                                @Value("${ebank.kafka.topic.advised}") String advisedTopic) {
        this.kafka = kafka;
        this.json = json;
        this.createdTopic = createdTopic;
        this.decidedTopic = decidedTopic;
        this.advisedTopic = advisedTopic;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onCreated(CreditCreated e) {
        send(createdTopic, toEvent("CREDIT_CREATED", e.request(), e.request().getSubmittedAt()));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onDecided(CreditDecided e) {
        send(decidedTopic, toEvent("CREDIT_DECIDED", e.request(), e.request().getDecidedAt()));
    }

    /** Journalise par audit-service seulement : le client n'est pas notifie d'une validation intermediaire. */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onAdvised(CreditAdvised e) {
        CreditRequest r = e.request();
        send(advisedTopic, new CreditEvent(UUID.randomUUID(), "CREDIT_ADVISED", r.getReference(), r.getCustomerId(),
                r.getCustomerName(), r.getAmount(), r.getDurationMonths(), r.getChannel().name(), r.getStatus().name(),
                r.getFirstApprovalComment(), r.getFirstApprovedBy(), r.getSubmittedAt(), null, r.getFirstApprovedAt()));
    }

    private CreditEvent toEvent(String type, CreditRequest r, Instant occurredAt) {
        return new CreditEvent(UUID.randomUUID(), type, r.getReference(), r.getCustomerId(), r.getCustomerName(),
                r.getAmount(), r.getDurationMonths(), r.getChannel().name(), r.getStatus().name(),
                r.getDecisionReason(), r.getDecidedBy(), r.getSubmittedAt(), r.getDecidedAt(), occurredAt);
    }

    private void send(String topic, CreditEvent event) {
        try {
            String payload = json.writeValueAsString(event);
            kafka.send(topic, event.reference(), payload).whenComplete((res, ex) -> {
                if (ex != null) log.error("Echec de publication {} (ref {}) : {}", event.type(), event.reference(), ex.getMessage());
                else log.info("Evenement {} publie (ref {}, partition {}, offset {})", event.type(), event.reference(),
                        res.getRecordMetadata().partition(), res.getRecordMetadata().offset());
            });
        } catch (Exception ex) {
            log.error("Serialisation impossible pour {} (ref {}) : {}", event.type(), event.reference(), ex.getMessage());
        }
    }
}
