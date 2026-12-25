package hiou.hicham.notificationservice.service;

import hiou.hicham.notificationservice.events.CreditEvent;
import hiou.hicham.notificationservice.repository.NotificationRepository;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Idempotence du consommateur : un evenement rejoue ne cree pas de seconde notification. */
class NotificationServiceTest {

    private final NotificationRepository repository = mock(NotificationRepository.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final NotificationService service = new NotificationService(repository, events);

    private static CreditEvent event(UUID id) {
        Instant now = Instant.now();
        return new CreditEvent(id, "CREDIT_DECIDED", "CR-1", "c1", "Hicham Ouaouche", new BigDecimal("50000"), 24,
                "ANGULAR", "ACCEPTED", null, "Karim", now, now, now);
    }

    @Test
    void premiereReceptionCreeUneNotification() {
        assertThat(service.handleDecision(event(UUID.randomUUID()))).isTrue();
        verify(repository).saveAndFlush(any());
    }

    @Test
    void doublonIgnore() {
        UUID id = UUID.randomUUID();
        when(repository.existsByEventId(id)).thenReturn(true);
        assertThat(service.handleDecision(event(id))).isFalse();
        verify(repository, never()).saveAndFlush(any());
        verifyNoInteractions(events);
    }

    @Test
    void evenementIncompletIgnore() {
        assertThat(service.handleDecision(event(null))).isFalse();
        verifyNoInteractions(repository);
    }
}
