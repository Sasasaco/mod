package dev.sasako.modhelper;

import dev.sasako.modhelper.mixin.ContainerAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Маленький человечек с твоим скином, живёт на крышке инвентаря. Предметы он только «изображает» */
public final class Chibi {
    static final String[] HATS = {"без шапки", "корона", "колпак", "шапка Санты", "ушки"};

    private enum Mood { WALK, SIT, SLEEP, WAVE, JUMP, CARRY }

    private static final Random RANDOM = new Random();
    private static Mood mood = Mood.WALK;
    private static ItemStack loot = ItemStack.EMPTY;
    private static double pos = 0.2, target = 0.8;
    private static long moodUntil, last;

    static void draw(GuiGraphicsExtractor g, Config config, AbstractContainerScreen<?> screen, int mouseX) {
        Minecraft client = Minecraft.getInstance();
        if (!config.chibi || client.player == null) return;
        ContainerAccessor box = (ContainerAccessor) screen;
        Identifier skin = client.player.getSkin().body().texturePath();
        int p = config.chibiSize;
        int road = Math.max(1, box.modhelper$width() - 10 * p);

        long now = System.currentTimeMillis();
        double dt = Math.min(100, now - last) / 1000.0;
        last = now;
        if (now > moodUntil) next(client, now);

        // ты взял предмет мышкой: чибик бежит за ним и тянет руки
        ItemStack held = screen.getMenu().getCarried();
        boolean chase = !held.isEmpty();
        if (chase) target = Math.max(0, Math.min(1, (mouseX - box.modhelper$left() - 5.0 * p) / road));

        boolean moving = (chase || mood == Mood.WALK || mood == Mood.CARRY) && Math.abs(target - pos) * road > 1;
        if (moving) {
            double speed = (chase ? 90 : 35) * dt / road;
            pos += Math.signum(target - pos) * Math.min(speed, Math.abs(target - pos));
        } else if (!chase && (mood == Mood.WALK || mood == Mood.CARRY)) {
            target = RANDOM.nextDouble();
        }

        boolean sit = !chase && (mood == Mood.SIT || mood == Mood.SLEEP);
        boolean armsUp = chase || mood == Mood.CARRY || mood == Mood.JUMP;
        int step = moving ? (int) (now / 160 % 2) : 0;
        int jump = !chase && mood == Mood.JUMP ? (int) (Math.abs(Math.sin(now / 180.0)) * 8 * p) : 0;

        int x = box.modhelper$left() + (int) (pos * road);
        int ground = Math.max(22 * p, box.modhelper$top());
        int y = ground - (sit ? 19 : 22) * p - jump;
        int body = y + 11 * p;

        int leftArm = armsUp ? body - 4 * p : body + step * p;
        int rightArm = armsUp || (mood == Mood.WAVE && now / 200 % 2 == 0) ? body - 4 * p : body + (1 - step) * p;
        part(g, skin, x, leftArm, 2 * p, 6 * p, 44, 20, 4, 12);
        part(g, skin, x + 8 * p, rightArm, 2 * p, 6 * p, 44, 20, 4, 12);
        part(g, skin, x + 2 * p, body, 6 * p, 6 * p, 20, 20, 8, 12);
        if (sit) { // ноги врозь, сидит
            part(g, skin, x - p, body + 5 * p, 5 * p, 3 * p, 4, 20, 4, 12);
            part(g, skin, x + 6 * p, body + 5 * p, 5 * p, 3 * p, 4, 20, 4, 12);
        } else {
            part(g, skin, x + 2 * p, body + 6 * p - step * p, 3 * p, 5 * p, 4, 20, 4, 12);
            part(g, skin, x + 5 * p, body + 6 * p - (1 - step) * p, 3 * p, 5 * p, 4, 20, 4, 12);
        }
        int nod = mood == Mood.SLEEP && !chase ? 2 * p : p;
        part(g, skin, x, y + nod, 10 * p, 10 * p, 8, 8, 8, 8);
        part(g, skin, x, y + nod, 10 * p, 10 * p, 40, 8, 8, 8);
        hat(g, config.chibiHat, x, y + nod, p);

        if (!chase && mood == Mood.CARRY && !loot.isEmpty()) {
            g.item(loot, x + 5 * p - 8, Math.max(0, y - 16));
        }
        if (!chase && mood == Mood.SLEEP) {
            int rise = (int) (now / 100 % 12);
            g.text(client.font, "z", x + 11 * p, y - rise, 0xFFFFFFFF);
        }
    }

    private static void next(Minecraft client, long now) {
        mood = Mood.values()[RANDOM.nextInt(Mood.values().length)];
        moodUntil = now + 3000 + RANDOM.nextInt(4000);
        target = RANDOM.nextDouble();
        if (mood == Mood.CARRY) { // «достаёт» случайный предмет из твоего инвентаря
            List<ItemStack> items = new ArrayList<>();
            for (int i = 0; i < client.player.getInventory().getContainerSize(); i++) {
                ItemStack stack = client.player.getInventory().getItem(i);
                if (!stack.isEmpty()) items.add(stack);
            }
            loot = items.isEmpty() ? ItemStack.EMPTY : items.get(RANDOM.nextInt(items.size())).copy();
        }
    }

    private static void part(GuiGraphicsExtractor g, Identifier skin, int x, int y, int w, int h, int u, int v, int uw, int vh) {
        g.blit(RenderPipelines.GUI_TEXTURED, skin, x, y, u, v, w, h, uw, vh, 64, 64);
    }

    /** y = макушка */
    private static void hat(GuiGraphicsExtractor g, int type, int x, int y, int p) {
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
