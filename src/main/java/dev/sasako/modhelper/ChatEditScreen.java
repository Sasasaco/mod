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

/** Редактор кнопок чата: внизу нарисовано, как они будут выглядеть */
public class ChatEditScreen extends Screen {
    private final ModHelper mod;
    private final Config config;
    private int selected;

    public ChatEditScreen(ModHelper mod, Config config) {
        super(Component.literal("Кнопки чата"));
        this.mod = mod;
        this.config = config;
    }

    @Override
    protected void init() {
        int x = width / 2 - 155, y = height / 2 - 40;
        button(x, y, "◀ Сдвинуть", () -> move(-1));
        button(x + 156, y, "Сдвинуть ▶", () -> move(1));
        button(x, y + 22, "Скрыть/показать", () -> {
            String id = ChatRow.all(mod, config).get(selected).id();
            if (!config.chatHidden.remove(id)) config.chatHidden.add(id);
        });
        button(x + 156, y + 22, "+ Своя кнопка", () -> Minecraft.getInstance().setScreen(new CustomButtonScreen(mod, config)));
        button(x + 78, y + 44, "Готово", this::onClose);
    }

    private void button(int x, int y, String label, Runnable run) {
        addRenderableWidget(Button.builder(Component.literal(label), b -> {
            run.run();
            config.save();
        }).bounds(x, y, 154, 20).build());
    }

    private void move(int step) {
        List<String> order = new ArrayList<>();
        for (Wheel.Entry e : ChatRow.all(mod, config)) order.add(e.id());
        int other = Math.floorMod(selected + step, order.size());
        Collections.swap(order, selected, other);
        config.chatOrder = order;
        selected = other;
    }

    private int cell(int count) {
        return Math.min(60, (width - 4) / count);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        int count = ChatRow.all(mod, config).size();
        if (event.y() >= height - 30 && event.y() < height - 16) {
            int n = (int) ((event.x() - 2) / cell(count));
            if (n >= 0 && n < count) selected = n;
            return true;
        }
        return super.mouseClicked(event, doubled);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);
        List<Wheel.Entry> items = ChatRow.all(mod, config);
        selected = Math.min(selected, items.size() - 1);
        int w = cell(items.size());
        g.drawCenteredString(font, "Нажми на кнопку внизу, потом двигай или скрывай", width / 2, height / 2 - 56, 0xFFFFFFFF);
        for (int i = 0; i < items.size(); i++) {
            int x = 2 + i * w;
            boolean hidden = config.chatHidden.contains(items.get(i).id());
            g.fill(x, height - 30, x + w - 2, height - 16, i == selected ? 0xFFFFFFFF : Theme.color(config));
            g.fill(x + 1, height - 29, x + w - 3, height - 17, hidden ? 0xFF555555 : 0xFF181822);
            g.drawCenteredString(font, font.plainSubstrByWidth(items.get(i).label(), w - 4), x + w / 2 - 1, height - 27,
                    hidden ? 0xFF999999 : 0xFFFFFFFF);
        }
        g.fill(2, height - 14, width - 2, height - 2, 0x80000000);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
