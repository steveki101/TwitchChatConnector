package twitchchat.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class TwitchConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH = FabricLoader.getInstance().getConfigDir().resolve("twitchchatconnector.json");

    public String channel = "panelmoon";
    public String username = "";
    public String oauthToken = "";
    public String clientId = "";

    public static TwitchConfig load() {
        try {
            if (Files.exists(CONFIG_PATH)) {
                String json = Files.readString(CONFIG_PATH);
                TwitchConfig loaded = GSON.fromJson(json, TwitchConfig.class);
                return loaded != null ? loaded : new TwitchConfig();
            } else {
                TwitchConfig defaultConfig = new TwitchConfig();
                Files.writeString(CONFIG_PATH, GSON.toJson(defaultConfig));
                return defaultConfig;
            }
        } catch (IOException e) {
            e.printStackTrace();
            return new TwitchConfig();
        }
    }

    public boolean isAnonymous() {
        return oauthToken == null || oauthToken.trim().isEmpty()
                || username == null || username.trim().isEmpty();
    }

    public String getCleanToken() {
        if (oauthToken == null) return "";
        return oauthToken.startsWith("oauth:") ? oauthToken.substring(6) : oauthToken;
    }

    public String getIrcToken() {
        if (oauthToken == null) return "";
        return oauthToken.startsWith("oauth:") ? oauthToken : "oauth:" + oauthToken;
    }

    public void save() {
        try {
            Files.writeString(CONFIG_PATH, GSON.toJson(this));
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}
