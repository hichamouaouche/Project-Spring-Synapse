package hiou.hicham.ebankbot.web;

import hiou.hicham.ebankbot.telegram.TelegramConversationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;

/**
 * Meme conversation que sur Telegram, affichee dans l'espace client Angular.
 *
 * Identite : le JWT du client est valide par le bot (role CLIENT), puis le bot demande a credit-service,
 * AVEC ce JWT, l'association Telegram du client connecte. L'identifiant Telegram ainsi obtenu alimente la meme
 * machine a etats (et donc le meme brouillon) que le bot Telegram. Rien n'est lu dans le corps de la requete
 * a part le texte du message.
 */
@RestController
@RequestMapping("/web-chat")
public class WebChatController {

    private static final Logger log = LoggerFactory.getLogger(WebChatController.class);
    private static final int MAX_LENGTH = 200;

    public record MessageRequest(String text) { }
    public record MessageResponse(String reply, boolean linked) { }
    record LinkStatus(boolean linked, Long telegramId) { }

    private final TelegramConversationService conversations;
    private final RestClient creditClient;

    public WebChatController(TelegramConversationService conversations,
                             @Value("${credit.base-url}") String creditBaseUrl) {
        this.conversations = conversations;
        this.creditClient = RestClient.builder().baseUrl(creditBaseUrl).build();
    }

    @PostMapping("/message")
    public MessageResponse message(JwtAuthenticationToken auth, @RequestBody MessageRequest request) {
        String text = request.text() == null ? "" : request.text().trim();
        if (text.isEmpty() || text.length() > MAX_LENGTH) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Message vide ou trop long.");
        }
        LinkStatus link = linkOf(auth);
        if (!link.linked() || link.telegramId() == null) {
            return new MessageResponse("Votre compte Telegram n'est pas encore associe : scannez le QR code ci-dessus.", false);
        }
        String lower = text.toLowerCase(Locale.ROOT);
        if (lower.startsWith("/lier") || lower.startsWith("/start")) {
            // l'association se fait uniquement par code depuis Telegram ; pas de re-association depuis le chat web
            return new MessageResponse("Votre compte est deja associe. Tapez /credit pour deposer une demande.", true);
        }
        return new MessageResponse(conversations.handle(link.telegramId(), true, text), true);
    }

    private LinkStatus linkOf(JwtAuthenticationToken auth) {
        try {
            LinkStatus s = creditClient.get().uri("/telegram/link")
                    .headers(h -> h.setBearerAuth(auth.getToken().getTokenValue()))
                    .retrieve().body(LinkStatus.class);
            return s == null ? new LinkStatus(false, null) : s;
        } catch (RuntimeException e) {
            log.error("Association Telegram introuvable : {}", e.getMessage());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Service de credit indisponible.");
        }
    }
}
