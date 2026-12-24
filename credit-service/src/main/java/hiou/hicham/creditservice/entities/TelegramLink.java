package hiou.hicham.creditservice.entities;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

/** Association entre un compte Telegram et l'identite Keycloak verifiee d'un client. */
@Entity
@Table(name = "telegram_link", uniqueConstraints = {
        @UniqueConstraint(name = "uk_telegram_id", columnNames = "telegramId"),
        @UniqueConstraint(name = "uk_telegram_customer", columnNames = "customerId")})
public class TelegramLink {

    @Id
    private UUID id;
    @Column(nullable = false)
    private long telegramId;
    @Column(nullable = false)
    private String customerId;
    private String customerName;
    @Column(nullable = false)
    private Instant linkedAt;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public long getTelegramId() { return telegramId; }
    public void setTelegramId(long telegramId) { this.telegramId = telegramId; }
    public String getCustomerId() { return customerId; }
    public void setCustomerId(String customerId) { this.customerId = customerId; }
    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }
    public Instant getLinkedAt() { return linkedAt; }
    public void setLinkedAt(Instant linkedAt) { this.linkedAt = linkedAt; }
}
