package dev.sasako.modhelper;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Свои слова для уведомлений. Стандартные остаются всегда */
public class WordsScreen extends Screen {
    private final ModHelper mod;
    private final Config config;

    public WordsScreen(ModHelper mod, Config config) {
        super(Component.literal("Мои слова"));
        this.mod = mod;
        this.config = config;
    }

    @Override
    protected void init() {
        int x = width / 2 - 155, y = Math.max(8, height / 2 - 100);
        EditBox word = new EditBox(font, x, y, 154, 20, Component.literal("Слово"));
        word.setHint(Component.literal("Слово, например читер"));
        EditBox title = new EditBox(font, x + 156, y, 154, 20, Component.literal("Заголовок"));
        title.setHint(Component.literal("Заголовок окошка"));
        addRenderableWidget(word);
        addRenderableWidget(title);
        addRenderableWidget(Button.builder(Component.literal("Добавить"), b -> {
            if (word.getValue().isBlank() || config.extra.size() >= 10) return;
            String head = title.getValue().isBlank() ? "Упоминание" : title.getValue().trim();
            config.extra.add(new Config.Extra(word.getValue().trim(), head));
            config.save();
            rebuildWidgets();
        }).bounds(x, y + 24, 310, 20).build());

        for (int i = 0; i < config.extra.size(); i++) {
            Config.Extra e = config.extra.get(i);
            addRenderableWidget(Button.builder(Component.literal("✖ " + e.word() + " → " + e.title()), b -> {
                config.extra.remove(e);
                config.save();
                rebuildWidgets();
            }).bounds(x + (i % 2) * 156, y + 50 + (i / 2) * 22, 154, 20).build());
        }
        addRenderableWidget(Button.builder(Component.literal("Назад"),
                b -> Minecraft.getInstance().setScreen(new NotifyScreen(mod, config))).bounds(x + 78, y + 162, 154, 20).build());
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
