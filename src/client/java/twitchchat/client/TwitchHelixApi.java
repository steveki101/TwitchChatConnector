package twitchchat.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.concurrent.CompletableFuture;

public class TwitchHelixApi {
    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final TwitchConfig config;

    private String broadcasterId;
    private String moderatorId;

    public TwitchHelixApi(TwitchConfig config) {
        this.config = config;
    }

    // Вызывается при старте чата, чтобы получить ID канала и твой ID
    public CompletableFuture<Boolean> initIds() {
        return getUserId(config.channel).thenCombine(getUserId(config.username), (bId, mId) -> {
            this.broadcasterId = bId;
            this.moderatorId = mId;
            return bId != null && mId != null;
        });
    }

    public CompletableFuture<String> getUserId(String login) {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("https://api.twitch.tv/helix/users?login=" + login.toLowerCase()))
                .header("Authorization", "Bearer " + config.getCleanToken())
                .header("Client-Id", config.clientId)
                .GET()
                .build();

        return httpClient.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                .thenApply(res -> {
                    if (res.statusCode() == 200) {
                        JsonObject json = JsonParser.parseString(res.body()).getAsJsonObject();
                        JsonArray data = json.getAsJsonArray("data");
                        if (!data.isEmpty()) {
                            return data.get(0).getAsJsonObject().get("id").getAsString();
                        }
                    }
                    return null;
                });
    }

    public void deleteMessage(String messageId) {
        if (broadcasterId == null || moderatorId == null) return;

        String url = String.format(
                "https://api.twitch.tv/helix/moderation/chat?broadcaster_id=%s&moderator_id=%s&message_id=%s",
                broadcasterId, moderatorId, messageId
        );

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .header("Authorization", "Bearer " + config.getCleanToken())
                .header("Client-Id", config.clientId)
                .DELETE()
                .build();

        httpClient.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                .thenAccept(res -> {
                    if (res.statusCode() == 204) {
                        TwitchChatMod.printSystemMessage("Сообщение удалено.");
                    } else {
                        TwitchChatMod.printSystemMessage("Ошибка удаления (" + res.statusCode() + ")");
                    }
                });
    }

    public void timeoutUser(String targetLogin, int durationSeconds, String reason) {
        if (broadcasterId == null || moderatorId == null) return;

        getUserId(targetLogin).thenAccept(targetId -> {
            if (targetId == null) {
                TwitchChatMod.printSystemMessage("Пользователь " + targetLogin + " не найден.");
                return;
            }

            String url = String.format(
                    "https://api.twitch.tv/helix/moderation/bans?broadcaster_id=%s&moderator_id=%s",
                    broadcasterId, moderatorId
            );

            JsonObject dataObj = new JsonObject();
            dataObj.addProperty("user_id", targetId);
            dataObj.addProperty("duration", durationSeconds);
            if (reason != null && !reason.isEmpty()) {
                dataObj.addProperty("reason", reason);
            }
            JsonObject body = new JsonObject();
            body.add("data", dataObj);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("Authorization", "Bearer " + config.getCleanToken())
                    .header("Client-Id", config.clientId)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
                    .build();

            httpClient.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                    .thenAccept(res -> {
                        if (res.statusCode() == 200) {
                            TwitchChatMod.printSystemMessage(targetLogin + " получил таймаут на " + durationSeconds + " сек.");
                        } else {
                            TwitchChatMod.printSystemMessage("Ошибка таймаута (" + res.statusCode() + ")");
                        }
                    });
        });
    }
}
