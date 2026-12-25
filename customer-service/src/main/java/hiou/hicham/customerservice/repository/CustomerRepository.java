package hiou.hicham.customerservice.repository;

import hiou.hicham.customerservice.entities.Customer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CustomerRepository extends JpaRepository<Customer, Long> {
    Optional<Customer> findByKeycloakUserId(String keycloakUserId);
}
