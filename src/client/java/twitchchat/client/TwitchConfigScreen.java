package twitchchat.client;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class TwitchConfigScreen extends Screen {
    private final TwitchConfig config;
    private final Runnable onSave;

    private EditBox channelField;
    private EditBox usernameField;
    private EditBox clientIdField;
    private EditBox tokenField;

    public TwitchConfigScreen(TwitchConfig config, Runnable onSave) {
        super(Component.literal("Настройки Twitch Chat Connector"));
        this.config = config;
        this.onSave = onSave;
    }

    @Override
    protected void init() {
        int centerX = this.width / 2;
        int fieldWidth = 220;
        int fieldHeight = 20;
        int startY = this.height / 2 - 68;
        int spacing = 36;
        int leftX = centerX - fieldWidth / 2;

        // Заголовок окна
        this.addRenderableOnly(new StringWidget(
                leftX, startY - 30, fieldWidth, 12,
                this.title, this.font
        ));

        // 1. Название канала
        this.addRenderableOnly(new StringWidget(
                leftX, startY - 12, fieldWidth, 10,
                Component.literal("Название канала (для чтения):"), this.font
        ));
        channelField = new EditBox(this.font, leftX, startY, fieldWidth, fieldHeight, Component.literal("Канал"));
        channelField.setMaxLength(100);
        channelField.setHint(Component.literal("например, steveki101"));
        channelField.setValue(config.channel != null ? config.channel : "");
        this.addRenderableWidget(channelField);

        // 2. Ник на Twitch
        this.addRenderableOnly(new StringWidget(
                leftX, startY + spacing - 12, fieldWidth, 10,
                Component.literal("Твой ник на Twitch (для ответа):"), this.font
        ));
        usernameField = new EditBox(this.font, leftX, startY + spacing, fieldWidth, fieldHeight, Component.literal("Ник на Twitch"));
        usernameField.setMaxLength(100);
        usernameField.setHint(Component.literal("оставь пустым для анонимного режима"));
        usernameField.setValue(config.username != null ? config.username : "");
        this.addRenderableWidget(usernameField);

        // 3. Client ID
        this.addRenderableOnly(new StringWidget(
                leftX, startY + spacing * 2 - 12, fieldWidth, 10,
                Component.literal("Client ID:"), this.font
        ));
        clientIdField = new EditBox(this.font, leftX, startY + spacing * 2, fieldWidth, fieldHeight, Component.literal("Client ID"));
        clientIdField.setMaxLength(128);
        clientIdField.setHint(Component.literal("из Twitch Developer Console"));
        clientIdField.setValue(config.clientId != null ? config.clientId : "");
        this.addRenderableWidget(clientIdField);

        // 4. OAuth Token
        this.addRenderableOnly(new StringWidget(
                leftX, startY + spacing * 3 - 12, fieldWidth, 10,
                Component.literal("OAuth Token (без oauth:):"), this.font
        ));
        tokenField = new EditBox(this.font, leftX, startY + spacing * 3, fieldWidth, fieldHeight, Component.literal("OAuth Token"));
        tokenField.setMaxLength(256);
        tokenField.setHint(Component.literal("твой токен доступа"));
        tokenField.setValue(config.oauthToken != null ? config.oauthToken : "");
        this.addRenderableWidget(tokenField);

        // Кнопки Сохранить / Отмена
        int btnY = startY + spacing * 4 + 8;
        this.addRenderableWidget(Button.builder(Component.literal("Сохранить"), btn -> saveAndClose())
                .bounds(leftX, btnY, 105, 20)
                .build());

        this.addRenderableWidget(Button.builder(Component.literal("Отмена"), btn -> this.onClose())
                .bounds(centerX + 5, btnY, 105, 20)
                .build());
    }

    private void saveAndClose() {
        config.channel = channelField.getValue().trim();
        config.username = usernameField.getValue().trim();
        config.clientId = clientIdField.getValue().trim();
        config.oauthToken = tokenField.getValue().trim();
        config.save();

        if (onSave != null) {
            onSave.run();
        }
        TwitchChatMod.printSystemMessage("Конфиг сохранён! Перезапусти чат (/tcstop и /tcstart), чтобы применить.");
        this.onClose();
    }
}