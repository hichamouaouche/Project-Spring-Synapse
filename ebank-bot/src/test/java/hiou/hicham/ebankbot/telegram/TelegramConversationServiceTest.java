package hiou.hicham.ebankbot.telegram;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TelegramConversationServiceTest {

    /** Faux microservice de credit : enregistre les appels pour verifier qu'aucun depot n'a lieu sans confirmation. */
    static class FakeCredit implements CreditPort {
        boolean linked = true;
        boolean down = false;
        final List<String> submitted = new ArrayList<>();

        public boolean isLinked(long id) { check(); return linked; }
        public Result link(long id, String code) {
            check();
            return code.equals("GOOD2345") ? new Result(true, null, "Compte associe a Amine") : new Result(false, null, "Code invalide.");
        }
        public Result submit(long id, BigDecimal amount, int months) {
            check();
            submitted.add(id + ":" + amount + ":" + months);
            return new Result(true, "CR-2026-TEST01", "ok");
        }
        private void check() { if (down) throw new IllegalStateException("service down"); }
    }

    static class MutableClock extends Clock {
        Instant now = Instant.parse("2026-12-24T10:00:00Z");
        public java.time.ZoneId getZone() { return ZoneOffset.UTC; }
        public Clock withZone(java.time.ZoneId z) { return this; }
        public Instant instant() { return now; }
    }

    FakeCredit credit;
    MutableClock clock;
    TelegramConversationService conv;
    static final long ME = 42L;

    @BeforeEach
    void setUp() {
        credit = new FakeCredit();
        clock = new MutableClock();
        conv = new TelegramConversationService(credit, clock);
    }

    private String say(String text) { return conv.handle(ME, true, text); }

    private void reachConfirmation() {
        say("/credit"); say("50000"); say("24");
    }

    @Test
    void fullFlowSubmitsOnlyAfterExplicitConfirmation() {
        assertTrue(say("/credit").contains("Quel montant"));
        assertTrue(say("50 000 MAD").contains("duree"));
        String recap = say("2 ans").replaceAll("[\\u00A0\\u202F]", " "); // espaces insecables du format francais
        assertTrue(recap.contains("50 000") && recap.contains("24 mois") && recap.contains("OUI"));
        assertTrue(credit.submitted.isEmpty(), "rien n'est depose avant la confirmation");
        String done = say("oui");
        assertTrue(done.contains("CR-2026-TEST01"));
        assertEquals(List.of("42:50000:24"), credit.submitted);
    }

    @Test
    void interruptedExchangeCreatesNothing() {
        say("/credit"); say("50000"); // l'utilisateur s'arrete avant la duree et la confirmation
        assertTrue(credit.submitted.isEmpty());
        reachConfirmation();           // meme chose : on s'arrete au recapitulatif
        assertTrue(credit.submitted.isEmpty());
    }

    @Test
    void refusalOrCancellationCreatesNothing() {
        reachConfirmation();
        assertTrue(say("non").contains("annulee"));
        reachConfirmation();
        assertTrue(say("/annuler").contains("annulee"));
        assertTrue(credit.submitted.isEmpty());
        assertFalse(say("oui").contains("CR-"), "un 'oui' sans demande en cours ne depose rien");
    }

    @Test
    void ambiguousAnswerIsNotAConfirmation() {
        reachConfirmation();
        for (String s : new String[]{"peut-etre", "ok", "yes", "oui merci", ""}) {
            say(s);
        }
        assertTrue(credit.submitted.isEmpty());
    }

    @Test
    void secondYesDoesNotCreateSecondRequest() {
        reachConfirmation();
        say("oui"); say("oui");
        assertEquals(1, credit.submitted.size());
    }

    @Test
    void invalidAmountsAndDurationsAreRejectedAndAskedAgain() {
        say("/credit");
        assertTrue(say("10").contains("invalide"));
        assertTrue(say("abc").contains("invalide"));
        assertTrue(say("99999999").contains("invalide"));
        say("1000");
        assertTrue(say("2").contains("invalide"));
        assertTrue(say("400").contains("invalide"));
        assertTrue(credit.submitted.isEmpty());
    }

    @Test
    void unlinkedAccountCannotStartARequest() {
        credit.linked = false;
        assertTrue(say("/credit").contains("pas encore associe"));
        assertFalse(say("50000").contains("duree"));
        assertTrue(credit.submitted.isEmpty());
    }

    @Test
    void expiredDraftIsDiscarded() {
        reachConfirmation();
        clock.now = clock.now.plus(Duration.ofMinutes(11));
        assertTrue(say("oui").contains("expire"));
        assertTrue(credit.submitted.isEmpty());
    }

    @Test
    void groupChatsAreRefused() {
        assertTrue(conv.handle(ME, false, "/credit").contains("privee"));
        assertTrue(credit.submitted.isEmpty());
    }

    @Test
    void serviceOutageAtConfirmationReportsNothingWasCreated() {
        reachConfirmation();
        credit.down = true;
        String reply = say("oui");
        assertTrue(reply.contains("indisponible") && reply.contains("Aucune demande"));
        assertTrue(credit.submitted.isEmpty());
    }

    @Test
    void linkCommand() {
        assertTrue(say("/lier").contains("code"));
        assertTrue(say("/lier WRONG").contains("impossible"));
        assertTrue(say("/lier GOOD2345").contains("associe"));
    }

    @Test
    void deepLinkStartPayloadLinksTheAccount() {
        assertTrue(say("/start GOOD2345").contains("associe"));
        assertTrue(say("/start WRONG").contains("impossible"));
        assertTrue(say("/start").contains("Bienvenue"));
    }
}
