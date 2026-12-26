package hiou.hicham.creditservice.service;

import hiou.hicham.creditservice.entities.Channel;
import hiou.hicham.creditservice.events.CreditEventPublisher;
import hiou.hicham.creditservice.entities.CreditRequest;
import hiou.hicham.creditservice.entities.CreditStatus;
import hiou.hicham.creditservice.repository.CreditRequestRepository;
import hiou.hicham.creditservice.security.CurrentUser;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Regles metier du depot et de la decision, sans base ni Kafka. */
class CreditServiceTest {

    private final CreditRequestRepository repository = mock(CreditRequestRepository.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final CreditService service = new CreditService(repository, events, new BigDecimal("100000"));
    private final CurrentUser karim = new CurrentUser("adv-1", "Karim", true, false);
    private final CurrentUser omar = new CurrentUser("ana-1", "Omar", false, true);

    private CreditRequest submit(String amount, int months) {
        return service.submit("c1", "Hicham Ouaouche", new BigDecimal(amount), months, Channel.ANGULAR);
    }

    private static void assertStatus(Runnable action, HttpStatus status) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(ResponseStatusException.class,
                e -> assertThat(e.getStatusCode()).isEqualTo(status));
    }

    private CreditRequest existing(CreditStatus status) {
        CreditRequest r = new CreditRequest();
        r.setReference("CR-1");
        r.setStatus(status);
        r.setAmount(new BigDecimal("50000"));
        when(repository.findByReference("CR-1")).thenReturn(Optional.of(r));
        return r;
    }

    @Test
    void depotValideEnAttenteEtPublie() {
        CreditRequest r = submit("50000", 24);
        assertThat(r.getStatus()).isEqualTo(CreditStatus.PENDING);
        assertThat(r.getReference()).startsWith("CR-");
        verify(repository).save(r);
        verify(events).publishEvent(any(Object.class));
    }

    @Test
    void montantHorsBornesRefuse() {
        assertStatus(() -> submit("999", 24), HttpStatus.BAD_REQUEST);
        assertStatus(() -> submit("5000001", 24), HttpStatus.BAD_REQUEST);
        verify(repository, never()).save(any());
    }

    @Test
    void dureeHorsBornesRefusee() {
        assertStatus(() -> submit("50000", 5), HttpStatus.BAD_REQUEST);
        assertStatus(() -> submit("50000", 361), HttpStatus.BAD_REQUEST);
    }

    @Test
    void refusSansMotifImpossible() {
        existing(CreditStatus.PENDING);
        assertStatus(() -> service.decide("CR-1", CreditStatus.REFUSED, " ", karim), HttpStatus.BAD_REQUEST);
    }

    @Test
    void doubleDecisionImpossible() {
        existing(CreditStatus.ACCEPTED);
        assertStatus(() -> service.decide("CR-1", CreditStatus.ACCEPTED, null, karim), HttpStatus.CONFLICT);
    }

    @Test
    void decisionEnregistreLAuteur() {
        CreditRequest r = existing(CreditStatus.PENDING);
        service.decide("CR-1", CreditStatus.REFUSED, "Revenus insuffisants", karim);
        assertThat(r.getStatus()).isEqualTo(CreditStatus.REFUSED);
        assertThat(r.getDecidedBy()).isEqualTo("Karim");
        assertThat(r.getDecidedAt()).isNotNull();
    }

    private CreditRequest big() {
        CreditRequest r = existing(CreditStatus.PENDING);
        r.setAmount(new BigDecimal("100000"));
        return r;
    }

    @Test
    void grosCreditLAccordDuConseillerNeSuffitPas() {
        CreditRequest r = big();
        service.decide("CR-1", CreditStatus.ACCEPTED, null, karim);
        assertThat(r.getStatus()).isEqualTo(CreditStatus.PENDING);
        assertThat(r.getFirstApprovedBy()).isEqualTo("Karim");
        assertThat(r.getDecidedAt()).isNull();
        assertThat(r.forCustomer().getFirstApprovedBy()).isNull();
        verify(events).publishEvent(any(CreditEventPublisher.CreditAdvised.class));
        verify(events, never()).publishEvent(any(CreditEventPublisher.CreditDecided.class));
    }

    @Test
    void grosCreditLAnalysteRendLaDecision() {
        CreditRequest r = big();
        assertStatus(() -> service.decide("CR-1", CreditStatus.ACCEPTED, null, omar), HttpStatus.CONFLICT);
        service.decide("CR-1", CreditStatus.ACCEPTED, null, karim);
        assertStatus(() -> service.decide("CR-1", CreditStatus.ACCEPTED, null, karim), HttpStatus.CONFLICT);
        service.decide("CR-1", CreditStatus.ACCEPTED, null, omar);
        assertThat(r.getStatus()).isEqualTo(CreditStatus.ACCEPTED);
        assertThat(r.getDecidedBy()).isEqualTo("Omar");
    }

    @Test
    void laMemePersonneNeValidePasDeuxFois() {
        big();
        CurrentUser both = new CurrentUser("x", "Sam", true, true);
        service.decide("CR-1", CreditStatus.ACCEPTED, null, both);
        assertStatus(() -> service.decide("CR-1", CreditStatus.ACCEPTED, null, both), HttpStatus.FORBIDDEN);
    }

    @Test
    void refusDuConseillerDefinitif() {
        CreditRequest r = big();
        service.decide("CR-1", CreditStatus.REFUSED, "Revenus insuffisants", karim);
        assertThat(r.getStatus()).isEqualTo(CreditStatus.REFUSED);
    }
}
