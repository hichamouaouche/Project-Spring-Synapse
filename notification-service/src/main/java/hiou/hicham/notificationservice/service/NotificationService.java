package hiou.hicham.notificationservice.service;

import hiou.hicham.notificationservice.entities.Notification;
import hiou.hicham.notificationservice.events.CreditEvent;
import hiou.hicham.notificationservice.repository.NotificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.NumberFormat;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationRepository repository;
    private final ApplicationEventPublisher events;

    public NotificationService(NotificationRepository repository, ApplicationEventPublisher events) {
        this.repository = repository;
        this.events = events;
    }

    /**
     * Cree la notification d'une decision. Idempotent : si l'evenement (eventId) a deja ete traite,
     * rien n'est cree. La contrainte UNIQUE en base couvre aussi le cas de deux traitements concurrents.
     * @return true si une notification a ete creee, false si c'etait un doublon
     */
    @Transactional
    public boolean handleDecision(CreditEvent e) {
        if (e.eventId() == null || e.customerId() == null) {
            log.warn("Evenement ignore (eventId ou customerId manquant) : ref={}", e.reference());
            return false;
        }
        if (repository.existsByEventId(e.eventId())) {
            log.info("Doublon ignore : evenement {} (ref {}) deja traite", e.eventId(), e.reference());
            return false;
        }
        Notification n = new Notification();
        n.setId(UUID.randomUUID());
        n.setEventId(e.eventId());
        n.setCustomerId(e.customerId());
        n.setReference(e.reference());
        n.setStatus(e.status());
        n.setMessage(message(e));
        n.setRead(false);
        n.setCreatedAt(Instant.now());
        try {
            repository.saveAndFlush(n);
            events.publishEvent(new NotificationStream.Created(n));
            log.info("Notification creee pour la demande {} ({})", e.reference(), e.status());
            return true;
        } catch (DataIntegrityViolationException dup) {
            log.info("Doublon ignore (contrainte d'unicite) : evenement {}", e.eventId());
            return false;
        }
    }

    private String message(CreditEvent e) {
        String amount = NumberFormat.getIntegerInstance(Locale.FRANCE).format(e.amount()) + " MAD";
        if ("ACCEPTED".equals(e.status())) {
            return "Bonne nouvelle : votre demande de credit " + e.reference() + " de " + amount
                    + " sur " + e.durationMonths() + " mois a ete acceptee.";
        }
        String reason = e.decisionReason() == null ? "non precise" : e.decisionReason();
        return "Votre demande de credit " + e.reference() + " de " + amount + " a ete refusee. Motif : " + reason + ".";
    }
}
