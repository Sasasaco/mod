package dev.sasako.modhelper;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.Supplier;

/** Настройки уведомлений */
public class NotifyScreen extends Screen {
    private final ModHelper mod;
    private final Config config;

    public NotifyScreen(ModHelper mod, Config config) {
        super(Component.literal("Уведомления"));
        this.mod = mod;
        this.config = config;
    }

    @Override
    protected void init() {
        int x = width / 2 - 155, y = Math.max(40, height / 2 - 60);
        option(x, y, () -> "Окошки: " + (config.popups ? "включены" : "выключены"), () -> config.popups = !config.popups);
        option(x + 156, y, () -> "Цвет: " + Theme.NAMES[Math.floorMod(config.popupColor, Theme.NAMES.length)],
                () -> config.popupColor = (config.popupColor + 1) % Theme.NAMES.length);
        option(x, y + 22, () -> "Где: " + (config.popupLeft ? "слева" : "справа"), () -> config.popupLeft = !config.popupLeft);
        option(x + 156, y + 22, () -> "Висит: " + config.popupSeconds + " сек",
                () -> config.popupSeconds = config.popupSeconds >= 10 ? 2 : config.popupSeconds + 2);
        option(x, y + 44, () -> "Ники 1488/svo: " + (config.joinAlert ? "следить" : "нет"),
                () -> config.joinAlert = !config.joinAlert);
        option(x + 156, y + 44, () -> "Наказания в чате: " + (config.hidePunish ? "скрыты" : "видны"),
                () -> config.hidePunish = !config.hidePunish);
        option(x, y + 70, () -> "Проверить", () -> {
            Popups.add(config, "Проверка", "Так выглядит уведомление");
            mod.playDing(true);
        });
        addRenderableWidget(Button.builder(Component.literal("Мои слова..."),
                b -> Minecraft.getInstance().setScreen(new WordsScreen(mod, config))).bounds(x + 156, y + 70, 154, 20).build());
        option(x + 78, y + 96, () -> "Готово", this::onClose);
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
