package hiou.hicham.notificationservice.repository;

import hiou.hicham.notificationservice.entities.Notification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {
    boolean existsByEventId(UUID eventId);
    List<Notification> findByCustomerIdOrderByCreatedAtDesc(String customerId);
    long countByEventId(UUID eventId);
}
