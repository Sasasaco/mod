package dev.sasako.modhelper;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.function.Supplier;

/** Редактор уведомлений: образец на экране можно перетащить */
public class NotifyScreen extends Screen {
    private final ModHelper mod;
    private final Config config;
    private boolean dragging;

    public NotifyScreen(ModHelper mod, Config config) {
        super(Component.literal("Уведомления"));
        this.mod = mod;
        this.config = config;
    }

    @Override
    protected void init() {
        int x = width / 2 - 155, y = Math.max(34, height / 2 - 76);
        option(x, y, () -> "Окошки: " + onOff(config.popups), () -> config.popups = !config.popups);
        option(x + 156, y, () -> "Цвет: " + Theme.NAMES[Math.floorMod(config.popupColor, Theme.NAMES.length)],
                () -> config.popupColor = (config.popupColor + 1) % Theme.NAMES.length);
        option(x, y + 22, () -> "Ширина: " + config.popupWidth,
                () -> config.popupWidth = config.popupWidth >= 260 ? 140 : config.popupWidth + 20);
        option(x + 156, y + 22, () -> "Висит: " + config.popupSeconds + " сек",
                () -> config.popupSeconds = config.popupSeconds >= 10 ? 2 : config.popupSeconds + 2);
        option(x, y + 44, () -> "«Спек»: " + onOff(config.alertSpec), () -> config.alertSpec = !config.alertSpec);
        option(x + 156, y + 44, () -> "Ники и слова: " + onOff(config.alertWords), () -> config.alertWords = !config.alertWords);
        option(x, y + 66, () -> "Мои слова: " + onOff(config.alertExtra), () -> config.alertExtra = !config.alertExtra);
        option(x + 156, y + 66, () -> "Ники 1488/svo: " + onOff(config.joinAlert), () -> config.joinAlert = !config.joinAlert);
        option(x, y + 88, () -> "Наказания в чате: " + (config.hidePunish ? "скрыты" : "видны"),
                () -> config.hidePunish = !config.hidePunish);
        addRenderableWidget(Button.builder(Component.literal("Добавить свои слова..."),
                b -> Minecraft.getInstance().setScreen(new WordsScreen(mod, config))).bounds(x + 156, y + 88, 154, 20).build());
        option(x, y + 114, () -> "Проверить звук", () -> mod.playDing(true));
        option(x + 156, y + 114, () -> "Готово", this::onClose);
    }

    private static String onOff(boolean on) {
        return on ? "вкл" : "выкл";
    }

    private void option(int x, int y, Supplier<String> label, Runnable change) {
        addRenderableWidget(Button.builder(Component.literal(label.get()), b -> {
            change.run();
            config.save();
            b.setMessage(Component.literal(label.get()));
        }).bounds(x, y, 154, 20).build());
    }

    private int boxX() {
        return (int) (config.popupFx * (width - config.popupWidth));
    }

    private int boxY() {
        return (int) (config.popupFy * (height - 28));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        if (super.mouseClicked(event, doubled)) return true;
        if (event.x() >= boxX() && event.x() <= boxX() + config.popupWidth
                && event.y() >= boxY() && event.y() <= boxY() + 28) {
            dragging = true;
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (dragging) {
            dragging = false;
            config.save();
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);
        if (dragging) {
            config.popupFx = Math.max(0, Math.min(1, (mouseX - config.popupWidth / 2.0) / (width - config.popupWidth)));
            config.popupFy = Math.max(0, Math.min(1, (mouseY - 14.0) / (height - 28)));
        }
        Popups.box(g, config, boxX(), boxY(), "Упоминание", "Перетащи меня мышкой");
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
