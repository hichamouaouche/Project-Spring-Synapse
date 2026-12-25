package hiou.hicham.customerservice.onboarding;

import hiou.hicham.customerservice.entities.AccountApplication;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** Les droits (ADMIN pour /onboarding/admin/**) sont posés dans SecurityConfig. */
@RestController
@RequestMapping("/onboarding")
public class OnboardingController {
    private final OnboardingService service;

    public OnboardingController(OnboardingService service) {
        this.service = service;
    }

    @GetMapping("/me")
    public ResponseEntity<AccountApplication> mine(@AuthenticationPrincipal Jwt jwt) {
        return service.mine(jwt.getSubject()).map(ResponseEntity::ok).orElse(ResponseEntity.noContent().build());
    }

    @PostMapping("/me")
    public AccountApplication submit(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ApplicationForm form) {
        return service.submit(jwt.getSubject(), name(jwt), jwt.getClaimAsString("email"), form);
    }

    @GetMapping("/admin/applications")
    public List<AccountApplication> all() {
        return service.all();
    }

    @PutMapping("/admin/applications/{id}/decision")
    public AccountApplication decide(@PathVariable UUID id, @RequestBody Decision decision, @AuthenticationPrincipal Jwt jwt) {
        return service.decide(id, decision, name(jwt));
    }

    private static String name(Jwt jwt) {
        String n = jwt.getClaimAsString("name");
        return n == null || n.isBlank() ? jwt.getClaimAsString("preferred_username") : n;
    }
}
