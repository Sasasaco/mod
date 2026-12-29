package dev.sasako.modhelper;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.List;

/** Свои цветные уведомления: место и ширина настраиваются мышкой */
public final class Popups {
    private record Popup(String title, String text, long until) {}
    private static final List<Popup> LIST = new ArrayList<>();

    static void add(Config config, String title, String text) {
        if (!config.popups) return;
        if (LIST.size() >= 4) LIST.remove(0);
        LIST.add(new Popup(title, text, System.currentTimeMillis() + config.popupSeconds * 1000L));
    }

    static void draw(GuiGraphics g, Config config) {
        LIST.removeIf(p -> p.until() < System.currentTimeMillis());
        var window = Minecraft.getInstance().getWindow();
        int x = (int) (config.popupFx * (window.getGuiScaledWidth() - config.popupWidth));
        int y = (int) (config.popupFy * (window.getGuiScaledHeight() - 28));
        int step = config.popupFy > 0.5 ? -32 : 32; // внизу экрана растут вверх
        for (Popup p : LIST) {
            box(g, config, x, y, p.title(), p.text());
            y += step;
        }
    }

    static void box(GuiGraphics g, Config config, int x, int y, String title, String text) {
        var font = Minecraft.getInstance().font;
        int w = config.popupWidth, color = Theme.COLORS[Math.floorMod(config.popupColor, Theme.COLORS.length)];
        g.fill(x, y, x + w, y + 28, 0xE0181822);
        g.fill(x, y, x + 3, y + 28, color);
        g.drawString(font, font.plainSubstrByWidth(title, w - 10), x + 8, y + 4, color);
        g.drawString(font, font.plainSubstrByWidth(text, w - 10), x + 8, y + 16, 0xFFFFFFFF);
    }
}
