package dev.sasako.modhelper;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.Supplier;

/** Настройки колеса и человечка */
public class CustomizeScreen extends Screen {
    private final Config config;

    public CustomizeScreen(Config config) {
        super(Component.literal("Колесо и чибик"));
        this.config = config;
    }

    @Override
    protected void init() {
        int left = width / 2 - 155, y = Math.max(4, height / 2 - 108);
        option(left, y, () -> "Цвет: " + Theme.NAMES[Math.floorMod(config.wheelColor, Theme.NAMES.length)],
                () -> config.wheelColor = (config.wheelColor + 1) % Theme.NAMES.length);
        option(left + 156, y, () -> "Размер колеса: " + config.wheelRadius,
                () -> config.wheelRadius = config.wheelRadius >= 110 ? 80 : config.wheelRadius + 10);
        option(left, y + 22, () -> "Выбор наведением: " + (config.hoverSelect ? "да" : "нет"),
                () -> config.hoverSelect = !config.hoverSelect);
        option(left + 156, y + 22, () -> "Держать: " + config.hoverMs / 1000.0 + " сек",
                () -> config.hoverMs = config.hoverMs >= 1500 ? 400 : config.hoverMs + 100);
        option(left, y + 44, () -> "Чибик: " + (config.chibi ? "есть" : "нет"), () -> config.chibi = !config.chibi);
        option(left + 156, y + 44, () -> "Размер чибика: " + config.chibiSize,
                () -> config.chibiSize = config.chibiSize % 4 + 1);
        option(left, y + 66, () -> "Наряд: " + Chibi.HATS[Math.floorMod(config.chibiHat, Chibi.HATS.length)],
                () -> config.chibiHat = (config.chibiHat + 1) % Chibi.HATS.length);

        // какие кнопки показывать в колесе
        for (int i = 0; i < RadialScreen.LABELS.length - 1; i++) {
            String id = ModHelper.IDS[i], label = RadialScreen.LABELS[i];
            option(left + (i % 2) * 156, y + 92 + (i / 2) * 22,
                    () -> label + (config.hidden.contains(id) ? ": скрыто" : ": в колесе"),
                    () -> {
                        if (!config.hidden.remove(id)) config.hidden.add(id);
                    });
        }
        option(left + 156, y + 66, () -> "Готово", this::onClose);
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
