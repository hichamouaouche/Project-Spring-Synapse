package hiou.hicham.creditservice.entities;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "credit_request", indexes = {
        @Index(name = "idx_credit_customer", columnList = "customerId"),
        @Index(name = "idx_credit_submitted", columnList = "submittedAt")
})
public class CreditRequest {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true, updatable = false)
    private String reference;

    /** Identifiant Keycloak (claim "sub") du client : identite verifiee, jamais saisie par l'utilisateur. */
    @Column(nullable = false, updatable = false)
    private String customerId;

    private String customerName;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false)
    private int durationMonths;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private CreditStatus status = CreditStatus.PENDING;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private Channel channel;

    @Column(length = 1000)
    private String decisionReason;

    private String decidedBy;

    /** Gros crédit ("quatre yeux") : accord du conseiller, la demande restant PENDING jusqu'à l'analyste risque. */
    private String firstApprovedById;
    private String firstApprovedBy;
    private Instant firstApprovedAt;
    @Column(length = 1000)
    private String firstApprovalComment;

    @Column(nullable = false, updatable = false)
    private Instant submittedAt;

    private Instant decidedAt;

    /** Verrou optimiste : deux decisions simultanees ne peuvent pas s'ecraser. */
    @Version
    private Long version;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public String getReference() { return reference; }
    public void setReference(String reference) { this.reference = reference; }
    public String getCustomerId() { return customerId; }
    public void setCustomerId(String customerId) { this.customerId = customerId; }
    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public int getDurationMonths() { return durationMonths; }
    public void setDurationMonths(int durationMonths) { this.durationMonths = durationMonths; }
    public CreditStatus getStatus() { return status; }
    public void setStatus(CreditStatus status) { this.status = status; }
    public Channel getChannel() { return channel; }
    public void setChannel(Channel channel) { this.channel = channel; }
    public String getDecisionReason() { return decisionReason; }
    public void setDecisionReason(String decisionReason) { this.decisionReason = decisionReason; }
    public String getDecidedBy() { return decidedBy; }
    public void setDecidedBy(String decidedBy) { this.decidedBy = decidedBy; }
    public Instant getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(Instant submittedAt) { this.submittedAt = submittedAt; }
    public Instant getDecidedAt() { return decidedAt; }
    public void setDecidedAt(Instant decidedAt) { this.decidedAt = decidedAt; }
    public Long getVersion() { return version; }
    public String getFirstApprovedById() { return firstApprovedById; }
    public void setFirstApprovedById(String id) { this.firstApprovedById = id; }
    public String getFirstApprovedBy() { return firstApprovedBy; }
    public void setFirstApprovedBy(String name) { this.firstApprovedBy = name; }
    public Instant getFirstApprovedAt() { return firstApprovedAt; }
    public void setFirstApprovedAt(Instant at) { this.firstApprovedAt = at; }
    public String getFirstApprovalComment() { return firstApprovalComment; }
    public void setFirstApprovalComment(String comment) { this.firstApprovalComment = comment; }

    /** Copie destinée au client : la validation interne en cours ne lui est pas communiquée. */
    public CreditRequest forCustomer() {
        CreditRequest c = new CreditRequest();
        c.id = id; c.reference = reference; c.customerId = customerId; c.customerName = customerName;
        c.amount = amount; c.durationMonths = durationMonths; c.status = status; c.channel = channel;
        c.decisionReason = decisionReason; c.decidedBy = decidedBy; c.submittedAt = submittedAt;
        c.decidedAt = decidedAt; c.version = version;
        return c;
    }
}
