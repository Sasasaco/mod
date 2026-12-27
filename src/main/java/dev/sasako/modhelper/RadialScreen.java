package dev.sasako.modhelper;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** Колесо: клик или наведение с задержкой, закрывается той же клавишей */
public class RadialScreen extends Screen {
    static final String[] LABELS = {"Закреп", "Ваниш", "Кик", "Мут", "Варн", "Бан", "Флай", "Гайд"};
    static final String[] IDS = {"pin", "vanish", "kick", "tempmute", "tempwarn", "ban", "fly", "guide"};
    private static final int R = 21;
    private final ModHelper mod;
    private final Config config;
    final String nick;
    private final long openedAt = System.currentTimeMillis();
    private final List<Integer> items = new ArrayList<>();
    private int hovered = -1;
    private long hoveredAt;
    private boolean released;

    public RadialScreen(ModHelper mod, Config config, String nick) {
        super(Component.literal("Колесо"));
        this.mod = mod;
        this.config = config;
        this.nick = nick;
    }

    @Override
    protected void init() {
        items.clear();
        for (int i = 0; i < LABELS.length; i++) {
            if (!config.hidden.contains(IDS[i])) items.add(i);
        }
    }

    private double progress() {
        return Math.min(1.0, (System.currentTimeMillis() - openedAt) / 260.0);
    }

    private int[] position(int n) {
        double t = progress(), u = t - 1;
        double ease = 1 + 2.7 * u * u * u + 1.7 * u * u;
        double radius = Math.min(config.wheelRadius, height / 2 - R - 2) * ease;
        double angle = 2 * Math.PI * n / items.size() - Math.PI / 2 - (1 - t) * 1.2;
        return new int[]{width / 2 + (int) (Math.cos(angle) * radius), height / 2 + (int) (Math.sin(angle) * radius)};
    }

    /** Сектор экрана: достаточно увести мышь в сторону кнопки */
    private int at(double x, double y) {
        double dx = x - width / 2.0, dy = y - height / 2.0;
        if (items.isEmpty() || Math.hypot(dx, dy) < 22) return -1; // середина = ничего
        double turn = (Math.atan2(dy, dx) + Math.PI / 2) / (2 * Math.PI);
        return Math.floorMod((int) Math.round(turn * items.size()), items.size());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        int color = Theme.color(config);
        long now = System.currentTimeMillis();
        int now_hovered = at(mouseX, mouseY);
        if (now_hovered != hovered) {
            hovered = now_hovered;
            hoveredAt = now;
        }
        int cx = width / 2, cy = height / 2;
        for (int n = 0; n < items.size(); n++) {
            int[] p = position(n);
            boolean on = n == hovered;
            int r = on ? R + 2 : R;
            circle(g, p[0], p[1], r, color);
            circle(g, p[0], p[1], r - 2, on ? color : 0xE0181822);
            g.centeredText(font, LABELS[items.get(n)], p[0], p[1] - 4, 0xFFFFFFFF);
        }
        g.centeredText(font, nick == null ? "нет игрока" : nick, cx, cy + 8, nick == null ? 0xFFAAAAAA : color);

        if (hovered >= 0 && config.hoverTimer && progress() >= 1) {
            double done = Math.min(1.0, (now - hoveredAt) / (double) config.hoverMs);
            int[] p = position(hovered);
            for (int k = 0; k < done * 40; k++) {
                double a = 2 * Math.PI * k / 40 - Math.PI / 2;
                int x = p[0] + (int) Math.round(Math.cos(a) * (R + 4));
                int y = p[1] + (int) Math.round(Math.sin(a) * (R + 4));
                g.fill(x - 1, y - 1, x + 1, y + 1, 0xFFFFFFFF);
            }
            if (done >= 1) activate(hovered);
        }
    }

    private static void circle(GuiGraphicsExtractor g, int x, int y, int r, int color) {
        for (int dy = -r; dy < r; dy++) {
            int w = (int) Math.sqrt(r * r - (dy + 0.5) * (dy + 0.5));
            g.fill(x - w, y + dy, x + w, y + dy + 1, color);
        }
    }

    private void activate(int n) {
        hoveredAt = Long.MAX_VALUE; // не срабатывать повторно
        mod.action(IDS[items.get(n)]).run();
        if (minecraft.gui.screen() == this) onClose();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        if (mod.menuKey.matchesMouse(event)) {
            onClose();
            return true;
        }
        int n = at(event.x(), event.y());
        if (n >= 0) activate(n);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (mod.menuKey.matches(event)) {
            if (released) onClose(); // пока клавишу не отпустили, повторы игнорируем
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        if (mod.menuKey.matches(event)) released = true;
        return super.keyReleased(event);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
