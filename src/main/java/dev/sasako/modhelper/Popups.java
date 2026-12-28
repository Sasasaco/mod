package dev.sasako.modhelper;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.List;

/** Свои цветные уведомления в углу экрана */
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
        Minecraft client = Minecraft.getInstance();
        int x = config.popupLeft ? 4 : client.getWindow().getGuiScaledWidth() - 204;
        int y = 4;
        for (Popup p : LIST) {
            int color = Theme.COLORS[Math.floorMod(config.popupColor, Theme.COLORS.length)];
            g.fill(x, y, x + 200, y + 28, 0xE0181822);
            g.fill(x, y, x + 3, y + 28, color);
            g.drawString(client.font, client.font.plainSubstrByWidth(p.title(), 190), x + 8, y + 4, color);
            g.drawString(client.font, client.font.plainSubstrByWidth(p.text(), 190), x + 8, y + 16, 0xFFFFFFFF);
            y += 32;
        }
    }
}
