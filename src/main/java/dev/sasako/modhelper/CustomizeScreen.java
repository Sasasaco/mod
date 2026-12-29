package dev.sasako.modhelper;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.Supplier;

/** Настройки колеса и чибика */
public class CustomizeScreen extends Screen {
    private final ModHelper mod;
    private final Config config;

    public CustomizeScreen(ModHelper mod, Config config) {
        super(Component.literal("Колесо, чат и чибики"));
        this.mod = mod;
        this.config = config;
    }

    @Override
    protected void init() {
        int left = width / 2 - 155, y = Math.max(4, height / 2 - 70);
        addRenderableWidget(Button.builder(Component.literal("Редактор колеса: порядок, размер, свои кнопки"),
                b -> Minecraft.getInstance().setScreen(new WheelEditScreen(mod, config))).bounds(left, y, 310, 20).build());
        option(left, y + 26, () -> "Цвет: " + Theme.NAMES[Math.floorMod(config.wheelColor, Theme.NAMES.length)],
                () -> config.wheelColor = (config.wheelColor + 1) % Theme.NAMES.length);
        option(left + 156, y + 26, () -> "Таймер наведения: " + (config.hoverTimer ? "да" : "нет"),
                () -> config.hoverTimer = !config.hoverTimer);
        option(left, y + 48, () -> "Держать: " + config.hoverMs / 1000.0 + " сек",
                () -> config.hoverMs = config.hoverMs >= 1500 ? 400 : config.hoverMs + 100);
        option(left + 156, y + 48, () -> "Чибик: " + (config.chibi ? "есть" : "нет"),
                () -> config.chibi = !config.chibi);
        option(left, y + 70, () -> "Размер чибика: " + config.chibiSize,
                () -> config.chibiSize = config.chibiSize % 4 + 1);
        addRenderableWidget(Button.builder(Component.literal("Гардероб и друзья..."),
                b -> Minecraft.getInstance().setScreen(new BuddiesScreen(mod, config))).bounds(left + 156, y + 70, 154, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Кнопки чата..."),
                b -> Minecraft.getInstance().setScreen(new ChatEditScreen(mod, config))).bounds(left, y + 100, 154, 20).build());
        option(left + 156, y + 100, () -> "Готово", this::onClose);
    }

    private void option(int x, int y, Supplier<String> label, Runnable change) {
        addRenderableWidget(Button.builder(Component.literal(label.get()), b -> {
            change.run();
            config.save();
            b.setMessage(Component.literal(label.get()));
        }).bounds(x, y, 154, 20).build());
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
