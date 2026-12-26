package hiou.hicham.creditservice.service;

import hiou.hicham.creditservice.dto.StatsDto;
import hiou.hicham.creditservice.entities.Channel;
import hiou.hicham.creditservice.entities.CreditRequest;
import hiou.hicham.creditservice.entities.CreditStatus;
import hiou.hicham.creditservice.events.CreditEventPublisher;
import hiou.hicham.creditservice.repository.CreditRequestRepository;
import hiou.hicham.creditservice.security.CurrentUser;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

@Service
public class CreditService {

    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final BigDecimal MIN_AMOUNT = new BigDecimal("1000");
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("5000000");

    private final CreditRequestRepository repository;
    private final ApplicationEventPublisher events;

    /** A partir de ce montant, l'accord du conseiller doit etre confirme par un analyste risque. */
    private final BigDecimal secondApprovalThreshold;

    public CreditService(CreditRequestRepository repository, ApplicationEventPublisher events,
                         @Value("${ebank.credit.second-approval-threshold:100000}") BigDecimal secondApprovalThreshold) {
        this.repository = repository;
        this.events = events;
        this.secondApprovalThreshold = secondApprovalThreshold;
    }

    public BigDecimal secondApprovalThreshold() {
        return secondApprovalThreshold;
    }

    /** Enregistre une demande PENDING pour l'identite verifiee fournie. */
    @Transactional
    public CreditRequest submit(String customerId, String customerName, BigDecimal amount,
                                int durationMonths, Channel channel) {
        if (amount == null || amount.compareTo(MIN_AMOUNT) < 0 || amount.compareTo(MAX_AMOUNT) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le montant doit etre compris entre 1 000 et 5 000 000 MAD.");
        }
        if (durationMonths < 6 || durationMonths > 360) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La duree doit etre comprise entre 6 et 360 mois.");
        }
        CreditRequest r = new CreditRequest();
        r.setId(UUID.randomUUID());
        r.setReference(newReference());
        r.setCustomerId(customerId);
        r.setCustomerName(customerName);
        r.setAmount(amount);
        r.setDurationMonths(durationMonths);
        r.setChannel(channel);
        r.setStatus(CreditStatus.PENDING);
        r.setSubmittedAt(Instant.now());
        repository.save(r);
        events.publishEvent(new CreditEventPublisher.CreditCreated(r));
        return r;
    }

    /**
     * Decision avec "quatre yeux" : sous le seuil, le conseiller decide seul. A partir du seuil, son accord
     * n'est qu'une premiere validation ; un analyste risque, forcement une autre personne, rend la decision.
     * Un refus du conseiller reste definitif.
     */
    @Transactional
    public CreditRequest decide(String reference, CreditStatus decision, String reason, CurrentUser actor) {
        if (decision != CreditStatus.ACCEPTED && decision != CreditStatus.REFUSED) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La decision doit etre ACCEPTED ou REFUSED");
        }
        if (decision == CreditStatus.REFUSED && (reason == null || reason.isBlank())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Un motif est obligatoire pour refuser une demande");
        }
        CreditRequest r = get(reference);
        if (r.getStatus() != CreditStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cette demande a deja ete traitee (" + r.getStatus() + ")");
        }
        String comment = reason == null || reason.isBlank() ? null : reason.trim();
        if (r.getFirstApprovedById() != null) {
            if (!actor.analyst()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Cette demande attend la validation de l'analyste risque");
            }
            if (actor.id().equals(r.getFirstApprovedById())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "La seconde validation doit venir d'une autre personne");
            }
        } else {
            if (!actor.advisor()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Cette demande doit d'abord etre examinee par un conseiller");
            }
            if (decision == CreditStatus.ACCEPTED && r.getAmount().compareTo(secondApprovalThreshold) >= 0) {
                r.setFirstApprovedById(actor.id());
                r.setFirstApprovedBy(actor.name());
                r.setFirstApprovedAt(Instant.now());
                r.setFirstApprovalComment(comment);
                repository.save(r);
                events.publishEvent(new CreditEventPublisher.CreditAdvised(r));
                return r;
            }
        }
        r.setStatus(decision);
        r.setDecisionReason(comment);
        r.setDecidedBy(actor.name());
        r.setDecidedAt(Instant.now());
        repository.save(r);
        events.publishEvent(new CreditEventPublisher.CreditDecided(r));
        return r;
    }

    @Transactional(readOnly = true)
    public CreditRequest get(String reference) {
        return repository.findByReference(reference)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Demande introuvable : " + reference));
    }

    @Transactional(readOnly = true)
    public List<CreditRequest> mine(String customerId) {
        return repository.findByCustomerIdOrderBySubmittedAtDesc(customerId);
    }

    @Transactional(readOnly = true)
    public List<CreditRequest> search(LocalDate from, LocalDate to, CreditStatus status) {
        return repository.search(start(from), end(to), status);
    }

    @Transactional(readOnly = true)
    public StatsDto stats(LocalDate from, LocalDate to) {
        List<CreditRequest> all = repository.search(start(from), end(to), null);
        long pending = all.stream().filter(c -> c.getStatus() == CreditStatus.PENDING).count();
        long accepted = all.stream().filter(c -> c.getStatus() == CreditStatus.ACCEPTED).count();
        long refused = all.stream().filter(c -> c.getStatus() == CreditStatus.REFUSED).count();
        Long avg = (long) all.stream()
                .filter(c -> c.getDecidedAt() != null)
                .mapToLong(c -> Duration.between(c.getSubmittedAt(), c.getDecidedAt()).getSeconds())
                .average().orElse(-1);
        return new StatsDto(all.size(), pending, accepted, refused, avg < 0 ? null : avg);
    }

    private Instant start(LocalDate d) {
        return (d == null ? LocalDate.of(2000, 1, 1) : d).atStartOfDay(ZoneId.systemDefault()).toInstant();
    }

    /** Borne haute exclusive : le jour "to" est inclus en entier. */
    private Instant end(LocalDate d) {
        return (d == null ? LocalDate.of(2100, 1, 1) : d.plusDays(1)).atStartOfDay(ZoneId.systemDefault()).toInstant();
    }

    private String newReference() {
        String ref;
        do {
            StringBuilder sb = new StringBuilder("CR-").append(LocalDate.now().getYear()).append('-');
            for (int i = 0; i < 6; i++) sb.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
            ref = sb.toString();
        } while (repository.existsByReference(ref));
        return ref;
    }
}
