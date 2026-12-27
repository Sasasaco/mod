package dev.sasako.modhelper;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/** Маленький человечек с твоим скином, гуляет внизу инвентаря */
public final class Chibi {
    static final String[] HATS = {"без шапки", "корона", "колпак", "шапка Санты", "ушки"};

    static void draw(GuiGraphics g, Config config, int width, int height) {
        Minecraft client = Minecraft.getInstance();
        if (!config.chibi || client.player == null) return;
        Identifier skin = client.player.getSkin().body().texturePath();
        int p = config.chibiSize;

        long now = System.currentTimeMillis();
        int road = Math.max(1, width - 14 * p);
        int way = (int) (now / 25 % (road * 2L));
        int x = way < road ? way : road * 2 - way;
        int step = (int) (now / 180 % 2);
        int y = height - 22 * p - 2 - step;

        int body = y + 11 * p;
        // руки и ноги по очереди поднимаются
        part(g, skin, x, body + step * p, 2 * p, 6 * p, 44, 20, 4, 12);
        part(g, skin, x + 8 * p, body + (1 - step) * p, 2 * p, 6 * p, 44, 20, 4, 12);
        part(g, skin, x + 2 * p, body, 6 * p, 6 * p, 20, 20, 8, 12);
        part(g, skin, x + 2 * p, body + 6 * p - step * p, 3 * p, 5 * p, 4, 20, 4, 12);
        part(g, skin, x + 5 * p, body + 6 * p - (1 - step) * p, 3 * p, 5 * p, 4, 20, 4, 12);
        part(g, skin, x, y + p, 10 * p, 10 * p, 8, 8, 8, 8);
        part(g, skin, x, y + p, 10 * p, 10 * p, 40, 8, 8, 8);
        hat(g, config.chibiHat, x, y + p, p);
    }

    private static void part(GuiGraphics g, Identifier skin, int x, int y, int w, int h, int u, int v, int uw, int vh) {
        g.blit(RenderPipelines.GUI_TEXTURED, skin, x, y, u, v, w, h, uw, vh, 64, 64);
    }

    /** y = макушка */
    private static void hat(GuiGraphics g, int type, int x, int y, int p) {
        switch (type) {
            case 1 -> {
                g.fill(x + p, y - p, x + 9 * p, y + p, 0xFFFFD700);
                for (int i = 1; i <= 7; i += 3) g.fill(x + i * p, y - 3 * p, x + (i + 2) * p, y - p, 0xFFFFD700);
            }
            case 2 -> {
                for (int i = 0; i < 4; i++) {
                    g.fill(x + (1 + i) * p, y - 2 * i * p - p, x + (9 - i) * p, y - 2 * i * p + p,
                            i % 2 == 0 ? 0xFF8B5CF6 : 0xFFEC4899);
                }
            }
            case 3 -> {
                g.fill(x, y - p, x + 10 * p, y + p, 0xFFFFFFFF);
                g.fill(x + 2 * p, y - 3 * p, x + 8 * p, y - p, 0xFFD62828);
                g.fill(x + 5 * p, y - 5 * p, x + 9 * p, y - 3 * p, 0xFFD62828);
                g.fill(x + 8 * p, y - 6 * p, x + 10 * p, y - 4 * p, 0xFFFFFFFF);
            }
            case 4 -> {
                for (int ex : new int[]{x + p, x + 6 * p}) {
                    g.fill(ex, y - 3 * p, ex + 3 * p, y, 0xFF3A2A2A);
                    g.fill(ex + p, y - 2 * p, ex + 2 * p, y, 0xFFFF9EC4);
                }
            }
            default -> { }
        }
    }
}
