package hiou.hicham.notificationservice.events;

import hiou.hicham.notificationservice.service.NotificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
public class CreditDecisionListener {

    private static final Logger log = LoggerFactory.getLogger(CreditDecisionListener.class);

    private final NotificationService service;
    private final JsonMapper json;

    public CreditDecisionListener(NotificationService service, JsonMapper json) {
        this.service = service;
        this.json = json;
    }

    @KafkaListener(topics = "${ebank.kafka.topic.decided}")
    public void onDecision(String payload) {
        CreditEvent event;
        try {
            event = json.readValue(payload, CreditEvent.class);
        } catch (Exception ex) {
            log.error("Message illisible ignore : {}", ex.getMessage());
            return;
        }
        service.handleDecision(event);
    }
}
