package twitchchat.client;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public class TwitchChatLogScreen extends Screen {
    private static final int LINE_HEIGHT = 12;
    private static final DateTimeFormatter FILE_TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");

    private final List<String> lines;
    private int scrollOffset = 0;
    private int visibleLines = 1;
    private final List<StringWidget> lineWidgets = new ArrayList<>();
    private StringWidget statusWidget;

    public TwitchChatLogScreen(List<String> history) {
        super(Component.literal("Лог чата Twitch (" + history.size() + " сообщ.)"));
        this.lines = new ArrayList<>(history);
    }

    @Override
    protected void init() {
        int topY = 28;
        int bottomY = this.height - 34;
        this.visibleLines = Math.max(1, (bottomY - topY) / LINE_HEIGHT);

        // При открытии прокручиваем в самый низ к свежим сообщениям
        int maxScroll = Math.max(0, lines.size() - visibleLines);
        if (scrollOffset > maxScroll) {
            scrollOffset = maxScroll;
        } else if (scrollOffset == 0 && maxScroll > 0) {
            scrollOffset = maxScroll;
        }

        // Заголовок
        this.addRenderableOnly(new StringWidget(
                12, 10, this.width - 24, 12,
                this.title, this.font
        ));

        // Виджеты под строки чата
        lineWidgets.clear();
        for (int i = 0; i < visibleLines; i++) {
            StringWidget w = new StringWidget(12, topY + i * LINE_HEIGHT, this.width - 24, 10, Component.empty(), this.font);
            lineWidgets.add(w);
            this.addRenderableOnly(w);
        }

        // Кнопки управления внизу
        int btnY = this.height - 26;
        this.addRenderableWidget(Button.builder(Component.literal("Export"), btn -> exportToFile())
                .bounds(12, btnY, 80, 20)
                .build());

        this.addRenderableWidget(Button.builder(Component.literal("↑"), btn -> scroll(-5))
                .bounds(98, btnY, 24, 20)
                .build());

        this.addRenderableWidget(Button.builder(Component.literal("↓"), btn -> scroll(5))
                .bounds(126, btnY, 24, 20)
                .build());

        this.addRenderableWidget(Button.builder(Component.literal("Закрыть"), btn -> this.onClose())
                .bounds(this.width - 92, btnY, 80, 20)
                .build());

        statusWidget = new StringWidget(160, btnY + 6, Math.max(50, this.width - 260), 10, Component.empty(), this.font);
        this.addRenderableOnly(statusWidget);

        refreshLines();
    }

    private void scroll(int delta) {
        int maxScroll = Math.max(0, lines.size() - visibleLines);
        scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset + delta));
        refreshLines();
    }

    private void refreshLines() {
        for (int i = 0; i < visibleLines; i++) {
            int idx = scrollOffset + i;
            if (idx >= 0 && idx < lines.size()) {
                lineWidgets.get(i).setMessage(Component.literal(lines.get(idx)));
            } else {
                lineWidgets.get(i).setMessage(Component.empty());
            }
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        // scrollY > 0 — прокрутка вверх, < 0 — вниз
        scroll(scrollY > 0 ? -3 : 3);
        return true;
    }

    private void exportToFile() {
        try {
            Path logDir = FabricLoader.getInstance().getGameDir().resolve("twitch_logs");
            Files.createDirectories(logDir);
            String fileName = "twitch_log_" + LocalDateTime.now().format(FILE_TIME_FMT) + ".txt";
            Path outFile = logDir.resolve(fileName);

            Files.write(outFile, lines, StandardCharsets.UTF_8);
            statusWidget.setMessage(Component.literal("Сохранено: twitch_logs/" + fileName));
            TwitchChatMod.printSystemMessage("Лог экспортирован: " + outFile.toAbsolutePath());
        } catch (IOException e) {
            e.printStackTrace();
            statusWidget.setMessage(Component.literal("Ошибка экспорта!"));
        }
    }
}