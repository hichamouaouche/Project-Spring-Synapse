package hiou.hicham.customerservice.repository;

import hiou.hicham.customerservice.entities.AccountApplication;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AccountApplicationRepository extends JpaRepository<AccountApplication, UUID> {
    Optional<AccountApplication> findByUserId(String userId);
    List<AccountApplication> findAllByOrderBySubmittedAtDesc();
    boolean existsByCinAndUserIdNot(String cin, String userId);
}
