package hiou.hicham.auditservice.repository;

import hiou.hicham.auditservice.entities.AuditEntry;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface AuditRepository extends JpaRepository<AuditEntry, UUID> {
    boolean existsByEventId(UUID eventId);
    List<AuditEntry> findByReferenceOrderByOccurredAtAsc(String reference);
    List<AuditEntry> findTop100ByOrderByOccurredAtDesc();
}
