package dev.sasako.modhelper;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Цветная кнопка над чатом в стиле колеса */
public class StyledButton extends AbstractWidget {
    private final Config config;
    private final Runnable action;

    public StyledButton(int x, int y, int w, int h, String label, Config config, Runnable action) {
        super(x, y, w, h, Component.literal(label));
        this.config = config;
        this.action = action;
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float delta) {
        int color = Theme.color(config);
        int x = getX(), y = getY(), w = getWidth(), h = getHeight();
        // скруглённые углы: два прямоугольника крест-накрест
        g.fill(x + 1, y, x + w - 1, y + h, color);
        g.fill(x, y + 1, x + w, y + h - 1, color);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, isHovered() ? color : 0xF0181822);
        var font = Minecraft.getInstance().font;
        String text = font.plainSubstrByWidth(getMessage().getString(), w - 2);
        g.drawCenteredString(font, text, x + w / 2, y + (h - 8) / 2, 0xFFFFFFFF);
    }

    @Override
    public void onClick(MouseButtonEvent event, boolean doubled) {
        action.run();
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
