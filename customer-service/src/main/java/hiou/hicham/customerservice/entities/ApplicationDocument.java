package hiou.hicham.customerservice.entities;

import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

/** Pièce d'identité d'un dossier. Table séparée : le contenu n'est jamais chargé avec la liste des dossiers. */
@Entity
@Table(name = "account_document")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor
public class ApplicationDocument {
    @Id
    private UUID applicationId;
    @Column(nullable = false)
    private String contentType;
    @Column(nullable = false, length = 2 * 1024 * 1024)
    private byte[] content;
}
