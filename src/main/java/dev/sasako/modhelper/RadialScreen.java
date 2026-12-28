package dev.sasako.modhelper;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** Колесо: выбор сектором, закрывается той же клавишей */
public class RadialScreen extends Screen {
    private final ModHelper mod;
    private final Config config;
    final String nick;
    private final long openedAt = System.currentTimeMillis();
    private final List<Wheel.Entry> items = new ArrayList<>();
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
        for (Wheel.Entry e : Wheel.all(mod, config, nick)) {
            if (!config.hidden.contains(e.id())) items.add(e);
        }
    }

    private double progress() {
        return Math.min(1.0, (System.currentTimeMillis() - openedAt) / 260.0);
    }

    private int[] position(int n) {
        double t = progress(), u = t - 1;
        double ease = 1 + 2.7 * u * u * u + 1.7 * u * u;
        double radius = Math.min(config.wheelRadius, height / 2 - config.buttonSize - 2) * ease;
        double angle = 2 * Math.PI * n / items.size() - Math.PI / 2 - (1 - t) * 1.2;
        return new int[]{width / 2 + (int) (Math.cos(angle) * radius), height / 2 + (int) (Math.sin(angle) * radius)};
    }

    private int at(double x, double y) {
        double dx = x - width / 2.0, dy = y - height / 2.0;
        if (items.isEmpty() || Math.hypot(dx, dy) < 22) return -1;
        double turn = (Math.atan2(dy, dx) + Math.PI / 2) / (2 * Math.PI);
        return Math.floorMod((int) Math.round(turn * items.size()), items.size());
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        int color = Theme.color(config);
        long now = System.currentTimeMillis();
        int under = at(mouseX, mouseY);
        if (under != hovered) {
            hovered = under;
            hoveredAt = now;
        }
        for (int n = 0; n < items.size(); n++) {
            int[] p = position(n);
            boolean on = n == hovered;
            int r = config.buttonSize + (on ? 2 : 0);
            Theme.circle(g, p[0], p[1], r, color);
            Theme.circle(g, p[0], p[1], r - 2, on ? color : 0xE0181822);
            g.drawCenteredString(font, items.get(n).label(), p[0], p[1] - 4, 0xFFFFFFFF);
        }
        g.drawCenteredString(font, nick == null ? "нет игрока" : nick, width / 2, height / 2 + 8,
                nick == null ? 0xFFAAAAAA : color);

        if (hovered >= 0 && config.hoverTimer && progress() >= 1) {
            double done = Math.min(1.0, (now - hoveredAt) / (double) config.hoverMs);
            int[] p = position(hovered);
            for (int k = 0; k < done * 40; k++) {
                double a = 2 * Math.PI * k / 40 - Math.PI / 2;
                int x = p[0] + (int) Math.round(Math.cos(a) * (config.buttonSize + 4));
                int y = p[1] + (int) Math.round(Math.sin(a) * (config.buttonSize + 4));
                g.fill(x - 1, y - 1, x + 1, y + 1, 0xFFFFFFFF);
            }
            if (done >= 1) activate(hovered);
        }
    }

    private void activate(int n) {
        hoveredAt = Long.MAX_VALUE;
        items.get(n).run().run();
        if (minecraft.screen == this) onClose();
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
            if (released) onClose();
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
