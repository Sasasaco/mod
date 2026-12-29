package dev.sasako.modhelper;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Своя одежда: рисуем кофту 8x12, образец виден сразу */
public class PaintScreen extends Screen {
    static final int[] PALETTE = {0, 0xFFFFFFFF, 0xFF111111, 0xFF888888, 0xFFEF4444, 0xFFF97316, 0xFFFACC15,
            0xFF22C55E, 0xFF15803D, 0xFF38BDF8, 0xFF2563EB, 0xFF8B5CF6, 0xFFEC4899, 0xFFFFB6C1, 0xFF8B5A2B, 0xFFFFD700};
    private final ModHelper mod;
    private final Config config;
    private final Config.Buddy look;
    private final char[] pixels = new char[96];
    private int color = 4;
    private boolean painting;

    public PaintScreen(ModHelper mod, Config config, Config.Buddy look) {
        super(Component.literal("Одежда"));
        this.mod = mod;
        this.config = config;
        this.look = look;
        for (int i = 0; i < 96; i++) pixels[i] = look.paint.length() == 96 ? look.paint.charAt(i) : '0';
    }

    private int left() {
        return width / 2 - 140;
    }

    private int top() {
        return Math.max(6, height / 2 - 100);
    }

    @Override
    protected void init() {
        int x = left() + 90, y = top() + 140;
        addRenderableWidget(Button.builder(Component.literal("Очистить"), b -> {
            java.util.Arrays.fill(pixels, '0');
            apply();
        }).bounds(x, y, 92, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Залить"), b -> {
            java.util.Arrays.fill(pixels, Character.forDigit(color, 16));
            apply();
        }).bounds(x + 96, y, 92, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Готово"),
                b -> Minecraft.getInstance().setScreen(new BuddiesScreen(mod, config))).bounds(x, y + 24, 188, 20).build());
    }

    private void apply() {
        look.paint = new String(pixels);
        config.save();
    }

    private void paint(double mx, double my) {
        int col = (int) Math.floor((mx - left()) / 10), row = (int) Math.floor((my - top()) / 10);
        if (col < 0 || col >= 8 || row < 0 || row >= 12) return;
        pixels[row * 8 + col] = Character.forDigit(color, 16);
        look.paint = new String(pixels);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        int px = (int) Math.floor((event.x() - left()) / 14), py = (int) Math.floor((event.y() - top() - 126) / 14);
        if (py == 0 && event.x() >= left() + 90) {
            int n = (int) ((event.x() - left() - 90) / 12);
            if (n < PALETTE.length) color = n;
            return true;
        }
        if (px >= 0 && event.x() < left() + 80 && event.y() < top() + 120) {
            painting = true;
            paint(event.x(), event.y());
            return true;
        }
        return super.mouseClicked(event, doubled);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (painting) {
            painting = false;
            apply();
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);
        if (painting) paint(mouseX, mouseY);
        int x = left(), y = top();
        for (int i = 0; i < 96; i++) {
            int cx = x + (i % 8) * 10, cy = y + (i / 8) * 10;
            int value = PALETTE[Character.digit(pixels[i], 16) & 15];
            g.fill(cx, cy, cx + 9, cy + 9, value == 0 ? 0xFF33333F : value);
        }
        for (int i = 0; i < PALETTE.length; i++) {
            int cx = x + 90 + i * 12;
            g.fill(cx, y + 126, cx + 11, y + 137, i == color ? 0xFFFFFFFF : 0xFF000000);
            g.fill(cx + 1, y + 127, cx + 10, y + 136, i == 0 ? 0xFF33333F : PALETTE[i]);
        }
        g.drawString(font, "Первый цвет = ластик", x + 90, y + 114, 0xFFAAAAAA);
        Chibi.preview(g, look, x + 200, y + 105, 4);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
