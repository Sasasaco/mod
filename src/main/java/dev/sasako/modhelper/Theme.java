package dev.sasako.modhelper;

/** Цвета колеса и меню */
public final class Theme {
    static final String[] NAMES = {"Фиолетовый", "Розовый", "Голубой", "Зелёный", "Оранжевый", "Красный"};
    private static final int[] COLORS = {0xFF8B5CF6, 0xFFEC4899, 0xFF0EA5E9, 0xFF22C55E, 0xFFF97316, 0xFFEF4444};

    static int color(Config config) {
        return COLORS[Math.floorMod(config.wheelColor, COLORS.length)];
    }
}
