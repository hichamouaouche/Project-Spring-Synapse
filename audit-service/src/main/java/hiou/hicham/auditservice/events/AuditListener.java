package hiou.hicham.auditservice.events;

import hiou.hicham.auditservice.entities.AuditEntry;
import hiou.hicham.auditservice.repository.AuditRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.UUID;

/** Consommateur Kafka independant (groupe "audit-service") : conserve l'historique des depots et decisions. */
@Component
public class AuditListener {

    private static final Logger log = LoggerFactory.getLogger(AuditListener.class);

    private final AuditRepository repository;
    private final JsonMapper json;

    public AuditListener(AuditRepository repository, JsonMapper json) {
        this.repository = repository;
        this.json = json;
    }

    @KafkaListener(topics = {"${ebank.kafka.topic.created}", "${ebank.kafka.topic.decided}", "${ebank.kafka.topic.advised}"})
    public void onEvent(String payload) {
        CreditEvent e;
        try {
            e = json.readValue(payload, CreditEvent.class);
        } catch (Exception ex) {
            log.error("Message illisible ignore : {}", ex.getMessage());
            return;
        }
        if (e.eventId() == null || e.reference() == null || repository.existsByEventId(e.eventId())) {
            return; // evenement rejoue : deja journalise
        }
        AuditEntry a = new AuditEntry();
        a.setId(UUID.randomUUID());
        a.setEventId(e.eventId());
        a.setReference(e.reference());
        a.setType(e.type());
        a.setCustomerId(e.customerId());
        a.setCustomerName(e.customerName());
        a.setAmount(e.amount());
        a.setDurationMonths(e.durationMonths());
        a.setChannel(e.channel());
        a.setStatus(e.status());
        a.setDecisionReason(e.decisionReason());
        a.setDecidedBy(e.decidedBy());
        a.setOccurredAt(e.occurredAt() != null ? e.occurredAt() : Instant.now());
        a.setRecordedAt(Instant.now());
        try {
            repository.saveAndFlush(a);
            log.info("Audit : {} (ref {})", e.type(), e.reference());
        } catch (DataIntegrityViolationException dup) {
            log.info("Audit : doublon ignore (evenement {})", e.eventId());
        }
    }
}
