package hiou.hicham.creditservice.repository;

import hiou.hicham.creditservice.entities.TelegramLink;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface TelegramLinkRepository extends JpaRepository<TelegramLink, UUID> {
    Optional<TelegramLink> findByTelegramId(long telegramId);
    Optional<TelegramLink> findByCustomerId(String customerId);
}
