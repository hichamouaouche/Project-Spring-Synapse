package hiou.hicham.customerservice.onboarding;

import hiou.hicham.customerservice.entities.AccountApplication;
import hiou.hicham.customerservice.entities.ApplicationDocument;
import hiou.hicham.customerservice.entities.ApplicationStatus;
import hiou.hicham.customerservice.entities.Customer;
import hiou.hicham.customerservice.repository.AccountApplicationRepository;
import hiou.hicham.customerservice.repository.ApplicationDocumentRepository;
import hiou.hicham.customerservice.repository.CustomerRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class OnboardingService {
    private final AccountApplicationRepository applications;
    private final CustomerRepository customers;
    private final IdentityProvider identity;
    private final ApplicationEventPublisher events;
    private final ApplicationDocumentRepository documents;

    public OnboardingService(AccountApplicationRepository applications, CustomerRepository customers,
                             IdentityProvider identity, ApplicationEventPublisher events,
                             ApplicationDocumentRepository documents) {
        this.documents = documents;
        this.applications = applications;
        this.customers = customers;
        this.identity = identity;
        this.events = events;
    }

    public Optional<AccountApplication> mine(String userId) {
        return applications.findByUserId(userId);
    }

    public List<AccountApplication> all() {
        return applications.findAllByOrderBySubmittedAtDesc();
    }

    public ApplicationDocument document(UUID applicationId) {
        return documents.findById(applicationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Aucune pièce jointe"));
    }

    @Transactional
    public AccountApplication submit(String userId, String fullName, String email, ApplicationForm form, byte[] document) {
        if (form.birthDate().isAfter(LocalDate.now().minusYears(18))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Il faut avoir au moins 18 ans.");
        }
        AccountApplication a = applications.findByUserId(userId).orElse(null);
        if (a != null && a.getStatus() != ApplicationStatus.REJECTED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Un dossier est déjà en cours.");
        }
        String cin = form.cin().toUpperCase();
        if (applications.existsByCinAndUserIdNot(cin, userId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cette pièce d'identité est déjà utilisée.");
        }
        String documentType = IdentityDocument.contentType(document);
        if (a == null) {
            a = new AccountApplication();
            a.setId(UUID.randomUUID());
            a.setUserId(userId);
        }
        a.setFullName(fullName);
        a.setEmail(email);
        a.setPhone(form.phone().trim());
        a.setCin(cin);
        a.setAddress(form.address().trim());
        a.setBirthDate(form.birthDate());
        a.setStatus(ApplicationStatus.PENDING);
        a.setRejectionReason(null);
        a.setDecidedAt(null);
        a.setDecidedBy(null);
        a.setSubmittedAt(Instant.now());
        a.setDocumentType(documentType);
        documents.save(new ApplicationDocument(a.getId(), documentType, document));
        return applications.save(a);
    }

    /** Si Keycloak échoue, la transaction est annulée : le dossier reste en attente et peut être rejoué. */
    @Transactional
    public AccountApplication decide(UUID id, Decision decision, String adminName) {
        AccountApplication a = applications.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Dossier introuvable"));
        if (a.getStatus() != ApplicationStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ce dossier a déjà été traité.");
        }
        if (!decision.approved() && (decision.reason() == null || decision.reason().isBlank())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Un motif est obligatoire pour refuser.");
        }
        if (decision.approved() && a.getDocumentType() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Aucune pièce d'identité : refusez le dossier pour que le demandeur le renvoie.");
        }
        a.setDecidedAt(Instant.now());
        a.setDecidedBy(adminName);
        if (!decision.approved()) {
            a.setStatus(ApplicationStatus.REJECTED);
            a.setRejectionReason(decision.reason().trim());
            return applications.save(a);
        }
        Customer customer = customers.findByKeycloakUserId(a.getUserId()).orElseGet(() -> customers.save(
                Customer.builder().name(a.getFullName()).email(a.getEmail()).keycloakUserId(a.getUserId()).build()));
        a.setStatus(ApplicationStatus.APPROVED);
        a.setCustomerId(customer.getId());
        applications.saveAndFlush(a);
        identity.grantClientRole(a.getUserId());
        events.publishEvent(new CustomerApproved(customer.getId()));
        return a;
    }
}
