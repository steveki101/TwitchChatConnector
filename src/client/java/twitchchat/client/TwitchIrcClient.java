package twitchchat.client;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.CompletionStage;

public class TwitchIrcClient {
    private final TwitchConfig config;
    private final TwitchHelixApi api;
    private final HttpClient httpClient = HttpClient.newHttpClient();
    private WebSocket webSocket;
    private boolean connected = false;
    private boolean anonymousMode = true;
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss");
    private final List<String> chatHistory = Collections.synchronizedList(new ArrayList<>());
    private final Map<String, String> messageAuthors = Collections.synchronizedMap(new HashMap<>());

    public List<String> getChatHistory() {
        synchronized (chatHistory) {
            return new ArrayList<>(chatHistory);
        }
    }

    public TwitchIrcClient(TwitchConfig config, TwitchHelixApi api) {
        this.config = config;
        this.api = api;
    }

    public boolean isConnected() {
        return connected;
    }

    public void start() {
        if (connected) {
            TwitchChatMod.printSystemMessage("Чат уже запущен.");
            return;
        }

        chatHistory.clear();
        messageAuthors.clear();
        this.anonymousMode = config.isAnonymous();
        String targetChannel = (config.channel == null || config.channel.trim().isEmpty())
                ? "steveki101"
                : config.channel.trim().toLowerCase();

        if (anonymousMode) {
            TwitchChatMod.printSystemMessage("Подключение к #" + targetChannel + " (анонимный режим, только чтение)...");
        } else {
            TwitchChatMod.printSystemMessage("Подключение к #" + targetChannel + "...");
            api.initIds().thenAccept(success -> {
                if (!success) {
                    TwitchChatMod.printSystemMessage("Не удалось получить ID канала/модератора. Проверь oauthToken и clientId в конфиге.");
                }
            });
        }

        httpClient.newWebSocketBuilder()
                .buildAsync(URI.create("wss://irc-ws.chat.twitch.tv:443"), new WebSocket.Listener() {
                    private final StringBuilder buffer = new StringBuilder();

                    @Override
                    public void onOpen(WebSocket ws) {
                        webSocket = ws;
                        connected = true;
                        ws.sendText("CAP REQ :twitch.tv/tags twitch.tv/commands", true);

                        if (anonymousMode) {
                            String anonNick = "justinfan" + (10000 + new Random().nextInt(89999));
                            ws.sendText("PASS SCHMOOPIIE", true);
                            ws.sendText("NICK " + anonNick, true);
                        } else {
                            ws.sendText("PASS " + config.getIrcToken(), true);
                            ws.sendText("NICK " + config.username.trim().toLowerCase(), true);
                        }

                        ws.sendText("JOIN #" + targetChannel, true);
                        TwitchChatMod.printSystemMessage("Подключено к #" + targetChannel);
                        WebSocket.Listener.super.onOpen(ws);
                    }

                    @Override
                    public CompletionStage<?> onText(WebSocket ws, CharSequence data, boolean last) {
                        buffer.append(data);
                        if (last) {
                            String raw = buffer.toString();
                            buffer.setLength(0);
                            for (String line : raw.split("\r\n")) {
                                handleLine(ws, line);
                            }
                        }
                        return WebSocket.Listener.super.onText(ws, data, last);
                    }

                    @Override
                    public CompletionStage<?> onClose(WebSocket ws, int statusCode, String reason) {
                        connected = false;
                        TwitchChatMod.printSystemMessage("Соединение с Twitch закрыто.");
                        return WebSocket.Listener.super.onClose(ws, statusCode, reason);
                    }
                });
    }

    public void stop() {
        if (webSocket != null && connected) {
            webSocket.sendClose(WebSocket.NORMAL_CLOSURE, "Stopped by user");
            connected = false;
            webSocket = null;
            TwitchChatMod.printSystemMessage("Чат остановлен.");
        } else {
            TwitchChatMod.printSystemMessage("Чат не запущен.");
        }
    }

    public void sendMessage(String text) {
        if (!connected || webSocket == null) {
            TwitchChatMod.printSystemMessage("Сначала запусти чат командой /tcstart");
            return;
        }
        if (anonymousMode) {
            TwitchChatMod.printSystemMessage("В анонимном режиме отправка сообщений недоступна. Укажи username, oauthToken и clientId в конфиге.");
            return;
        }
        String targetChannel = config.channel.trim().toLowerCase();
        webSocket.sendText("PRIVMSG #" + targetChannel + " :" + text, true);
        displayMessage(config.username, text, null, null, false, null);
    }

    public void sendReply(String parentMessageId, String text) {
        if (!connected || webSocket == null) {
            TwitchChatMod.printSystemMessage("Сначала запусти чат командой /tcstart");
            return;
        }
        if (anonymousMode) {
            TwitchChatMod.printSystemMessage("В анонимном режиме ответы недоступны. Укажи username, oauthToken и clientId в конфиге.");
            return;
        }
        String targetChannel = config.channel.trim().toLowerCase();
        String raw = "@reply-parent-msg-id=" + parentMessageId + " PRIVMSG #" + targetChannel + " :" + text;
        webSocket.sendText(raw, true);
        String replyTo = messageAuthors.get(parentMessageId);
        displayMessage(config.username, text, null, null, false, replyTo);
    }

    private void handleLine(WebSocket ws, String line) {
        if (line.startsWith("PING")) {
            ws.sendText("PONG :tmi.twitch.tv", true);
            return;
        }
        if (!line.contains(" PRIVMSG ")) return;

        Map<String, String> tags = new HashMap<>();
        String rest = line;
        if (rest.startsWith("@")) {
            int spaceIdx = rest.indexOf(' ');
            String tagPart = rest.substring(1, spaceIdx);
            for (String kv : tagPart.split(";")) {
                int eq = kv.indexOf('=');
                if (eq > 0) {
                    tags.put(kv.substring(0, eq), kv.substring(eq + 1));
                }
            }
            rest = rest.substring(spaceIdx + 1);
        }

        int msgStart = rest.indexOf(" :", rest.indexOf("PRIVMSG"));
        if (msgStart == -1) return;
        String text = rest.substring(msgStart + 2);

        String displayName = tags.getOrDefault("display-name", "Unknown");
        if (displayName.isEmpty()) {
            displayName = rest.substring(1, rest.indexOf('!'));
        }
        String messageId = tags.get("id");
        String colorHex = tags.get("color");
        boolean isMod = "1".equals(tags.get("mod"))
                || tags.getOrDefault("badges", "").contains("moderator/");

        String replyTo = tags.getOrDefault("reply-parent-display-name", "");
        if (replyTo.isEmpty()) {
            replyTo = tags.getOrDefault("reply-parent-user-login", "");
        }
        if (!replyTo.isEmpty() && text.toLowerCase().startsWith("@" + replyTo.toLowerCase() + " ")) {
            text = text.substring(replyTo.length() + 2);
        }

        if (messageId != null && !messageId.isEmpty()) {
            messageAuthors.put(messageId, displayName);
        }

        displayMessage(displayName, text, messageId, colorHex, isMod, replyTo);
    }

    private void displayMessage(String author, String text, String messageId, String colorHex, boolean isMod, String replyTo) {
        String time = LocalTime.now().format(TIME_FMT);
        String modPrefixLog = isMod ? "[M] " : "";
        String replySuffix = (replyTo != null && !replyTo.isEmpty()) ? " → " + replyTo : "";
        chatHistory.add("[" + time + "] " + modPrefixLog + author + replySuffix + ": " + text);

        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            if (mc.player == null) return;

            MutableComponent line = Component.empty();

            // Кнопки [X] и [R] показываются только если мод не в анонимном режиме
            if (!anonymousMode && messageId != null && !messageId.isEmpty()) {
                Component delBtn = Component.literal("[X]")
                        .setStyle(Style.EMPTY
                                .withColor(ChatFormatting.RED)
                                .withBold(true)
                                .withClickEvent(new ClickEvent.RunCommand("/tcdel " + messageId))
                                .withHoverEvent(new HoverEvent.ShowText(Component.literal("Удалить сообщение"))));

                Component replyBtn = Component.literal("[R]")
                        .setStyle(Style.EMPTY
                                .withColor(ChatFormatting.GREEN)
                                .withBold(true)
                                .withClickEvent(new ClickEvent.SuggestCommand("/tcreply " + messageId + " "))
                                .withHoverEvent(new HoverEvent.ShowText(Component.literal("Ответить на сообщение"))));

                line.append(delBtn).append(Component.literal(" ")).append(replyBtn).append(Component.literal(" "));
            }

            line.append(Component.literal("[TW] ").withStyle(ChatFormatting.LIGHT_PURPLE));

            if (isMod) {
                line.append(Component.literal("[M] ").withStyle(ChatFormatting.GREEN));
            }

            Style authorStyle = Style.EMPTY.withColor(ChatFormatting.AQUA);
            if (colorHex != null && colorHex.startsWith("#") && colorHex.length() == 7) {
                try {
                    int rgb = Integer.parseInt(colorHex.substring(1), 16);
                    authorStyle = Style.EMPTY.withColor(TextColor.fromRgb(rgb));
                } catch (NumberFormatException ignored) {
                }
            }

            line.append(Component.literal(author).setStyle(authorStyle));
            if (replyTo != null && !replyTo.isEmpty()) {
                line.append(Component.literal(" → " + replyTo).withStyle(ChatFormatting.GRAY));
            }
            line.append(Component.literal(": ").setStyle(authorStyle))
                    .append(Component.literal(text).withStyle(ChatFormatting.WHITE));

            mc.player.sendSystemMessage(line);
        });
    }
}