package hiou.hicham.creditservice.controllers;

import hiou.hicham.creditservice.dto.DecisionDto;
import hiou.hicham.creditservice.dto.StatsDto;
import hiou.hicham.creditservice.dto.SubmitCreditDto;
import hiou.hicham.creditservice.entities.Channel;
import hiou.hicham.creditservice.entities.CreditRequest;
import hiou.hicham.creditservice.entities.CreditStatus;
import hiou.hicham.creditservice.events.CreditStream;
import hiou.hicham.creditservice.security.CurrentUser;
import hiou.hicham.creditservice.service.CreditService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/credits")
public class CreditController {

    private final CreditService service;
    private final CreditStream stream;

    public CreditController(CreditService service, CreditStream stream) {
        this.service = service;
        this.stream = stream;
    }

    /** Abonnement temps reel : un conseiller recoit toutes les demandes, un client seulement les siennes. */
    @GetMapping(path = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @PreAuthorize("hasAnyRole('CLIENT', 'CONSEILLER')")
    public SseEmitter stream(Authentication auth) {
        return stream.subscribe(CurrentUser.from(auth));
    }

    /** Depot depuis Angular : l'identite vient du JWT, jamais du corps de la requete. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('CLIENT')")
    public CreditRequest submit(@Valid @RequestBody SubmitCreditDto dto, Authentication auth) {
        CurrentUser u = CurrentUser.from(auth);
        return service.submit(u.id(), u.name(), dto.amount(), dto.durationMonths(), Channel.ANGULAR);
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('CLIENT')")
    public List<CreditRequest> mine(Authentication auth) {
        return service.mine(CurrentUser.from(auth).id());
    }

    @GetMapping
    @PreAuthorize("hasRole('CONSEILLER')")
    public List<CreditRequest> all(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) CreditStatus status) {
        return service.search(from, to, status);
    }

    @GetMapping("/stats")
    @PreAuthorize("hasRole('CONSEILLER')")
    public StatsDto stats(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return service.stats(from, to);
    }

    /** Un client ne peut lire que ses propres demandes ; un conseiller les lit toutes. */
    @GetMapping("/{reference}")
    @PreAuthorize("hasAnyRole('CLIENT', 'CONSEILLER')")
    public CreditRequest get(@PathVariable String reference, Authentication auth) {
        CurrentUser u = CurrentUser.from(auth);
        CreditRequest r = service.get(reference);
        if (!u.advisor() && !r.getCustomerId().equals(u.id())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cette demande ne vous appartient pas");
        }
        return r;
    }

    @PutMapping("/{reference}/decision")
    @PreAuthorize("hasRole('CONSEILLER')")
    public CreditRequest decide(@PathVariable String reference, @Valid @RequestBody DecisionDto dto, Authentication auth) {
        return service.decide(reference, dto.decision(), dto.reason(), CurrentUser.from(auth).name());
    }
}
