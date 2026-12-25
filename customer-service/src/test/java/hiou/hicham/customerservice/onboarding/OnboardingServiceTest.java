package hiou.hicham.customerservice.onboarding;

import hiou.hicham.customerservice.entities.AccountApplication;
import hiou.hicham.customerservice.entities.ApplicationStatus;
import hiou.hicham.customerservice.entities.Customer;
import hiou.hicham.customerservice.repository.AccountApplicationRepository;
import hiou.hicham.customerservice.repository.CustomerRepository;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Règles d'ouverture de compte, sans base ni Keycloak. */
class OnboardingServiceTest {

    private final AccountApplicationRepository applications = mock(AccountApplicationRepository.class);
    private final CustomerRepository customers = mock(CustomerRepository.class);
    private final IdentityProvider identity = mock(IdentityProvider.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final OnboardingService service = new OnboardingService(applications, customers, identity, events);

    private static ApplicationForm form(LocalDate birth) {
        return new ApplicationForm("+212 600000000", "ab12345", "Mohammedia", birth, true);
    }

    private AccountApplication existing(ApplicationStatus status) {
        AccountApplication a = new AccountApplication();
        a.setId(UUID.randomUUID());
        a.setUserId("u1");
        a.setStatus(status);
        when(applications.findById(a.getId())).thenReturn(Optional.of(a));
        when(applications.findByUserId("u1")).thenReturn(Optional.of(a));
        return a;
    }

    private static void assertStatus(Runnable action, HttpStatus status) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(ResponseStatusException.class,
                e -> assertThat(e.getStatusCode()).isEqualTo(status));
    }

    @Test
    void mineurRefuse() {
        assertStatus(() -> service.submit("u1", "N", "n@x.ma", form(LocalDate.now().minusYears(17))), HttpStatus.BAD_REQUEST);
    }

    @Test
    void secondDossierImpossibleTantQueEnAttente() {
        existing(ApplicationStatus.PENDING);
        assertStatus(() -> service.submit("u1", "N", "n@x.ma", form(LocalDate.of(2000, 1, 1))), HttpStatus.CONFLICT);
    }

    @Test
    void approbationCreeLeClientEtDonneLeRole() {
        AccountApplication a = existing(ApplicationStatus.PENDING);
        when(customers.save(any())).thenReturn(Customer.builder().id(9L).build());
        service.decide(a.getId(), new Decision(true, null), "Admin");
        assertThat(a.getStatus()).isEqualTo(ApplicationStatus.APPROVED);
        assertThat(a.getCustomerId()).isEqualTo(9L);
        verify(identity).grantClientRole("u1");
        verify(events).publishEvent(new CustomerApproved(9L));
    }

    @Test
    void refusSansMotifImpossible() {
        AccountApplication a = existing(ApplicationStatus.PENDING);
        assertStatus(() -> service.decide(a.getId(), new Decision(false, " "), "Admin"), HttpStatus.BAD_REQUEST);
        verifyNoInteractions(identity);
    }

    @Test
    void doubleDecisionImpossible() {
        AccountApplication a = existing(ApplicationStatus.APPROVED);
        assertStatus(() -> service.decide(a.getId(), new Decision(true, null), "Admin"), HttpStatus.CONFLICT);
        verifyNoInteractions(identity);
    }
}
