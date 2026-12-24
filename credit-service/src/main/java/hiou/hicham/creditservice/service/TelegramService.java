package hiou.hicham.creditservice.service;

import hiou.hicham.creditservice.entities.Channel;
import hiou.hicham.creditservice.entities.CreditRequest;
import hiou.hicham.creditservice.entities.TelegramLink;
import hiou.hicham.creditservice.entities.TelegramLinkCode;
import hiou.hicham.creditservice.repository.TelegramLinkCodeRepository;
import hiou.hicham.creditservice.repository.TelegramLinkRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Association Telegram <-> identite E-Bank et depot de demande depuis Telegram.
 * Le client est TOUJOURS retrouve par le lien enregistre en base : aucun identifiant de client
 * n'est accepte en parametre (ni du LLM, ni du bot).
 */
@Service
public class TelegramService {

    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final Duration CODE_VALIDITY = Duration.ofMinutes(10);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final TelegramLinkRepository links;
    private final TelegramLinkCodeRepository codes;
    private final CreditService credits;

    public TelegramService(TelegramLinkRepository links, TelegramLinkCodeRepository codes, CreditService credits) {
        this.links = links;
        this.codes = codes;
        this.credits = credits;
    }

    /** Genere un code a usage unique pour le client authentifie (les anciens codes du client sont invalides). */
    @Transactional
    public TelegramLinkCode createLinkCode(String customerId, String customerName) {
        codes.findAll().stream()
                .filter(c -> c.getCustomerId().equals(customerId) || c.getExpiresAt().isBefore(Instant.now()))
                .forEach(codes::delete);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 8; i++) sb.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        TelegramLinkCode c = new TelegramLinkCode();
        c.setCode(sb.toString());
        c.setCustomerId(customerId);
        c.setCustomerName(customerName);
        c.setExpiresAt(Instant.now().plus(CODE_VALIDITY));
        c.setUsed(false);
        return codes.save(c);
    }

    @Transactional(readOnly = true)
    public Optional<TelegramLink> linkOf(String customerId) {
        return links.findByCustomerId(customerId);
    }

    @Transactional(readOnly = true)
    public boolean isLinked(long telegramId) {
        return links.findByTelegramId(telegramId).isPresent();
    }

    @Transactional
    public void unlink(String customerId) {
        links.findByCustomerId(customerId).ifPresent(links::delete);
    }

    /** Appele par le bot : associe le compte Telegram au client qui a genere le code. */
    @Transactional
    public TelegramLink link(long telegramId, String rawCode) {
        String code = rawCode == null ? "" : rawCode.trim().toUpperCase();
        TelegramLinkCode c = codes.findById(code)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Code invalide."));
        if (c.isUsed()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ce code a deja ete utilise.");
        if (c.getExpiresAt().isBefore(Instant.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ce code a expire, generez-en un nouveau dans l'application.");
        }
        // un compte Telegram = un client, un client = un compte Telegram : on remplace les anciennes associations
        links.findByTelegramId(telegramId).ifPresent(links::delete);
        links.findByCustomerId(c.getCustomerId()).ifPresent(links::delete);
        links.flush();
        TelegramLink l = new TelegramLink();
        l.setId(UUID.randomUUID());
        l.setTelegramId(telegramId);
        l.setCustomerId(c.getCustomerId());
        l.setCustomerName(c.getCustomerName());
        l.setLinkedAt(Instant.now());
        c.setUsed(true);
        codes.save(c);
        return links.save(l);
    }

    /** Appele par le bot apres confirmation explicite du client. Meme validation que le canal Angular. */
    @Transactional
    public CreditRequest submit(long telegramId, BigDecimal amount, int durationMonths) {
        TelegramLink l = links.findByTelegramId(telegramId).orElseThrow(() -> new ResponseStatusException(
                HttpStatus.FORBIDDEN, "Ce compte Telegram n'est pas associe a un client E-Bank."));
        return credits.submit(l.getCustomerId(), l.getCustomerName(), amount, durationMonths, Channel.TELEGRAM);
    }
}
