package hiou.hicham.auditservice.events;

import hiou.hicham.auditservice.repository.AuditRepository;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Le journal d'audit enregistre chaque evenement une seule fois et survit aux messages illisibles. */
class AuditListenerTest {

    private final AuditRepository repository = mock(AuditRepository.class);
    private final AuditListener listener = new AuditListener(repository, JsonMapper.builder().build());

    private static String payload(UUID id) {
        return "{\"eventId\":\"" + id + "\",\"type\":\"CREDIT_CREATED\",\"reference\":\"CR-1\","
                + "\"amount\":50000,\"durationMonths\":24}";
    }

    @Test
    void nouvelEvenementJournalise() {
        listener.onEvent(payload(UUID.randomUUID()));
        verify(repository).saveAndFlush(any());
    }

    @Test
    void evenementRejoueIgnore() {
        UUID id = UUID.randomUUID();
        when(repository.existsByEventId(id)).thenReturn(true);
        listener.onEvent(payload(id));
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void messageIllisibleIgnore() {
        listener.onEvent("pas du json");
        verifyNoInteractions(repository);
    }
}
