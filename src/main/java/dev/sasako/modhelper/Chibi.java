package dev.sasako.modhelper;

import dev.sasako.modhelper.mixin.ContainerAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.Items;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/**
 * Объёмный чибик с твоим скином. Грани кубиков рисуются по отдельности.
 * Всё, что он «крадёт» и получает, только картинка: настоящие предметы не двигаются.
 */
public final class Chibi {
    static final String[] HATS = {"без шапки", "корона", "колпак", "шапка Санты", "ушки"};

    private enum Mood { IDLE, WALK, CLIMB, SIT, SLEEP, WAVE, JUMP, DANCE, STEAL, CARRY, HURT, HAPPY, EAT, HOLD }

    private static final Random RANDOM = new Random();
    private static final Chibi ME = new Chibi(false), FRIEND = new Chibi(true);
    private static Chibi drag;
    private static double pressX, pressY;
    private static boolean moved;
    private static int pressButton;

    private final boolean friend;
    private Mood mood = Mood.IDLE;
    private ItemStack item = ItemStack.EMPTY;
    private Slot stolen;
    private double x = -1, y, tx, ty;
    private long moodUntil, last, lastHit, lastPet;
    private int hits, pets;
    private String skinOwner = "";
    private PlayerSkin friendSkin;

    private Chibi(boolean friend) {
        this.friend = friend;
    }

    static void reset() {
        drag = null;
        ME.stolen = null;
        ME.moodUntil = 0;
    }

    // ---------- мышь ----------

    private boolean over(double mx, double my, int s) {
        return Math.abs(mx - x) <= 7 * s && my <= y && my >= y - 21 * s;
    }

    /** true = нажатие досталось чибику и до инвентаря не доходит */
    static boolean press(Config config, double mx, double my, int button) {
        if (!config.chibi) return false;
        Chibi hit = ME.over(mx, my, config.chibiSize) ? ME
                : !config.friendNick.isBlank() && FRIEND.over(mx, my, config.chibiSize) ? FRIEND : null;
        if (hit == null) return false;
        drag = hit;
        pressX = mx;
        pressY = my;
        pressButton = button;
        moved = false;
        return true;
    }

    static void release(Config config, AbstractContainerScreen<?> screen) {
        if (drag != null && !moved) drag.touch(config, screen, pressX, pressButton);
        drag = null;
    }

    // ---------- поведение ----------

    private void set(Mood next, long millis) {
        mood = next;
        moodUntil = System.currentTimeMillis() + millis;
        if (next != Mood.STEAL && next != Mood.CARRY) stolen = null;
    }

    private void touch(Config config, AbstractContainerScreen<?> screen, double mx, int button) {
        long now = System.currentTimeMillis();
        ItemStack held = screen.getMenu().getCarried();
        if (!held.isEmpty()) {
            item = held.copy();
            set(held.has(DataComponents.FOOD) ? Mood.EAT : Mood.HOLD, 4000);
        } else if (button == 0) {
            hits = now - lastHit < 3000 ? hits + 1 : 1;
            lastHit = now;
            item = ItemStack.EMPTY;
            x += mx < x ? 8 : -8;
            set(Mood.HURT, 1200);
            if (hits >= 4 && !friend) {
                set(Mood.WALK, 3000);
                tx = x < screen.width / 2.0 ? screen.width - 10 * config.chibiSize : 10 * config.chibiSize;
                ty = screen.height - 4;
            }
        } else {
            pets = now - lastPet < 3000 ? pets + 1 : 1;
            lastPet = now;
            set(pets >= 4 && !friend ? Mood.DANCE : Mood.HAPPY, pets >= 4 ? 3500 : 1500);
        }
    }

    private void next(AbstractContainerScreen<?> screen, int s) {
        item = ItemStack.EMPTY;
        if (friend) { // друг только отдыхает и ест
            Mood[] rest = {Mood.IDLE, Mood.SIT, Mood.SLEEP, Mood.EAT};
            set(rest[RANDOM.nextInt(rest.length)], 5000 + RANDOM.nextInt(5000));
            if (mood == Mood.EAT) item = new ItemStack(Items.BREAD);
            return;
        }
        Mood[] calm = {Mood.IDLE, Mood.WALK, Mood.CLIMB, Mood.CLIMB, Mood.SIT, Mood.SLEEP, Mood.WAVE,
                Mood.JUMP, Mood.DANCE, Mood.STEAL};
        set(calm[RANDOM.nextInt(calm.length)], 3000 + RANDOM.nextInt(3000));
        tx = 8 * s + RANDOM.nextInt(Math.max(1, screen.width - 16 * s));
        ty = 22 * s + RANDOM.nextInt(Math.max(1, screen.height - 24 * s));
        if (mood == Mood.CLIMB) { // выбираем кнопку или крышку инвентаря
            ContainerAccessor box = (ContainerAccessor) screen;
            List<int[]> spots = new ArrayList<>();
            spots.add(new int[]{box.modhelper$left() + RANDOM.nextInt(Math.max(1, box.modhelper$width())), box.modhelper$top()});
            for (AbstractWidget w : Screens.getButtons(screen)) {
                if (w.visible) spots.add(new int[]{w.getX() + w.getWidth() / 2, w.getY()});
            }
            int[] spot = spots.get(RANDOM.nextInt(spots.size()));
            tx = spot[0];
            ty = spot[1];
            moodUntil += 6000;
        }
        if (mood == Mood.STEAL) {
            List<Slot> full = new ArrayList<>();
            for (Slot slot : screen.getMenu().slots) {
                if (slot.hasItem()) full.add(slot);
            }
            if (full.isEmpty()) {
                set(Mood.WALK, 3000);
            } else {
                stolen = full.get(RANDOM.nextInt(full.size()));
                moodUntil += 4000;
            }
        }
    }

    // ---------- отрисовка ----------

    private record Face(double ox, double oy, double ux, double uy, double vx, double vy, double depth,
                        int u, int v, int uw, int vh, int color, int tint) {}

    static void draw(GuiGraphics g, Config config, AbstractContainerScreen<?> screen, int mouseX, int mouseY) {
        if (!config.chibi || Minecraft.getInstance().player == null) return;
        if (!config.friendNick.isBlank()) FRIEND.render(g, config, screen, mouseX, mouseY);
        ME.render(g, config, screen, mouseX, mouseY);
    }

    private PlayerSkin skinOf(Config config) {
        Minecraft client = Minecraft.getInstance();
        if (!friend) return client.player.getSkin();
        String nick = config.friendNick;
        PlayerInfo info = client.getConnection() == null ? null : client.getConnection().getPlayerInfo(nick);
        if (info != null) {
            friendSkin = info.getSkin();
            skinOwner = nick;
        } else if (friendSkin == null || !skinOwner.equals(nick)) {
            friendSkin = DefaultPlayerSkin.get(new UUID(0, nick.hashCode()));
            skinOwner = nick;
        }
        return friendSkin;
    }

    private void render(GuiGraphics g, Config config, AbstractContainerScreen<?> screen, int mouseX, int mouseY) {
        Minecraft client = Minecraft.getInstance();
        ContainerAccessor box = (ContainerAccessor) screen;
        int s = config.chibiSize;
        long now = System.currentTimeMillis();
        double dt = Math.min(100, now - last) / 1000.0;
        last = now;
        if (x < 0) {
            x = friend ? 12 * s : screen.width / 2.0;
            y = screen.height - 4;
        }
        boolean dragged = drag == this;
        if (dragged && Math.hypot(mouseX - pressX, mouseY - pressY) > 4) moved = true;
        dragged = dragged && moved;
        if (dragged) {
            x = mouseX;
            y = mouseY + 12 * s;
            set(Mood.IDLE, 2500);
        } else if (now > moodUntil) {
            next(screen, s);
        }

        boolean chase = !friend && !dragged && !screen.getMenu().getCarried().isEmpty()
                && mood != Mood.EAT && mood != Mood.HOLD && !over(mouseX, mouseY, s);
        double goalX = tx, goalY = ty;
        if (chase) {
            goalX = mouseX - 10 * s;
            goalY = mouseY + 16 * s;
        } else if (stolen != null && mood == Mood.STEAL) {
            goalX = box.modhelper$left() + stolen.x + 8;
            goalY = box.modhelper$top() + stolen.y + 16 + 6 * s;
        }

        double dx = goalX - x, dy = goalY - y, dist = Math.hypot(dx, dy);
        boolean moving = !dragged && (chase || mood == Mood.WALK || mood == Mood.CLIMB || mood == Mood.STEAL
                || mood == Mood.CARRY) && dist > 2;
        boolean climbing = false;
        if (moving && mood == Mood.CLIMB && !chase) { // сначала подходит, потом лезет
            if (Math.abs(dx) > 2) {
                x += Math.signum(dx) * Math.min(Math.abs(dx), 55 * dt);
            } else {
                climbing = true;
                y += Math.signum(dy) * Math.min(Math.abs(dy), 30 * dt);
                if (Math.abs(goalY - y) < 1) set(Mood.SIT, 4000);
            }
        } else if (moving) {
            double move = Math.min(dist, (chase ? 110 : 55) * dt);
            x += dx / dist * move;
            y += dy / dist * move;
        } else if (mood == Mood.STEAL && stolen != null) {
            if (stolen.hasItem()) {
                item = stolen.getItem().copy();
                mood = Mood.CARRY;
                moodUntil = now + 5000;
                tx = 10 * s + RANDOM.nextInt(Math.max(1, screen.width - 20 * s));
                ty = screen.height - 4;
            } else {
                set(Mood.IDLE, 1500);
            }
        }
        x = Math.max(7 * s, Math.min(screen.width - 7 * s, x));
        y = Math.max(21 * s, Math.min(screen.height - 1, y));

        if (mood == Mood.CARRY && stolen != null) {
            int sx = box.modhelper$left() + stolen.x, sy = box.modhelper$top() + stolen.y;
            g.fill(sx, sy, sx + 16, sy + 16, 0xFF8B8B8B);
        }

        double yaw = friend ? Math.sin(now / 900.0) * 0.25 : Math.max(-0.6, Math.min(0.6, (mouseX - x) / 120.0));
        double legR = 0, legL = 0, armR = 0, armL = 0, roll = 0, lift = 0, nod = 0;
        double walk = Math.sin(now / 110.0);
        if (moving) {
            yaw = climbing ? Math.PI : Math.abs(dx) > 4 ? Math.signum(dx) * 1.1 : (dy < 0 ? Math.PI : 0);
            legR = walk * 0.8;
            legL = -walk * 0.8;
            armR = climbing ? 2.7 + walk * 0.5 : -walk * 0.6;
            armL = climbing ? 2.7 - walk * 0.5 : walk * 0.6;
        }
        switch (mood) {
            case SIT, SLEEP -> {
                if (!chase) {
                    legR = legL = 1.5;
                    lift = -5;
                    nod = mood == Mood.SLEEP ? 0.35 : 0;
                }
            }
            case WAVE -> roll = 2.6 + Math.sin(now / 90.0) * 0.4;
            case JUMP -> {
                lift = Math.abs(Math.sin(now / 180.0)) * 8;
                armR = armL = 3.0;
            }
            case DANCE -> {
                yaw = now / 160.0;
                lift = Math.abs(Math.sin(now / 120.0)) * 3;
                armR = 2.8 + walk * 0.4;
                armL = 2.8 - walk * 0.4;
            }
            case CARRY -> armR = armL = 2.9;
            case HURT -> {
                yaw = Math.sin(now / 40.0) * 0.4;
                armR = armL = -0.6;
                nod = -0.25;
            }
            case HAPPY -> nod = 0.2;
            case EAT -> {
                armR = 2.0 + Math.sin(now / 80.0) * 0.3;
                nod = 0.15 + Math.sin(now / 80.0) * 0.1;
            }
            case HOLD -> armR = 1.5 + Math.sin(now / 200.0) * 0.5;
            default -> { }
        }
        if (chase) armR = armL = 2.7;
        if (dragged) { // болтается в воздухе
            armR = armL = 2.8;
            legR = walk * 0.5;
            legL = -walk * 0.5;
        }

        PlayerSkin look = skinOf(config);
        boolean slim = look.model() == PlayerModelType.SLIM;
        double aw = slim ? 1.9 : 2.5;
        int au = slim ? 3 : 4;
        double flat = friend ? 0.12 : 1;

        List<Face> faces = new ArrayList<>();
        double foot = x, base = y - lift * s;
        // сначала сам скин, потом верхний слой (куртка, рукава, штанины, волосы)
        for (int layer = 0; layer < 2; layer++) {
            double g2 = layer * 0.25;
            boolean o = layer == 1;
            limb(faces, foot, base, s, yaw, flat, -3.5, -6, 3.5, 6, 3, g2, 0, o ? 32 : 16, 4, 12, -6, 0, legR, 0);
            limb(faces, foot, base, s, yaw, flat, 0, -6, 3.5, 6, 3, g2, o ? 0 : 16, 48, 4, 12, -6, 0, legL, 0);
            limb(faces, foot, base, s, yaw, flat, -3.5, -12, 7, 6, 3, g2, 16, o ? 32 : 16, 8, 12, 0, 0, 0, 0);
            limb(faces, foot, base, s, yaw, flat, -3.5 - aw, -12, aw, 6.5, 3, g2, 40, o ? 32 : 16, au, 12, -11, -3.5, armR, -roll);
            limb(faces, foot, base, s, yaw, flat, 3.5, -12, aw, 6.5, 3, g2, o ? 48 : 32, 48, au, 12, -11, 3.5, armL, 0);
        }
        double headY = -20.5 + nod * 3;
        cube(faces, foot, base, s, yaw, -4.5, headY, -4.5 * flat, 9, 9, 9 * flat, 0, 0, 8, 8, 8, 0, 0, 0, 0, 0);
        cube(faces, foot, base, s, yaw, -4.9, headY - 0.4, -4.9 * flat, 9.8, 9.8, 9.8 * flat, 32, 0, 8, 8, 8, 0, 0, 0, 0, 0);
        if (!friend) hat(faces, config.chibiHat, foot, base, s, yaw, headY);
        faces.sort(Comparator.comparingDouble(Face::depth));

        Theme.circle(g, (int) x, (int) y, 3 * s, 0x50000000);
        if (friend) { // картонка с подставкой
            g.fill((int) x - 7 * s, (int) base - 22 * s, (int) x + 7 * s, (int) base - 6 * s, 0xFFB08968);
            g.fill((int) x - 8 * s, (int) y - s, (int) x + 8 * s, (int) y + s, 0xFF7F5539);
        }
        Identifier skin = look.body().texturePath();
        for (Face f : faces) {
            g.pose().pushMatrix();
            g.pose().mul(new Matrix3x2f(
                    (float) (f.ux / f.uw), (float) (f.uy / f.uw),
                    (float) (f.vx / f.vh), (float) (f.vy / f.vh),
                    (float) f.ox, (float) f.oy));
            if (f.color == 0) {
                g.blit(RenderPipelines.GUI_TEXTURED, skin, 0, 0, f.u, f.v, f.uw, f.vh, f.uw, f.vh, 64, 64, f.tint);
            } else {
                g.fill(0, 0, f.uw, f.vh, f.color);
            }
            g.pose().popMatrix();
        }

        if (!item.isEmpty()) {
            if (mood == Mood.CARRY) g.renderItem(item, (int) x - 8, (int) (base - 29 * s));
            if (mood == Mood.EAT || mood == Mood.HOLD) g.renderItem(item, (int) (x - 9 * s - 8), (int) (base - 10 * s));
        }
        if (friend) {
            int w = client.font.width(config.friendNick);
            g.drawString(client.font, config.friendNick, (int) x - w / 2, (int) y + 2 > screen.height - 9 ? (int) base - 24 * s - 10 : (int) y + 2, 0xFFFFFFFF);
        }
        emotion(g, client, s, (int) x, (int) (base - 24 * s), now, chase);
    }

    private static void limb(List<Face> out, double sx, double sy, int s, double yaw, double flat,
                             double x0, double y0, double w, double h, double d, double grow,
                             int u, int v, int tw, int th, double pivotY, double pivotX, double swing, double roll) {
        cube(out, sx, sy, s, yaw, x0 - grow, y0 - grow, (-d / 2 - grow) * flat,
                w + 2 * grow, h + 2 * grow, (d + 2 * grow) * flat, u, v, tw, th, 4, pivotY, pivotX, swing, roll, 0);
    }

    private void emotion(GuiGraphics g, Minecraft client, int s, int cx, int top, long now, boolean chase) {
        String text = null;
        int color = 0xFFFFFFFF;
        if (chase) {
            text = "!";
            color = 0xFFFFD700;
        } else {
            switch (mood) {
                case SLEEP -> text = now / 500 % 2 == 0 ? "z" : "zZ";
                case HAPPY -> {
                    text = "♥ ^_^ ♥";
                    color = 0xFFFF6FA5;
                }
                case DANCE -> {
                    text = "♪ ♫";
                    color = 0xFF7DE3FF;
                }
                case HURT -> {
                    text = hits >= 3 ? ">:(" : "T_T";
                    color = 0xFFFF5555;
                }
                case EAT -> text = "ням ♥";
                case HOLD -> text = "о_О ?";
                case CARRY -> text = "хе-хе ☺";
                case WAVE -> text = "привет!";
                default -> { }
            }
        }
        if (text != null) {
            int w = client.font.width(text);
            g.drawString(client.font, text, cx - w / 2, Math.max(1, top - (int) (now / 200 % 3)), color);
        }
    }

    private static void cube(List<Face> out, double sx, double sy, int s, double yaw,
                             double x0, double y0, double z0, double w, double h, double d,
                             int u, int v, int tw, int th, int td,
                             double pivotY, double pivotX, double swing, double roll, int color) {
        double x1 = x0 + w, y1 = y0 + h, z1 = z0 + d;
        double[] turn = {sx, sy, s, yaw, pivotX, pivotY, swing, roll};
        // перед, правый бок, левый бок, спина, верх
        face(out, turn, x0, y0, z1, x1, y0, z1, x0, y1, z1, u + td, v + td, tw, th, color, 0xFFFFFFFF);
        face(out, turn, x0, y0, z0, x0, y0, z1, x0, y1, z0, u, v + td, td, th, color, 0xFFD0D0D0);
        face(out, turn, x1, y0, z1, x1, y0, z0, x1, y1, z1, u + td + tw, v + td, td, th, color, 0xFFD0D0D0);
        face(out, turn, x1, y0, z0, x0, y0, z0, x1, y1, z0, u + 2 * td + tw, v + td, tw, th, color, 0xFFB8B8B8);
        face(out, turn, x0, y0, z0, x1, y0, z0, x0, y0, z1, u + td, v, tw, td, color, 0xFFFFFFFF);
    }

    private static double[] point(double[] t, double x, double y, double z) {
        double pivotX = t[4], pivotY = t[5];
        // взмах вперёд-назад
        double cos = Math.cos(t[6]), sin = Math.sin(t[6]);
        double ry = pivotY + (y - pivotY) * cos - z * sin;
        double rz = (y - pivotY) * sin + z * cos;
        // подъём руки в сторону
        double rc = Math.cos(t[7]), rs = Math.sin(t[7]);
        double rx = pivotX + (x - pivotX) * rc - (ry - pivotY) * rs;
        ry = pivotY + (x - pivotX) * rs + (ry - pivotY) * rc;
        // поворот всего тела
        double yc = Math.cos(t[3]), ys = Math.sin(t[3]);
        double fx = rx * yc + rz * ys;
        double fz = -rx * ys + rz * yc;
        return new double[]{t[0] + fx * t[2], t[1] + (ry + fz * 0.2) * t[2], fz};
    }

    private static void face(List<Face> out, double[] turn,
                             double ax, double ay, double az, double bx, double by, double bz,
                             double cx, double cy, double cz,
                             int u, int v, int uw, int vh, int color, int tint) {
        double[] o = point(turn, ax, ay, az), a = point(turn, bx, by, bz), b = point(turn, cx, cy, cz);
        double ux = a[0] - o[0], uy = a[1] - o[1], vx = b[0] - o[0], vy = b[1] - o[1];
        if (ux * vy - uy * vx <= 0.01) return; // грань смотрит от нас
        out.add(new Face(o[0], o[1], ux, uy, vx, vy, (a[2] + b[2]) / 2, u, v, uw, vh, color, tint));
    }

    private static void block(List<Face> out, double sx, double sy, int s, double yaw,
                              double x, double y, double z, double w, double h, double d, int color) {
        cube(out, sx, sy, s, yaw, x, y, z, w, h, d, 0, 0, 4, 4, 4, 0, 0, 0, 0, color);
    }

    private static void hat(List<Face> out, int type, double sx, double sy, int s, double yaw, double head) {
        double top = head - 0.4;
        switch (type) {
            case 1 -> {
                block(out, sx, sy, s, yaw, -4, top - 1.5, -4, 8, 1.5, 8, 0xFFFFD700);
                for (int i = 0; i < 3; i++) block(out, sx, sy, s, yaw, -4 + i * 3.25, top - 3.5, -1, 1.5, 2, 2, 0xFFFFB800);
            }
            case 2 -> {
                for (int i = 0; i < 4; i++) {
                    double half = 4 - i;
                    block(out, sx, sy, s, yaw, -half, top - 2 * i - 2, -half, half * 2, 2, half * 2,
                            i % 2 == 0 ? 0xFF8B5CF6 : 0xFFEC4899);
                }
            }
            case 3 -> {
                block(out, sx, sy, s, yaw, -5, top - 1.5, -5, 10, 1.5, 10, 0xFFFFFFFF);
                block(out, sx, sy, s, yaw, -3.5, top - 4, -3.5, 7, 2.5, 7, 0xFFD62828);
                block(out, sx, sy, s, yaw, -2, top - 6, -2, 4, 2, 4, 0xFFD62828);
                block(out, sx, sy, s, yaw, -1.2, top - 8, -1.2, 2.4, 2, 2.4, 0xFFFFFFFF);
            }
            case 4 -> {
                block(out, sx, sy, s, yaw, -4, top - 3, -1, 3, 3, 1.5, 0xFFFF9EC4);
                block(out, sx, sy, s, yaw, 1, top - 3, -1, 3, 3, 1.5, 0xFFFF9EC4);
            }
            default -> { }
        }
    }
}
