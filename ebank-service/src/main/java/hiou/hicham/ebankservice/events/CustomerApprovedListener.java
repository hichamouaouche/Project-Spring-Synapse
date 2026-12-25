package hiou.hicham.ebankservice.events;

import hiou.hicham.ebankservice.entities.BankAccount;
import hiou.hicham.ebankservice.repository.BankAccountRepository;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.Date;
import java.util.UUID;

/** Ouvre un compte courant à solde nul pour chaque client approuvé. Un rejeu ne crée pas de doublon. */
@Component
public class CustomerApprovedListener {
    private final BankAccountRepository accounts;

    public CustomerApprovedListener(BankAccountRepository accounts) {
        this.accounts = accounts;
    }

    @KafkaListener(topics = "${ebank.kafka.topic.customer-approved}")
    public void onApproved(String payload) {
        long customerId = Long.parseLong(payload.trim());
        if (!accounts.findByCustomerId(customerId).isEmpty()) return;
        accounts.save(BankAccount.builder().id(UUID.randomUUID().toString()).creationAt(new Date())
                .type("CURRENT-ACCOUNT").balance(0).customerId(customerId).build());
    }
}
