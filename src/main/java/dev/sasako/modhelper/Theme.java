package dev.sasako.modhelper;

import net.minecraft.client.gui.GuiGraphics;

/** Цвета колеса и меню */
public final class Theme {
    static final String[] NAMES = {"Фиолетовый", "Розовый", "Голубой", "Зелёный", "Оранжевый", "Красный"};
    private static final int[] COLORS = {0xFF8B5CF6, 0xFFEC4899, 0xFF0EA5E9, 0xFF22C55E, 0xFFF97316, 0xFFEF4444};

    static int color(Config config) {
        return COLORS[Math.floorMod(config.wheelColor, COLORS.length)];
    }

    static void circle(GuiGraphics g, int x, int y, int r, int color) {
        for (int dy = -r; dy < r; dy++) {
            int w = (int) Math.sqrt(r * r - (dy + 0.5) * (dy + 0.5));
            g.fill(x - w, y + dy, x + w, y + dy + 1, color);
        }
    }
}
