package twitchchat.client;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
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

    private final List<String> allLines;
    private List<String> filteredLines;
    private String searchQuery = "";
    private int scrollOffset = 0;
    private int visibleLines = 1;
    private boolean initialized = false;

    private final List<StringWidget> lineWidgets = new ArrayList<>();
    private StringWidget titleWidget;
    private StringWidget statusWidget;
    private EditBox searchBox;

    public TwitchChatLogScreen(List<String> history) {
        super(Component.literal("Лог чата Twitch (" + history.size() + " сообщ.)"));
        this.allLines = new ArrayList<>(history);
        this.filteredLines = new ArrayList<>(history);
    }

    @Override
    protected void init() {
        int topY = 28;
        int bottomY = this.height - 34;
        this.visibleLines = Math.max(1, (bottomY - topY) / LINE_HEIGHT);

        applyFilter();

        // При первом открытии прокручиваем в самый низ к свежим сообщениям
        int maxScroll = Math.max(0, filteredLines.size() - visibleLines);
        if (!initialized) {
            scrollOffset = maxScroll;
            initialized = true;
        } else if (scrollOffset > maxScroll) {
            scrollOffset = maxScroll;
        }

        // Заголовок и статус экспорта в верхней строке
        int headerHalfWidth = Math.max(80, (this.width - 24) / 2);
        titleWidget = new StringWidget(
                12, 10, headerHalfWidth, 12,
                buildTitle(), this.font
        );
        this.addRenderableOnly(titleWidget);

        statusWidget = new StringWidget(
                12 + headerHalfWidth, 10, Math.max(80, this.width - 24 - headerHalfWidth), 12,
                Component.empty(), this.font
        );
        this.addRenderableOnly(statusWidget);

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

        // Поле поиска между кнопкой ↓ (заканчивается на 150) и кнопкой Закрыть (начинается на width - 92)
        int searchX = 158;
        int searchWidth = Math.max(60, (this.width - 100) - searchX);
        searchBox = new EditBox(this.font, searchX, btnY, searchWidth, 20, Component.literal("Поиск"));
        searchBox.setHint(Component.literal("Поиск..."));
        searchBox.setValue(searchQuery);
        searchBox.setResponder(query -> {
            this.searchQuery = query;
            applyFilter();
            this.scrollOffset = Math.max(0, filteredLines.size() - visibleLines);
            if (titleWidget != null) {
                titleWidget.setMessage(buildTitle());
            }
            refreshLines();
        });
        this.addRenderableWidget(searchBox);

        this.addRenderableWidget(Button.builder(Component.literal("Закрыть"), btn -> this.onClose())
                .bounds(this.width - 92, btnY, 80, 20)
                .build());

        refreshLines();
    }

    private void applyFilter() {
        if (searchQuery == null || searchQuery.trim().isEmpty()) {
            filteredLines = new ArrayList<>(allLines);
            return;
        }
        String q = searchQuery.trim().toLowerCase();
        filteredLines = new ArrayList<>();
        for (String line : allLines) {
            if (line.toLowerCase().contains(q)) {
                filteredLines.add(line);
            }
        }
    }

    private Component buildTitle() {
        if (searchQuery == null || searchQuery.trim().isEmpty()) {
            return Component.literal("Лог чата Twitch (" + allLines.size() + " сообщ.)");
        }
        return Component.literal("Лог чата Twitch (" + filteredLines.size() + " / " + allLines.size() + " сообщ.)");
    }

    private void scroll(int delta) {
        int maxScroll = Math.max(0, filteredLines.size() - visibleLines);
        scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset + delta));
        refreshLines();
    }

    private void refreshLines() {
        for (int i = 0; i < visibleLines; i++) {
            int idx = scrollOffset + i;
            if (idx >= 0 && idx < filteredLines.size()) {
                lineWidgets.get(i).setMessage(Component.literal(filteredLines.get(idx)));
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

            Files.write(outFile, allLines, StandardCharsets.UTF_8);
            statusWidget.setMessage(Component.literal("Сохранено: " + fileName));
            TwitchChatMod.printSystemMessage("Лог экспортирован: " + outFile.toAbsolutePath());
        } catch (IOException e) {
            e.printStackTrace();
            statusWidget.setMessage(Component.literal("Ошибка экспорта!"));
        }
    }
}