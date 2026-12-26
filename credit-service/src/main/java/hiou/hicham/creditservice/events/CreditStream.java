package hiou.hicham.creditservice.events;

import hiou.hicham.creditservice.entities.CreditRequest;
import hiou.hicham.creditservice.security.CurrentUser;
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

/**
 * Abonnements temps reel (Server-Sent Events) : le navigateur recoit chaque demande creee ou
 * decidee sans recharger la page. Les droits sont appliques ici : un conseiller recoit tout,
 * un client uniquement les evenements de ses propres demandes.
 * La diffusion a lieu APRES le commit (donnees deja lisibles par un rechargement immediat).
 */
@Component
public class CreditStream {

    private static final Logger log = LoggerFactory.getLogger(CreditStream.class);

    private record Subscriber(SseEmitter emitter, String userId, boolean staff) { }

    private final Set<Subscriber> subscribers = ConcurrentHashMap.newKeySet();

    public SseEmitter subscribe(CurrentUser user) {
        SseEmitter emitter = new SseEmitter(0L); // pas d'expiration : le client se reconnecte si le lien tombe
        Subscriber sub = new Subscriber(emitter, user.id(), user.staff());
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
        log.info("Abonne temps reel : {} ({} connexions)", user.name(), subscribers.size());
        return emitter;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onCreated(CreditEventPublisher.CreditCreated e) {
        broadcast("credit-created", e.request());
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onDecided(CreditEventPublisher.CreditDecided e) {
        broadcast("credit-decided", e.request());
    }

    /** Premiere validation d'un gros credit : information interne, jamais envoyee au client. */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onAdvised(CreditEventPublisher.CreditAdvised e) {
        for (Subscriber s : subscribers) {
            if (s.staff()) send(s, "credit-advised", e.request());
        }
    }

    private void broadcast(String name, CreditRequest r) {
        for (Subscriber s : subscribers) {
            if (s.staff()) send(s, name, r);
            else if (s.userId().equals(r.getCustomerId())) send(s, name, r.forCustomer());
        }
    }

    private void send(Subscriber s, String name, CreditRequest r) {
        try {
            s.emitter().send(SseEmitter.event().name(name).data(r, MediaType.APPLICATION_JSON));
        } catch (IOException | IllegalStateException ex) {
            subscribers.remove(s);
        }
    }

    /** Battement de coeur : maintient la connexion ouverte a travers les proxys et detecte les clients partis. */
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
