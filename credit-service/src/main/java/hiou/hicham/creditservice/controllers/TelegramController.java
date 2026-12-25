package hiou.hicham.creditservice.controllers;

import hiou.hicham.creditservice.entities.TelegramLinkCode;
import hiou.hicham.creditservice.security.CurrentUser;
import hiou.hicham.creditservice.service.TelegramService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;

/** Association du compte Telegram, depuis une session Angular authentifiee (role CLIENT). */
@RestController
@RequestMapping("/telegram")
@PreAuthorize("hasRole('CLIENT')")
public class TelegramController {

    public record LinkCodeDto(String code, Instant expiresAt, String deepLink) { }
    public record LinkStatusDto(boolean linked, Instant linkedAt, Long telegramId) { }

    private final TelegramService service;
    private final String botUsername;

    public TelegramController(TelegramService service, @Value("${telegram.bot-username:}") String botUsername) {
        this.service = service;
        this.botUsername = botUsername;
    }

    @PostMapping("/link-code")
    public LinkCodeDto createCode(Authentication auth) {
        CurrentUser u = CurrentUser.from(auth);
        TelegramLinkCode c = service.createLinkCode(u.id(), u.name());
        // lien profond : ouvre le bot dans Telegram et envoie "/start CODE" (association sans saisie)
        String deepLink = botUsername.isBlank() ? null : "https://t.me/" + botUsername + "?start=" + c.getCode();
        return new LinkCodeDto(c.getCode(), c.getExpiresAt(), deepLink);
    }

    @GetMapping("/link")
    public LinkStatusDto status(Authentication auth) {
        return service.linkOf(CurrentUser.from(auth).id())
                .map(l -> new LinkStatusDto(true, l.getLinkedAt(), l.getTelegramId()))
                .orElse(new LinkStatusDto(false, null, null));
    }

    @DeleteMapping("/link")
    public void unlink(Authentication auth) {
        service.unlink(CurrentUser.from(auth).id());
    }
}
