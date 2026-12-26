package hiou.hicham.customerservice.entities;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Dossier d'ouverture de compte : une seule demande par identité Keycloak (re-déposable après un refus). */
@Entity
@Table(name = "account_application")
@Getter @Setter @NoArgsConstructor
public class AccountApplication {
    @Id
    private UUID id;
    @Column(nullable = false, unique = true)
    private String userId;          // claim "sub" du jeton, jamais fourni par le formulaire
    private String fullName;
    private String email;
    private String phone;
    private String cin;
    private String address;
    private LocalDate birthDate;
    private String documentType;    // type de la pièce jointe ; null : dossier déposé avant son exigence
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ApplicationStatus status;
    @Column(length = 500)
    private String rejectionReason;
    private Instant submittedAt;
    private Instant decidedAt;
    private String decidedBy;
    private Long customerId;
    @Version
    private long version;           // deux administrateurs ne peuvent pas décider en même temps
}
