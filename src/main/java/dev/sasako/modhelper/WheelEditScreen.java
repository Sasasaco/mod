package dev.sasako.modhelper;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Редактор колеса: перетащи кнопку на другую, чтобы поменять местами */
public class WheelEditScreen extends Screen {
    private final ModHelper mod;
    private final Config config;
    private List<Wheel.Entry> items = new ArrayList<>();
    private int selected;

    public WheelEditScreen(ModHelper mod, Config config) {
        super(Component.literal("Редактор колеса"));
        this.mod = mod;
        this.config = config;
    }

    @Override
    protected void init() {
        items = Wheel.all(mod, config, null);
        selected = Math.max(0, Math.min(selected, items.size() - 1));
        int x = width / 2 - 154, y = height - 46;
        button(x, y, 50, "◀ Сдвиг", () -> swap(selected, Math.floorMod(selected - 1, items.size())));
        button(x + 52, y, 50, "Сдвиг ▶", () -> swap(selected, Math.floorMod(selected + 1, items.size())));
        button(x + 104, y, 100, "Скрыть/показать", () -> {
            String id = items.get(selected).id();
            if (!config.hidden.remove(id)) config.hidden.add(id);
        });
        button(x + 206, y, 50, "+ Своя", () -> Minecraft.getInstance().setScreen(new CustomButtonScreen(mod, config)));
        button(x + 258, y, 50, "Удалить", () -> config.custom.removeIf(c -> c.id().equals(items.get(selected).id())));

        button(x, y + 22, 50, "Круг -", () -> config.wheelRadius = Math.max(50, config.wheelRadius - 5));
        button(x + 52, y + 22, 50, "Круг +", () -> config.wheelRadius = Math.min(140, config.wheelRadius + 5));
        button(x + 104, y + 22, 50, "Кнопки -", () -> config.buttonSize = Math.max(14, config.buttonSize - 1));
        button(x + 156, y + 22, 50, "Кнопки +", () -> config.buttonSize = Math.min(32, config.buttonSize + 1));
        button(x + 208, y + 22, 100, "Готово", this::onClose);
    }

    private void button(int x, int y, int w, String label, Runnable run) {
        addRenderableWidget(Button.builder(Component.literal(label), b -> {
            run.run();
            config.save();
            items = Wheel.all(mod, config, null);
            selected = Math.max(0, Math.min(selected, items.size() - 1));
        }).bounds(x, y, w, 20).build());
    }

    private void swap(int a, int b) {
        List<String> order = new ArrayList<>();
        for (Wheel.Entry e : items) order.add(e.id());
        Collections.swap(order, a, b);
        config.order = order;
        selected = b;
        config.save();
        items = Wheel.all(mod, config, null);
    }

    private int[] position(int n) {
        int cy = (height - 50) / 2;
        double radius = Math.min(config.wheelRadius, cy - config.buttonSize - 2);
        double angle = 2 * Math.PI * n / items.size() - Math.PI / 2;
        return new int[]{width / 2 + (int) (Math.cos(angle) * radius), cy + (int) (Math.sin(angle) * radius)};
    }

    private int at(double x, double y) {
        for (int n = 0; n < items.size(); n++) {
            int[] p = position(n);
            if (Math.hypot(x - p[0], y - p[1]) <= config.buttonSize) return n;
        }
        return -1;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        int n = at(event.x(), event.y());
        if (n >= 0) {
            selected = n;
            return true;
        }
        return super.mouseClicked(event, doubled);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        int n = at(event.x(), event.y());
        if (n >= 0 && n != selected) {
            swap(selected, n);
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);
        int color = Theme.color(config);
        for (int n = 0; n < items.size(); n++) {
            int[] p = position(n);
            boolean hidden = config.hidden.contains(items.get(n).id());
            Theme.circle(g, p[0], p[1], config.buttonSize, n == selected ? 0xFFFFFFFF : color);
            Theme.circle(g, p[0], p[1], config.buttonSize - 2, hidden ? 0xFF555555 : 0xFF181822);
            g.drawCenteredString(font, items.get(n).label(), p[0], p[1] - 4, hidden ? 0xFF999999 : 0xFFFFFFFF);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
