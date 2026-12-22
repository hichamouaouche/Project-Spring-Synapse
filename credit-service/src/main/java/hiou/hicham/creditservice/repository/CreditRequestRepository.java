package hiou.hicham.creditservice.repository;

import hiou.hicham.creditservice.entities.CreditRequest;
import hiou.hicham.creditservice.entities.CreditStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CreditRequestRepository extends JpaRepository<CreditRequest, UUID> {

    Optional<CreditRequest> findByReference(String reference);

    List<CreditRequest> findByCustomerIdOrderBySubmittedAtDesc(String customerId);

    @Query("""
            select c from CreditRequest c
            where c.submittedAt >= :from and c.submittedAt < :to
              and (:status is null or c.status = :status)
            order by c.submittedAt desc""")
    List<CreditRequest> search(@Param("from") Instant from, @Param("to") Instant to,
                               @Param("status") CreditStatus status);

    boolean existsByReference(String reference);
}
