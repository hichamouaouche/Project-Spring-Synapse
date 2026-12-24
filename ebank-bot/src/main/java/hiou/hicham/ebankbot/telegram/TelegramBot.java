package hiou.hicham.ebankbot.telegram;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.client.okhttp.OkHttpTelegramClient;
import org.telegram.telegrambots.longpolling.TelegramBotsLongPollingApplication;
import org.telegram.telegrambots.longpolling.util.LongPollingSingleThreadUpdateConsumer;
import org.telegram.telegrambots.meta.api.methods.ActionType;
import org.telegram.telegrambots.meta.api.methods.send.SendChatAction;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.message.Message;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.generics.TelegramClient;


@Component
@ConditionalOnProperty(name = "telegram.enabled", havingValue = "true")
public class TelegramBot implements LongPollingSingleThreadUpdateConsumer {

    private static final Logger log = LoggerFactory.getLogger(TelegramBot.class);
    private static final int TELEGRAM_MAX_LENGTH = 4096;

    private final String telegramBotToken;
    private final TelegramConversationService conversations;
    private final TelegramClient telegramClient;
    private TelegramBotsLongPollingApplication botsApplication;

    // Token injecte par le constructeur : il est disponible tout de suite pour creer le client
    public TelegramBot(TelegramConversationService conversations, @Value("${telegram.token}") String telegramBotToken) {
        this.conversations = conversations;
        this.telegramBotToken = telegramBotToken;
        this.telegramClient = new OkHttpTelegramClient(telegramBotToken);
    }

    @PostConstruct
    public void registerTelegramBot() {
        try {
            botsApplication = new TelegramBotsLongPollingApplication();
            botsApplication.registerBot(telegramBotToken, this);
        } catch (TelegramApiException e) {
            throw new RuntimeException("Impossible d'enregistrer le bot Telegram", e);
        }
    }

    @PreDestroy
    public void shutdown() throws Exception {
        if (botsApplication != null) botsApplication.close();
    }

    /**
     * Seuls les messages texte d'une conversation privee sont traites, par la machine a etats
     * (TelegramConversationService). Aucun message Telegram n'est transmis a l'agent IA :
     * il disposerait des outils clients/comptes de la banque.
     */
    @Override
    public void consume(Update update) {
        if (!update.hasMessage()) return;
        Message message = update.getMessage();
        Long chatId = message.getChatId();
        try {
            if (message.getText() == null) {
                sendTextMessage(chatId, "Je ne peux traiter que du texte. Tapez /aide pour la liste des commandes.");
                return;
            }
            boolean privateChat = message.getChat() != null && message.getChat().isUserChat();
            long telegramId = message.getFrom() != null ? message.getFrom().getId() : chatId;
            sendTextMessage(chatId, conversations.handle(telegramId, privateChat, message.getText()));
        } catch (Exception e) {
            log.error("Erreur lors du traitement du message Telegram (chat {})", chatId, e);
            try {
                sendTextMessage(chatId, "Une erreur est survenue, reessayez plus tard.");
            } catch (TelegramApiException ignored) {
                // rien de plus a faire
            }
        }
    }

    private void sendTextMessage(Long chatId, String text) throws TelegramApiException {
        if (text == null || text.isBlank()) text = "(reponse vide)";
        // Telegram refuse les messages de plus de 4096 caracteres : on decoupe
        for (int start = 0; start < text.length(); start += TELEGRAM_MAX_LENGTH) {
            String part = text.substring(start, Math.min(text.length(), start + TELEGRAM_MAX_LENGTH));
            telegramClient.execute(SendMessage.builder()
                    .chatId(chatId)
                    .text(part)
                    .build());
        }
    }

    private void sendTypingAction(Long chatId) throws TelegramApiException {
        telegramClient.execute(SendChatAction.builder()
                .chatId(chatId)
                .action(ActionType.TYPING.toString())
                .build());
    }
}
