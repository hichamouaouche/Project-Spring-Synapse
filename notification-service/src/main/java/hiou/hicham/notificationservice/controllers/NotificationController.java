package hiou.hicham.notificationservice.controllers;

import hiou.hicham.notificationservice.entities.Notification;
import hiou.hicham.notificationservice.repository.NotificationRepository;
import hiou.hicham.notificationservice.security.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/notifications")
@PreAuthorize("hasRole('CLIENT')")
public class NotificationController {

    private final NotificationRepository repository;

    public NotificationController(NotificationRepository repository) {
        this.repository = repository;
    }

    /** Chaque client ne voit que ses propres notifications. */
    @GetMapping("/me")
    public List<Notification> mine(Authentication auth) {
        return repository.findByCustomerIdOrderByCreatedAtDesc(CurrentUser.from(auth).id());
    }

    @PutMapping("/{id}/read")
    @Transactional
    public Notification markRead(@PathVariable UUID id, Authentication auth) {
        Notification n = repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification introuvable"));
        if (!n.getCustomerId().equals(CurrentUser.from(auth).id())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cette notification ne vous appartient pas");
        }
        n.setRead(true);
        return n;
    }
}
