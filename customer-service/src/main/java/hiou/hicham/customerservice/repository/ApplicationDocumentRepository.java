package hiou.hicham.customerservice.repository;

import hiou.hicham.customerservice.entities.ApplicationDocument;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ApplicationDocumentRepository extends JpaRepository<ApplicationDocument, UUID> {
}
