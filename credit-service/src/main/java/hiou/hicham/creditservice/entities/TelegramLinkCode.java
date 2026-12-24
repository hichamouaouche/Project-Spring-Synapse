package hiou.hicham.creditservice.entities;

import jakarta.persistence.*;

import java.time.Instant;

/** Code a usage unique, genere depuis une session Angular authentifiee, a envoyer au bot Telegram. */
@Entity
@Table(name = "telegram_link_code")
public class TelegramLinkCode {

    @Id
    private String code;
    @Column(nullable = false)
    private String customerId;
    private String customerName;
    @Column(nullable = false)
    private Instant expiresAt;
    @Column(nullable = false)
    private boolean used;

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getCustomerId() { return customerId; }
    public void setCustomerId(String customerId) { this.customerId = customerId; }
    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }
    public Instant getExpiresAt() { return expiresAt; }
    public void setExpiresAt(Instant expiresAt) { this.expiresAt = expiresAt; }
    public boolean isUsed() { return used; }
    public void setUsed(boolean used) { this.used = used; }
}
