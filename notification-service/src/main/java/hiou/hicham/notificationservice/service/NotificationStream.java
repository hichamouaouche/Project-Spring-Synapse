package hiou.hicham.notificationservice.service;

import hiou.hicham.notificationservice.entities.Notification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Pousse chaque nouvelle notification au navigateur de son destinataire (Server-Sent Events). */
@Component
public class NotificationStream {

    private static final Logger log = LoggerFactory.getLogger(NotificationStream.class);

    public record Created(Notification notification) { }

    private record Subscriber(SseEmitter emitter, String customerId) { }

    private final Set<Subscriber> subscribers = ConcurrentHashMap.newKeySet();

    public SseEmitter subscribe(String customerId) {
        SseEmitter emitter = new SseEmitter(0L);
        Subscriber sub = new Subscriber(emitter, customerId);
        subscribers.add(sub);
        Runnable cleanup = () -> subscribers.remove(sub);
        emitter.onCompletion(cleanup);
        emitter.onTimeout(cleanup);
        emitter.onError(e -> cleanup.run());
        try {
            emitter.send(SseEmitter.event().name("ready").data("ok"));
        } catch (IOException e) {
            cleanup.run();
        }
        log.info("Abonne temps reel aux notifications ({} connexions)", subscribers.size());
        return emitter;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onCreated(Created e) {
        Notification n = e.notification();
        for (Subscriber s : subscribers) {
            if (!s.customerId().equals(n.getCustomerId())) continue;
            try {
                s.emitter().send(SseEmitter.event().name("notification").data(n, MediaType.APPLICATION_JSON));
            } catch (IOException | IllegalStateException ex) {
                subscribers.remove(s);
            }
        }
    }

    @Scheduled(fixedRate = 20_000)
    void heartbeat() {
        for (Subscriber s : subscribers) {
            try {
                s.emitter().send(SseEmitter.event().comment("ping"));
            } catch (IOException | IllegalStateException ex) {
                subscribers.remove(s);
            }
        }
    }
}
