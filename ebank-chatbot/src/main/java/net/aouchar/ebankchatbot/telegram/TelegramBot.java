package net.aouchar.ebankchatbot.telegram;

import jakarta.annotation.PostConstruct;
import net.aouchar.ebankchatbot.agents.EbankAIAgent;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.content.Media;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.stereotype.Component;
import org.springframework.util.MimeTypeUtils;
import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.TelegramBotsApi;
import org.telegram.telegrambots.meta.api.methods.ActionType;
import org.telegram.telegrambots.meta.api.methods.GetFile;
import org.telegram.telegrambots.meta.api.methods.send.SendChatAction;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.File;
import org.telegram.telegrambots.meta.api.objects.PhotoSize;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.updatesreceivers.DefaultBotSession;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;

@Component
@ConditionalOnProperty(name = "telegram.enabled", havingValue = "true")
public class TelegramBot extends TelegramLongPollingBot {

    private final String telegramBotToken;
    private final String botUsername;
    private final EbankAIAgent aiAgent;

    public TelegramBot(
            @Value("${telegram.token:}") String telegramBotToken,
            @Value("${telegram.username:}") String botUsername,
            EbankAIAgent aiAgent
    ) {
        super(telegramBotToken);
        this.telegramBotToken = telegramBotToken;
        this.botUsername = botUsername;
        this.aiAgent = aiAgent;
    }

    @PostConstruct
    public void registerTelegramBot() {
        try {
            TelegramBotsApi api = new TelegramBotsApi(DefaultBotSession.class);
            api.registerBot(this);
        } catch (TelegramApiException e) {
            // On journalise au lieu de faire planter toute l'application (token invalide, pas de réseau...)
            System.err.println("Impossible d'enregistrer le bot Telegram : " + e.getMessage());
        }
    }

    @Override
    public void onUpdateReceived(Update telegramRequest) {
        try {
            if (!telegramRequest.hasMessage()) {
                return;
            }

            var message = telegramRequest.getMessage();
            String messageText = message.getText();
            Long chatId = message.getChatId();
            if (chatId == null) {
                return;
            }

            List<PhotoSize> photos = message.getPhoto();
            List<Media> mediaList = new ArrayList<>();
            String caption = null;

            if (photos != null && !photos.isEmpty()) {
                caption = message.getCaption();
                if (caption == null || caption.isBlank()) {
                    caption = "Que vois-tu sur cette image ?";
                }

                // Telegram fournit plusieurs résolutions : la dernière est la plus haute qualité
                PhotoSize bestPhoto = photos.get(photos.size() - 1);
                GetFile getFile = new GetFile(bestPhoto.getFileId());
                File file = execute(getFile);
                String filePath = file.getFilePath();
                String fileUrl = "https://api.telegram.org/file/bot" + getBotToken() + "/" + filePath;

                byte[] imageBytes = downloadBytes(fileUrl);
                Media media = Media.builder()
                        .mimeType(MimeTypeUtils.IMAGE_JPEG)
                        .data(new ByteArrayResource(imageBytes))
                        .build();
                mediaList.add(media);
            }

            String query = (messageText != null && !messageText.isBlank()) ? messageText : caption;
            if (query == null || query.isBlank()) {
                return;
            }

            sendTypingQuestion(chatId);

            UserMessage userMessage = UserMessage.builder()
                    .text(query)
                    .media(mediaList)
                    .build();

            String answer = aiAgent.chat(String.valueOf(chatId), new Prompt(userMessage));
            sendTextMessage(chatId, answer);
        } catch (TelegramApiException | IOException e) {
            throw new RuntimeException("Erreur lors du traitement du message Telegram", e);
        }
    }

    private byte[] downloadBytes(String url) throws IOException {
        try (InputStream in = URI.create(url).toURL().openStream()) {
            return in.readAllBytes();
        }
    }

    @Override
    public String getBotUsername() {
        return botUsername;
    }

    @Override
    public String getBotToken() {
        return telegramBotToken;
    }

    public void sendTextMessage(long chatId, String text) throws TelegramApiException {
        SendMessage sendMessage = new SendMessage(String.valueOf(chatId), text);
        execute(sendMessage);
    }

    private void sendTypingQuestion(long chatId) throws TelegramApiException {
        SendChatAction sendChatAction = new SendChatAction();
        sendChatAction.setChatId(String.valueOf(chatId));
        sendChatAction.setAction(ActionType.TYPING);
        execute(sendChatAction);
    }
}