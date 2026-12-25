package hiou.hicham.customerservice.onboarding;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** Publie après le commit ; ebank-service ouvre alors le compte bancaire du nouveau client. */
@Component
public class CustomerApprovedPublisher {
    private final KafkaTemplate<String, String> kafka;
    private final String topic;

    public CustomerApprovedPublisher(KafkaTemplate<String, String> kafka,
                                     @Value("${ebank.kafka.topic.customer-approved}") String topic) {
        this.kafka = kafka;
        this.topic = topic;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publish(CustomerApproved e) {
        String id = Long.toString(e.customerId());
        kafka.send(topic, id, id);
    }
}
