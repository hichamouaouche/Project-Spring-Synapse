package hiou.hicham.auditservice.entities;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "audit_entry", uniqueConstraints = @UniqueConstraint(name = "uk_audit_event", columnNames = "eventId"),
        indexes = @Index(name = "idx_audit_reference", columnList = "reference"))
public class AuditEntry {

    @Id
    private UUID id;
    @Column(nullable = false, updatable = false)
    private UUID eventId;
    @Column(nullable = false)
    private String reference;
    /** CREDIT_CREATED, CREDIT_ADVISED (accord du conseiller) ou CREDIT_DECIDED. */
    @Column(nullable = false)
    private String type;
    private String customerId;
    private String customerName;
    private BigDecimal amount;
    private int durationMonths;
    private String channel;
    private String status;
    @Column(length = 1000)
    private String decisionReason;
    private String decidedBy;
    @Column(nullable = false)
    private Instant occurredAt;
    @Column(nullable = false)
    private Instant recordedAt;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getEventId() { return eventId; }
    public void setEventId(UUID eventId) { this.eventId = eventId; }
    public String getReference() { return reference; }
    public void setReference(String reference) { this.reference = reference; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getCustomerId() { return customerId; }
    public void setCustomerId(String customerId) { this.customerId = customerId; }
    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public int getDurationMonths() { return durationMonths; }
    public void setDurationMonths(int durationMonths) { this.durationMonths = durationMonths; }
    public String getChannel() { return channel; }
    public void setChannel(String channel) { this.channel = channel; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getDecisionReason() { return decisionReason; }
    public void setDecisionReason(String decisionReason) { this.decisionReason = decisionReason; }
    public String getDecidedBy() { return decidedBy; }
    public void setDecidedBy(String decidedBy) { this.decidedBy = decidedBy; }
    public Instant getOccurredAt() { return occurredAt; }
    public void setOccurredAt(Instant occurredAt) { this.occurredAt = occurredAt; }
    public Instant getRecordedAt() { return recordedAt; }
    public void setRecordedAt(Instant recordedAt) { this.recordedAt = recordedAt; }
}
