package hiou.hicham.customerservice.onboarding;

import hiou.hicham.customerservice.entities.AccountApplication;
import hiou.hicham.customerservice.entities.ApplicationDocument;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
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

    /** Formulaire et pièce d'identité dans la même requête : aucun dossier sans pièce. */
    @PostMapping(path = "/me", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public AccountApplication submit(@AuthenticationPrincipal Jwt jwt, @Valid @ModelAttribute ApplicationForm form,
                                     @RequestParam("document") MultipartFile document) throws IOException {
        return service.submit(jwt.getSubject(), name(jwt), jwt.getClaimAsString("email"), form, document.getBytes());
    }

    @GetMapping("/admin/applications")
    public List<AccountApplication> all() {
        return service.all();
    }

    /** Réservé au rôle ADMIN (SecurityConfig) ; jamais mise en cache. */
    @GetMapping("/admin/applications/{id}/document")
    public ResponseEntity<byte[]> document(@PathVariable UUID id) {
        ApplicationDocument d = service.document(id);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options", "nosniff")
                .contentType(MediaType.parseMediaType(d.getContentType()))
                .body(d.getContent());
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
