package hiou.hicham.ebankbot.telegram;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Conversation de depot de credit sur Telegram : machine a etats deterministe (aucun LLM).
 *
 *   IDLE --/credit--> ASK_AMOUNT --montant--> ASK_DURATION --duree--> CONFIRM --"oui"--> depot via l'outil MCP
 *
 * L'outil MCP n'est appele qu'apres une confirmation explicite. Un echange interrompu, annule,
 * expire ou refuse ("non") ne cree jamais de demande. L'etat est en memoire : un redemarrage du bot
 * efface simplement le brouillon.
 */
@Service
public class TelegramConversationService {

    enum Step { ASK_AMOUNT, ASK_DURATION, CONFIRM }

    private static final class Draft {
        Step step = Step.ASK_AMOUNT;
        BigDecimal amount;
        int months;
        Instant updatedAt;
    }

    static final BigDecimal MIN_AMOUNT = new BigDecimal("1000");
    static final BigDecimal MAX_AMOUNT = new BigDecimal("5000000");
    static final int MIN_MONTHS = 6;
    static final int MAX_MONTHS = 360;
    static final Duration DRAFT_VALIDITY = Duration.ofMinutes(10);

    private static final Pattern DURATION = Pattern.compile("^(\\d{1,3})\\s*(ans?|mois)?$");

    private final CreditPort credit;
    private final Clock clock;
    private final Map<Long, Draft> drafts = new ConcurrentHashMap<>();

    @Autowired
    public TelegramConversationService(CreditPort credit) {
        this(credit, Clock.systemUTC());
    }

    TelegramConversationService(CreditPort credit, Clock clock) {
        this.credit = credit;
        this.clock = clock;
    }

    /** Traite un message et retourne la reponse a envoyer. */
    public String handle(long telegramId, boolean privateChat, String rawText) {
        if (!privateChat) {
            // dans un groupe, l'identifiant de conversation est partage : on refuse toute operation
            return "Pour votre securite, utilisez-moi en conversation privee.";
        }
        String text = rawText == null ? "" : rawText.trim();
        String lower = text.toLowerCase(Locale.ROOT);

        // lien profond (QR code) : Telegram envoie "/start CODE" quand l'utilisateur ouvre t.me/<bot>?start=CODE
        if (lower.startsWith("/start ")) return link(telegramId, "/lier " + text.substring(7).trim());
        if (lower.equals("/start") || lower.equals("/aide") || lower.equals("/help")) return help();
        if (lower.equals("/annuler")) return cancel(telegramId);
        if (lower.startsWith("/lier")) return link(telegramId, text);
        if (lower.equals("/credit")) return start(telegramId);

        Draft d = drafts.get(telegramId);
        if (d == null) {
            return "Je ne comprends pas ce message.\n\n" + help();
        }
        if (Duration.between(d.updatedAt, clock.instant()).compareTo(DRAFT_VALIDITY) > 0) {
            drafts.remove(telegramId);
            return "La demande en cours a expire. Aucune demande n'a ete enregistree. Tapez /credit pour recommencer.";
        }
        return switch (d.step) {
            case ASK_AMOUNT -> askAmount(d, lower);
            case ASK_DURATION -> askDuration(d, lower);
            case CONFIRM -> confirm(telegramId, d, lower);
        };
    }

    private String help() {
        return """
                Bienvenue sur E-Bank.

                /lier CODE : associer ce compte Telegram a votre compte E-Bank
                (le code s'obtient dans l'application web, page "Mon Telegram")
                /credit : deposer une demande de credit
                /annuler : abandonner la demande en cours""";
    }

    private String link(long telegramId, String text) {
        String[] parts = text.split("\\s+");
        if (parts.length < 2) {
            return "Indiquez le code genere dans l'application web, par exemple : /lier ABCD2345";
        }
        CreditPort.Result r = guarded(() -> credit.link(telegramId, parts[1]));
        if (r == null) return UNAVAILABLE;
        return r.ok()
                ? r.message() + ". Vous pouvez maintenant deposer une demande avec /credit."
                : "Association impossible : " + r.message();
    }

    private String start(long telegramId) {
        Boolean linked = guardedBool(() -> credit.isLinked(telegramId));
        if (linked == null) return UNAVAILABLE;
        if (!linked) {
            return "Ce compte Telegram n'est pas encore associe a votre compte E-Bank.\n"
                    + "Generez un code dans l'application web (page \"Mon Telegram\"), puis envoyez : /lier VOTRE_CODE";
        }
        Draft d = new Draft();
        d.updatedAt = clock.instant();
        drafts.put(telegramId, d);
        return "Demande de credit. Quel montant souhaitez-vous emprunter (en MAD, entre 1 000 et 5 000 000) ?\n"
                + "Tapez /annuler pour abandonner.";
    }

    private String askAmount(Draft d, String lower) {
        BigDecimal amount = parseAmount(lower);
        if (amount == null || amount.compareTo(MIN_AMOUNT) < 0 || amount.compareTo(MAX_AMOUNT) > 0) {
            return "Montant invalide : indiquez un nombre entre 1 000 et 5 000 000 MAD (exemple : 50000).";
        }
        d.amount = amount;
        d.step = Step.ASK_DURATION;
        d.updatedAt = clock.instant();
        return "Sur quelle duree (entre 6 et 360 mois) ? Exemple : 24 ou 2 ans.";
    }

    private String askDuration(Draft d, String lower) {
        Integer months = parseMonths(lower);
        if (months == null || months < MIN_MONTHS || months > MAX_MONTHS) {
            return "Duree invalide : indiquez entre 6 et 360 mois (exemple : 24 ou 2 ans).";
        }
        d.months = months;
        d.step = Step.CONFIRM;
        d.updatedAt = clock.instant();
        NumberFormat nf = NumberFormat.getIntegerInstance(Locale.FRANCE);
        return "Recapitulatif de votre demande :\n"
                + "- Montant : " + nf.format(d.amount) + " MAD\n"
                + "- Duree : " + months + " mois\n\n"
                + "Repondez OUI pour confirmer le depot, ou NON pour annuler.";
    }

    private String confirm(long telegramId, Draft d, String lower) {
        if (lower.equals("oui") || lower.equals("je confirme") || lower.equals("confirmer")) {
            // on retire le brouillon AVANT l'appel : un second "oui" ne peut pas creer une deuxieme demande
            drafts.remove(telegramId);
            CreditPort.Result r = guarded(() -> credit.submit(telegramId, d.amount, d.months));
            if (r == null) {
                return "Le service de credit est momentanement indisponible. Aucune demande n'a ete enregistree, "
                        + "reessayez plus tard avec /credit (ou verifiez dans votre espace E-Bank).";
            }
            return r.ok()
                    ? "Votre demande est enregistree. Reference : " + r.reference()
                    + "\nStatut : en attente. Vous la retrouvez dans votre espace E-Bank."
                    : "La demande n'a pas pu etre enregistree : " + r.message();
        }
        if (lower.equals("non") || lower.equals("annuler")) {
            drafts.remove(telegramId);
            return "Demande annulee. Aucune demande n'a ete enregistree.";
        }
        return "Repondez OUI pour confirmer le depot, ou NON pour annuler.";
    }

    private String cancel(long telegramId) {
        return drafts.remove(telegramId) != null
                ? "Demande annulee. Aucune demande n'a ete enregistree."
                : "Aucune demande en cours.";
    }

    static BigDecimal parseAmount(String lower) {
        String s = lower.replaceAll("(mad|dhs?|dirhams?)", "").replaceAll("[\\s\\u00A0\\u202F]", "").replace(',', '.');
        try {
            return new BigDecimal(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    static Integer parseMonths(String lower) {
        Matcher m = DURATION.matcher(lower.trim());
        if (!m.matches()) return null;
        int n = Integer.parseInt(m.group(1));
        return m.group(2) != null && m.group(2).startsWith("an") ? n * 12 : n;
    }

    private static final String UNAVAILABLE =
            "Le service de credit est momentanement indisponible. Reessayez dans quelques instants.";

    private CreditPort.Result guarded(java.util.function.Supplier<CreditPort.Result> call) {
        try {
            return call.get();
        } catch (RuntimeException e) {
            return null;
        }
    }

    private Boolean guardedBool(java.util.function.BooleanSupplier call) {
        try {
            return call.getAsBoolean();
        } catch (RuntimeException e) {
            return null;
        }
    }
}
