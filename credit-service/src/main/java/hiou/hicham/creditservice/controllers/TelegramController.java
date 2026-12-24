package hiou.hicham.creditservice.controllers;

import hiou.hicham.creditservice.entities.TelegramLinkCode;
import hiou.hicham.creditservice.security.CurrentUser;
import hiou.hicham.creditservice.service.TelegramService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;

/** Association du compte Telegram, depuis une session Angular authentifiee (role CLIENT). */
@RestController
@RequestMapping("/telegram")
@PreAuthorize("hasRole('CLIENT')")
public class TelegramController {

    public record LinkCodeDto(String code, Instant expiresAt) { }
    public record LinkStatusDto(boolean linked, Instant linkedAt) { }

    private final TelegramService service;

    public TelegramController(TelegramService service) {
        this.service = service;
    }

    @PostMapping("/link-code")
    public LinkCodeDto createCode(Authentication auth) {
        CurrentUser u = CurrentUser.from(auth);
        TelegramLinkCode c = service.createLinkCode(u.id(), u.name());
        return new LinkCodeDto(c.getCode(), c.getExpiresAt());
    }

    @GetMapping("/link")
    public LinkStatusDto status(Authentication auth) {
        return service.linkOf(CurrentUser.from(auth).id())
                .map(l -> new LinkStatusDto(true, l.getLinkedAt()))
                .orElse(new LinkStatusDto(false, null));
    }

    @DeleteMapping("/link")
    public void unlink(Authentication auth) {
        service.unlink(CurrentUser.from(auth).id());
    }
}
