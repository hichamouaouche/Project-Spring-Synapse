package hiou.hicham.auditservice.controllers;

import hiou.hicham.auditservice.entities.AuditEntry;
import hiou.hicham.auditservice.repository.AuditRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/audit")
@PreAuthorize("hasAnyRole('CONSEILLER', 'ANALYSTE')")
public class AuditController {

    private final AuditRepository repository;

    public AuditController(AuditRepository repository) {
        this.repository = repository;
    }

    /** Historique complet d'une demande (depot puis decision), par ordre chronologique. */
    @GetMapping("/{reference}")
    public List<AuditEntry> byReference(@PathVariable String reference) {
        return repository.findByReferenceOrderByOccurredAtAsc(reference);
    }

    /** Les 100 derniers evenements, tous dossiers confondus. */
    @GetMapping
    public List<AuditEntry> latest() {
        return repository.findTop100ByOrderByOccurredAtDesc();
    }
}
