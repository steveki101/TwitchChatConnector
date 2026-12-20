package twitchchat.client;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public class TwitchChatMod implements ClientModInitializer {
    private TwitchConfig config;
    private TwitchHelixApi api;
    private TwitchIrcClient ircClient;

    @Override
    public void onInitializeClient() {
        config = TwitchConfig.load();
        api = new TwitchHelixApi(config);
        ircClient = new TwitchIrcClient(config, api);

        registerCommands();
    }

    private void registerCommands() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            // /tcstart — запуск чата
            dispatcher.register(ClientCommands.literal("tcstart")
                    .executes(ctx -> {
                        config = TwitchConfig.load();
                        ircClient.start();
                        return 1;
                    }));

            // /tcstop — остановка чата
            dispatcher.register(ClientCommands.literal("tcstop")
                    .executes(ctx -> {
                        ircClient.stop();
                        return 1;
                    }));

            // /tc <сообщение> — отправка сообщения в Twitch
            dispatcher.register(ClientCommands.literal("tc")
                    .then(ClientCommands.argument("message", StringArgumentType.greedyString())
                            .executes(ctx -> {
                                String msg = StringArgumentType.getString(ctx, "message");
                                ircClient.sendMessage(msg);
                                return 1;
                            })));

            // /tcreply <msgId> <сообщение> — ответ на конкретное сообщение (используется кнопкой [R])
            dispatcher.register(ClientCommands.literal("tcreply")
                    .then(ClientCommands.argument("msgId", StringArgumentType.word())
                            .then(ClientCommands.argument("message", StringArgumentType.greedyString())
                                    .executes(ctx -> {
                                        String id = StringArgumentType.getString(ctx, "msgId");
                                        String msg = StringArgumentType.getString(ctx, "message");
                                        ircClient.sendReply(id, msg);
                                        return 1;
                                    }))));

            // /tcdel <msgId> — удаление сообщения по ID (используется кнопкой [X])
            dispatcher.register(ClientCommands.literal("tcdel")
                    .then(ClientCommands.argument("msgId", StringArgumentType.word())
                            .executes(ctx -> {
                                String id = StringArgumentType.getString(ctx, "msgId");
                                api.deleteMessage(id);
                                return 1;
                            })));

            // /tctimeout <ник> <секунды> [причина] — таймаут пользователя
            dispatcher.register(ClientCommands.literal("tctimeout")
                    .then(ClientCommands.argument("user", StringArgumentType.word())
                            .then(ClientCommands.argument("seconds", IntegerArgumentType.integer(1))
                                    .executes(ctx -> {
                                        String user = StringArgumentType.getString(ctx, "user");
                                        int sec = IntegerArgumentType.getInteger(ctx, "seconds");
                                        api.timeoutUser(user, sec, "");
                                        return 1;
                                    })
                                    .then(ClientCommands.argument("reason", StringArgumentType.greedyString())
                                            .executes(ctx -> {
                                                String user = StringArgumentType.getString(ctx, "user");
                                                int sec = IntegerArgumentType.getInteger(ctx, "seconds");
                                                String reason = StringArgumentType.getString(ctx, "reason");
                                                api.timeoutUser(user, sec, reason);
                                                return 1;
                                            })))));


        // /tcconfig — открыть GUI настроек
        dispatcher.register(ClientCommands.literal("tcconfig")
                .executes(ctx -> {
                    Minecraft mc = Minecraft.getInstance();
                    // Открываем экран на следующем тике, чтобы чат успел закрыться сам
                    mc.execute(() -> mc.setScreenAndShow(new TwitchConfigScreen(config, () -> {
                        this.api = new TwitchHelixApi(config);
                        this.ircClient = new TwitchIrcClient(config, api);
                    })));
                    return 1;
                }));

            // /tclog — открыть историю чата с кнопкой Export
            dispatcher.register(ClientCommands.literal("tclog")
                    .executes(ctx -> {
                        Minecraft mc = Minecraft.getInstance();
                        mc.execute(() -> mc.setScreenAndShow(new TwitchChatLogScreen(ircClient.getChatHistory())));
                        return 1;
                    }));
        });
    }



    public static void printSystemMessage(String message) {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            if (mc.player != null) {
                mc.player.sendSystemMessage(
                        Component.literal("[TwitchMod] ").withStyle(ChatFormatting.GOLD)
                                .append(Component.literal(message).withStyle(ChatFormatting.GRAY))
                );
            }
        });
    }}