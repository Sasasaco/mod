package dev.sasako.modhelper;

import dev.sasako.modhelper.mixin.ContainerAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import org.joml.Matrix3x2f;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Чибики: ты и твои друзья. Всё, что они берут и перекладывают, только картинка:
 * настоящие предметы не двигаются и на сервер ничего не отправляется.
 */
public final class Chibi {
    static final String[] HATS = {"без шапки", "корона", "колпак", "шапка Санты", "ушки"};
    static final String[] SHIRTS = {"свой скин", "красная", "синяя", "зелёная", "жёлтая", "чёрная", "розовая"};
    static final String[] SCARFS = {"без шарфа", "красный", "голубой", "жёлтый"};
    static final String[] CHARACTERS = {"по нику", "Весельчак", "Соня", "Обжора", "Воришка", "Непоседа", "Болтун"};
    private static final int[] SHIRT_COLORS = {0, 0xFFD62828, 0xFF2563EB, 0xFF16A34A, 0xFFFACC15, 0xFF222222, 0xFFEC4899};
    private static final int[] SCARF_COLORS = {0, 0xFFE11D48, 0xFF38BDF8, 0xFFFBBF24};

    private enum Mood { IDLE, WALK, CLIMB, SIT, SLEEP, WAVE, JUMP, DANCE, FLIP, STEAL, EAT, SHUFFLE, CHASE, TALK,
        HURT, HAPPY, HOLD, FLY, DIZZY }

    private enum Scene { NONE, ROUND, SNOWMAN, CAMPFIRE }

    private static final Random RANDOM = new Random();
    private static final Map<Config.Buddy, Chibi> ACTORS = new IdentityHashMap<>();
    private static Chibi drag;
    private static double pressX, pressY;
    private static boolean moved;
    private static int pressButton;
    private static Scene scene = Scene.NONE;
    private static long sceneStart, sceneUntil, nextScene;
    private static double tilt, tiltX, tiltY;

    private final Config.Buddy look;
    private Mood mood = Mood.IDLE;
    private ItemStack item = ItemStack.EMPTY;
    private Slot from, to;
    private Chibi partner;
    private int stage;
    private double x = -1, y, tx, ty, vx, vy, spin;
    private long moodStart, moodUntil, last, lastHit, lastPet;
    private int hits, pets;

    private Chibi(Config.Buddy look) {
        this.look = look;
    }

    static void reset() {
        drag = null;
        scene = Scene.NONE;
        for (Chibi c : ACTORS.values()) {
            c.from = c.to = null;
            c.moodUntil = 0;
        }
    }

    /** Характер: выбранный в гардеробе или вычисленный из ника */
    static int character(Config.Buddy b) {
        if (b.character > 0) return b.character;
        String name = b.nick.isBlank() ? Minecraft.getInstance().getUser().getName() : b.nick;
        return 1 + Math.floorMod(name.toLowerCase().hashCode(), CHARACTERS.length - 1);
    }

    private static List<Chibi> actors(Config config) {
        List<Chibi> list = new ArrayList<>();
        list.add(ACTORS.computeIfAbsent(config.me, Chibi::new));
        for (Config.Buddy b : config.buddies) list.add(ACTORS.computeIfAbsent(b, Chibi::new));
        ACTORS.keySet().removeIf(b -> b != config.me && !config.buddies.contains(b));
        return list;
    }

    // ---------- мышь ----------

    private boolean over(double mx, double my, int s) {
        return Math.abs(mx - x) <= 7 * s && my <= y && my >= y - 21 * s;
    }

    static boolean press(Config config, double mx, double my, int button) {
        if (!config.chibi) return false;
        Chibi hit = null;
        for (Chibi c : actors(config)) {
            if (c.over(mx, my, config.chibiSize) && (hit == null || c.y > hit.y)) hit = c;
        }
        if (hit == null) return false;
        drag = hit;
        pressX = mx;
        pressY = my;
        pressButton = button;
        moved = false;
        hit.vx = hit.vy = 0;
        return true;
    }

    static void release(Config config, AbstractContainerScreen<?> screen) {
        if (drag != null) {
            if (!moved) {
                drag.touch(config, screen, pressX);
            } else { // бросок по инерции
                drag.set(Mood.FLY, 6000);
            }
        }
        drag = null;
    }

    // ---------- поведение ----------

    private void set(Mood next, long millis) {
        mood = next;
        moodStart = System.currentTimeMillis();
        moodUntil = moodStart + millis;
        stage = 0;
        from = to = null;
        partner = null;
    }

    private void touch(Config config, AbstractContainerScreen<?> screen, double mx) {
        long now = System.currentTimeMillis();
        ItemStack held = screen.getMenu().getCarried();
        if (!held.isEmpty()) {
            ItemStack copy = held.copy();
            set(held.has(DataComponents.FOOD) ? Mood.EAT : Mood.HOLD, 4000);
            item = copy;
            stage = 1;
        } else if (pressButton == 0) {
            hits = now - lastHit < 3000 ? hits + 1 : 1;
            lastHit = now;
            item = ItemStack.EMPTY;
            x += mx < x ? 8 : -8;
            set(Mood.HURT, 1200);
            if (hits >= 4) {
                set(Mood.WALK, 3000);
                tx = x < screen.width / 2.0 ? screen.width - 10 * config.chibiSize : 10 * config.chibiSize;
                ty = screen.height - 4;
            }
        } else {
            pets = now - lastPet < 3000 ? pets + 1 : 1;
            lastPet = now;
            set(pets >= 4 ? Mood.DANCE : Mood.HAPPY, pets >= 4 ? 3500 : 1500);
        }
    }

    private static Slot pickSlot(AbstractContainerScreen<?> screen, Predicate<Slot> wanted) {
        List<Slot> list = new ArrayList<>();
        for (Slot slot : screen.getMenu().slots) {
            if (wanted.test(slot)) list.add(slot);
        }
        return list.isEmpty() ? null : list.get(RANDOM.nextInt(list.size()));
    }

    private void next(Config config, AbstractContainerScreen<?> screen, List<Chibi> all) {
        int s = config.chibiSize;
        List<Mood> pool = new ArrayList<>(List.of(Mood.IDLE, Mood.WALK, Mood.WALK, Mood.CLIMB, Mood.SIT, Mood.SLEEP,
                Mood.WAVE, Mood.JUMP, Mood.DANCE, Mood.FLIP, Mood.STEAL, Mood.EAT, Mood.SHUFFLE, Mood.CHASE, Mood.TALK));
        Mood[] favourite = {Mood.DANCE, Mood.SLEEP, Mood.EAT, Mood.STEAL, Mood.FLIP, Mood.TALK};
        for (int i = 0; i < 6; i++) pool.add(favourite[character(look) - 1]);

        item = ItemStack.EMPTY;
        set(pool.get(RANDOM.nextInt(pool.size())), 3000 + RANDOM.nextInt(3000));
        tx = 8 * s + RANDOM.nextInt(Math.max(1, screen.width - 16 * s));
        ty = 22 * s + RANDOM.nextInt(Math.max(1, screen.height - 24 * s));
        ContainerAccessor box = (ContainerAccessor) screen;
        switch (mood) {
            case CLIMB -> {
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
            case STEAL, SHUFFLE -> {
                from = pickSlot(screen, Slot::hasItem);
                to = mood == Mood.SHUFFLE ? pickSlot(screen, slot -> !slot.hasItem()) : null;
                if (from == null || (mood == Mood.SHUFFLE && to == null)) set(Mood.WALK, 3000);
                else moodUntil += 7000;
            }
            case EAT -> {
                from = pickSlot(screen, slot -> slot.hasItem() && slot.getItem().has(DataComponents.FOOD));
                if (from == null) set(Mood.SIT, 3000);
                else moodUntil += 5000;
            }
            case TALK -> {
                if (all.size() < 2) {
                    set(Mood.WAVE, 2500);
                } else {
                    Chibi other = all.get(RANDOM.nextInt(all.size()));
                    if (other == this) other = all.get((all.indexOf(this) + 1) % all.size());
                    partner = other;
                    moodUntil += 5000;
                }
            }
            default -> { }
        }
    }

    // ---------- общие сценки ----------

    private static boolean has(Predicate<ItemStack> wanted) {
        var inventory = Minecraft.getInstance().player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (!stack.isEmpty() && wanted.test(stack)) return true;
        }
        return false;
    }

    /** Хоровод только с 20 декабря по 8 января */
    private static boolean holidays() {
        LocalDate today = LocalDate.now();
        return (today.getMonthValue() == 12 && today.getDayOfMonth() >= 20)
                || (today.getMonthValue() == 1 && today.getDayOfMonth() <= 8);
    }

    private static void chooseScene(int count, long now) {
        if (now < sceneUntil) return;
        scene = Scene.NONE;
        if (now < nextScene) return;
        List<Scene> possible = new ArrayList<>();
        if (count >= 2 && holidays() && has(st -> st.is(ItemTags.SAPLINGS))) possible.add(Scene.ROUND);
        if (has(st -> st.is(Items.SNOW_BLOCK)) && has(st -> st.is(Items.PUMPKIN) || st.is(Items.CARVED_PUMPKIN))) {
            possible.add(Scene.SNOWMAN);
        }
        if (count >= 2 && has(st -> st.is(Items.CAMPFIRE))) possible.add(Scene.CAMPFIRE);
        nextScene = now + 25000;
        if (possible.isEmpty()) return;
        scene = possible.get(RANDOM.nextInt(possible.size()));
        sceneStart = now;
        sceneUntil = now + 12000;
    }

    private static void drawScene(GuiGraphics g, int cx, int cy, int s, long now) {
        if (scene == Scene.ROUND) { // ёлочка в середине
            g.fill(cx - s, cy - 4 * s, cx + s, cy, 0xFF7F5539);
            for (int tier = 0; tier < 3; tier++) {
                for (int row = 0; row < 6 * s; row++) {
                    int half = row * (7 - tier) / 6;
                    int top = cy - (18 - tier * 0) * s + tier * 4 * s;
                    g.fill(cx - half, top + row, cx + half, top + row + 1, 0xFF15803D);
                }
            }
            for (int i = 0; i < 6; i++) {
                int color = (now / 300 + i) % 2 == 0 ? 0xFFFACC15 : 0xFFEF4444;
                int lx = cx + (i % 2 == 0 ? -1 : 1) * (1 + i / 2) * s;
                int ly = cy - (14 - i * 2) * s;
                g.fill(lx, ly, lx + s, ly + s, color);
            }
        } else if (scene == Scene.SNOWMAN) { // растёт по частям
            long age = now - sceneStart;
            if (age > 1500) Theme.circle(g, cx, cy - 6 * s, 6 * s, 0xFFF1F5F9);
            if (age > 3500) Theme.circle(g, cx, cy - 14 * s, 4 * s, 0xFFFFFFFF);
            if (age > 5500) g.renderItem(new ItemStack(Items.CARVED_PUMPKIN), cx - 8, cy - 22 * s - 4);
        } else if (scene == Scene.CAMPFIRE) {
            g.renderItem(new ItemStack(Items.CAMPFIRE), cx - 8, cy - 16);
        }
    }

    // ---------- отрисовка ----------

    private record Face(double ox, double oy, double ux, double uy, double vx, double vy, double depth,
                        int u, int v, int uw, int vh, int color, int tint) {}

    static void draw(GuiGraphics g, Config config, AbstractContainerScreen<?> screen, int mouseX, int mouseY) {
        if (!config.chibi || Minecraft.getInstance().player == null) return;
        List<Chibi> all = actors(config);
        int s = config.chibiSize;
        long now = System.currentTimeMillis();
        chooseScene(all.size(), now);
        int cx = screen.width / 2, cy = screen.height - 6;

        for (int i = 0; i < all.size(); i++) all.get(i).update(config, screen, all, i, mouseX, mouseY, now);
        List<Chibi> order = new ArrayList<>(all);
        order.sort(Comparator.comparingDouble(c -> c.y));
        boolean sceneDrawn = scene == Scene.NONE;
        for (Chibi c : order) {
            if (!sceneDrawn && c.y >= cy) {
                drawScene(g, cx, cy, s, now);
                sceneDrawn = true;
            }
            c.render(g, config, screen, mouseX, now);
        }
        if (!sceneDrawn) drawScene(g, cx, cy, s, now);
    }

    private boolean walk(double gx, double gy, double speed, double dt) {
        double dx = gx - x, dy = gy - y, dist = Math.hypot(dx, dy);
        if (dist <= 2) return true;
        double step = Math.min(dist, speed * dt);
        x += dx / dist * step;
        y += dy / dist * step;
        vx = dx / dist * speed;
        vy = dy / dist * speed;
        return false;
    }

    private void update(Config config, AbstractContainerScreen<?> screen, List<Chibi> all, int index,
                        int mouseX, int mouseY, long now) {
        int s = config.chibiSize;
        ContainerAccessor box = (ContainerAccessor) screen;
        double dt = Math.min(50, now - last) / 1000.0;
        last = now;
        if (x < 0) {
            x = 12 * s + RANDOM.nextInt(Math.max(1, screen.width - 24 * s));
            y = screen.height - 4;
        }

        if (drag == this) {
            if (Math.hypot(mouseX - pressX, mouseY - pressY) > 4) moved = true;
            if (moved) {
                double nx = mouseX, ny = mouseY + 20 * s;
                if (dt > 0) { // запоминаем скорость руки для раскачивания и броска
                    vx = vx * 0.7 + (nx - x) / dt * 0.3;
                    vy = vy * 0.7 + (ny - y) / dt * 0.3;
                }
                x = nx;
                y = ny;
                mood = Mood.IDLE;
                moodUntil = now + 2000;
                from = to = null;
            }
            return;
        }

        if (mood == Mood.FLY) {
            vy += 700 * dt;
            x += vx * dt;
            y += vy * dt;
            spin += vx * dt / 40;
            if (x < 7 * s || x > screen.width - 7 * s) vx = -vx * 0.6;
            if (y < 21 * s) vy = Math.abs(vy) * 0.6;
            if (y >= screen.height - 2) {
                y = screen.height - 2;
                vy = -Math.abs(vy) * 0.45;
                vx *= 0.7;
                if (Math.abs(vy) < 40) {
                    spin = 0;
                    set(Mood.DIZZY, 2000);
                }
            }
            if (now > moodUntil) set(Mood.DIZZY, 2000);
        } else if (scene != Scene.NONE) {
            int cx = screen.width / 2, cy = screen.height - 6;
            double turn = scene == Scene.CAMPFIRE ? 0 : (now - sceneStart) / 1500.0;
            double angle = turn + 2 * Math.PI * index / all.size();
            double radius = (14 + all.size()) * s;
            walk(cx + Math.cos(angle) * radius, cy + Math.sin(angle) * 4 * s, 90, dt);
        } else {
            if (now > moodUntil) next(config, screen, all);
            switch (mood) {
                case WALK -> {
                    if (walk(tx, ty, 55, dt)) tx = 8 * s + RANDOM.nextInt(Math.max(1, screen.width - 16 * s));
                }
                case CHASE -> walk(mouseX, mouseY + 12 * s, 100, dt);
                case CLIMB -> {
                    if (Math.abs(tx - x) > 2) {
                        walk(tx, y, 55, dt);
                    } else if (walk(x, ty, 30, dt)) {
                        set(Mood.SIT, 4000);
                    }
                }
                case STEAL, EAT, SHUFFLE -> {
                    Slot goal = stage == 0 ? from : to;
                    if (goal != null) {
                        boolean there = walk(box.modhelper$left() + goal.x + 8, box.modhelper$top() + goal.y + 16 + 6 * s, 75, dt);
                        if (there && stage == 0) {
                            if (!from.hasItem()) {
                                set(Mood.IDLE, 1500);
                            } else {
                                item = from.getItem().copy();
                                stage = 1;
                                if (mood == Mood.STEAL) {
                                    tx = 10 * s + RANDOM.nextInt(Math.max(1, screen.width - 20 * s));
                                    ty = screen.height - 4;
                                }
                            }
                        } else if (there && stage == 1 && mood == Mood.SHUFFLE) {
                            stage = 2;
                            moodUntil = now + 2500;
                        }
                    }
                    if (mood == Mood.STEAL && stage == 1) walk(tx, ty, 75, dt);
                }
                case TALK -> {
                    if (partner != null) walk(partner.x + (x < partner.x ? -13 * s : 13 * s), partner.y, 60, dt);
                }
                default -> { }
            }
        }
        x = Math.max(7 * s, Math.min(screen.width - 7 * s, x));
        y = Math.max(21 * s, Math.min(screen.height - 1, y));
    }

    /** Свой файл → скин с сервера → скачанный по нику → стандартный */
    private Skins.Look skin() {
        Minecraft client = Minecraft.getInstance();
        boolean me = look.nick.isBlank();
        String name = me ? client.getUser().getName() : look.nick;
        Skins.Look found = Skins.get(name);
        if (found != null && found.local()) return found;
        PlayerInfo info = client.getConnection() == null ? null : client.getConnection().getPlayerInfo(name);
        boolean real = me ? client.player.getGameProfile().properties().containsKey("textures")
                : info != null && info.getProfile().properties().containsKey("textures");
        if (!real && found != null) return found;
        PlayerSkin server = me ? client.player.getSkin()
                : info != null ? info.getSkin() : DefaultPlayerSkin.get(new UUID(0, name.hashCode()));
        return new Skins.Look(server.body().texturePath(), server.model() == PlayerModelType.SLIM, false);
    }

    private void render(GuiGraphics g, Config config, AbstractContainerScreen<?> screen, int mouseX, long now) {
        Minecraft client = Minecraft.getInstance();
        ContainerAccessor box = (ContainerAccessor) screen;
        int s = config.chibiSize;
        boolean dragged = drag == this && moved;
        boolean walking = !dragged && mood != Mood.FLY && (scene != Scene.NONE && scene != Scene.CAMPFIRE
                || mood == Mood.WALK || mood == Mood.CHASE || mood == Mood.CLIMB
                || (mood == Mood.STEAL && stage < 2) || (mood == Mood.SHUFFLE && stage < 2) || (mood == Mood.EAT && stage == 0));

        // украденное и переложенное: только картинка поверх слотов
        if (from != null && stage >= 1 && (mood == Mood.STEAL || mood == Mood.SHUFFLE)) {
            int sx = box.modhelper$left() + from.x, sy = box.modhelper$top() + from.y;
            g.fill(sx, sy, sx + 16, sy + 16, 0xFF8B8B8B);
        }
        if (to != null && stage == 2) g.renderItem(item, box.modhelper$left() + to.x, box.modhelper$top() + to.y);

        double yaw = Math.max(-0.6, Math.min(0.6, (mouseX - x) / 120.0));
        double legR = 0, legL = 0, armR = 0, armL = 0, roll = 0, lift = 0, nod = 0;
        double swing = Math.sin(now / 110.0);
        if (walking) {
            yaw = mood == Mood.CLIMB && Math.abs(tx - x) <= 2 ? Math.PI : Math.signum(vx) * 1.1;
            legR = swing * 0.8;
            legL = -swing * 0.8;
            armR = -swing * 0.6;
            armL = swing * 0.6;
        }
        double since = now - moodStart;
        if (scene == Scene.ROUND) {
            armR = armL = 1.6;
        } else if (scene == Scene.CAMPFIRE) {
            legR = legL = 1.5;
            lift = -5;
            yaw = x < screen.width / 2.0 ? 0.9 : -0.9;
            armR = armL = 1.2;
        } else if (scene == Scene.NONE) {
            switch (mood) {
                case SIT, SLEEP -> {
                    legR = legL = 1.5;
                    lift = -5;
                    nod = mood == Mood.SLEEP ? 0.35 : 0;
                }
                case WAVE, TALK -> roll = 2.6 + Math.sin(now / 90.0) * 0.4;
                case JUMP -> {
                    lift = Math.abs(Math.sin(now / 180.0)) * 8;
                    armR = armL = 3.0;
                }
                case DANCE -> {
                    yaw = now / 160.0;
                    lift = Math.abs(Math.sin(now / 120.0)) * 3;
                    armR = 2.8 + swing * 0.4;
                    armL = 2.8 - swing * 0.4;
                }
                case FLIP -> lift = since < 900 ? Math.sin(Math.PI * since / 900) * 14 : 0;
                case STEAL -> {
                    if (stage == 1) armR = armL = 2.9;
                }
                case SHUFFLE -> {
                    if (stage == 1) armR = armL = 2.9;
                }
                case HURT, DIZZY -> {
                    yaw = Math.sin(now / (mood == Mood.HURT ? 40.0 : 150.0)) * 0.5;
                    armR = armL = -0.6;
                    nod = -0.25;
                }
                case HAPPY -> nod = 0.2;
                case EAT -> {
                    if (stage == 1) {
                        armR = 2.0 + Math.sin(now / 80.0) * 0.3;
                        nod = 0.15 + Math.sin(now / 80.0) * 0.1;
                    }
                }
                case HOLD -> armR = 1.5 + Math.sin(now / 200.0) * 0.5;
                default -> { }
            }
        }
        if (dragged || mood == Mood.FLY) {
            armR = armL = 2.8;
            legR = swing * 0.5;
            legL = -swing * 0.5;
        }
        double base = y - lift * s;
        double angle = 0;
        if (dragged) angle = Math.max(-0.9, Math.min(0.9, -vx / 500)) + Math.sin(now / 130.0) * 0.12;
        else if (mood == Mood.FLY) angle = spin;
        else if (mood == Mood.FLIP && since < 900) angle = 2 * Math.PI * since / 900;
        tilt = angle;
        tiltX = x;
        tiltY = base - (dragged ? 20 : 11) * s;

        Theme.circle(g, (int) x, (int) y, 3 * s, 0x40000000);
        figure(g, look, skin(), x, base, s, yaw, legR, legL, armR, armL, roll, nod);
        tilt = 0;

        if (!item.isEmpty()) {
            if ((mood == Mood.STEAL || mood == Mood.SHUFFLE) && stage == 1) g.renderItem(item, (int) x - 8, (int) (base - 29 * s));
            if ((mood == Mood.EAT && stage == 1) || mood == Mood.HOLD) g.renderItem(item, (int) (x - 9 * s - 8), (int) (base - 10 * s));
        }
        int top = (int) (base - 24 * s);
        boolean named = config.chibiNames;
        if (named) label(g, client, look.nick.isBlank() ? client.getUser().getName() : look.nick, top - 1, 0xFFDDDDDD);
        String text = speech(now);
        if (text != null) label(g, client, text, top - (named ? 11 : 1), 0xFFFFE066);
    }

    private void label(GuiGraphics g, Minecraft client, String text, int top, int color) {
        g.drawString(client.font, text, (int) x - client.font.width(text) / 2, Math.max(1, top), color);
    }

    private String speech(long now) {
        if (scene == Scene.ROUND) return "♪ ♫";
        if (scene == Scene.SNOWMAN) return now / 900 % 2 == 0 ? "лепим!" : null;
        if (scene == Scene.CAMPFIRE) return now / 1500 % 2 == 0 ? "тепло ♥" : null;
        String[][] talk = {{"ахаха!", "давай играть!", "ура!"}, {"спать хочу...", "зеваю", "потом..."},
                {"а поесть?", "вкусно бы", "ням!"}, {"что в кармане?", "хе-хе", "это моё"},
                {"побежали!", "скучно!", "смотри как могу"}, {"а ты знал?", "слушай!", "ну и вот..."}};
        return switch (mood) {
            case SLEEP -> now / 500 % 2 == 0 ? "z" : "zZ";
            case HAPPY -> "♥ ^_^ ♥";
            case DANCE -> "♪ ♫";
            case HURT -> hits >= 3 ? ">:(" : "T_T";
            case DIZZY -> "@_@";
            case FLY -> "ааа!";
            case EAT -> stage == 1 ? "ням ♥" : null;
            case HOLD -> "о_О ?";
            case STEAL -> stage == 1 ? "хе-хе ☺" : null;
            case CHASE -> "!";
            case WAVE -> "привет!";
            // говорят по очереди
            case TALK -> partner != null && (now / 1600 + System.identityHashCode(this) % 2) % 2 == 0
                    ? talk[character(look) - 1][(int) (now / 3200 % 3)] : null;
            default -> null;
        };
    }

    /** Неподвижная фигурка для гардероба */
    static void preview(GuiGraphics g, Config.Buddy look, int x, int y, int s) {
        Chibi c = ACTORS.computeIfAbsent(look, Chibi::new);
        long now = System.currentTimeMillis();
        figure(g, look, c.skin(), x, y, s, Math.sin(now / 900.0) * 0.8, 0, 0, 0, 0, 0, 0);
    }

    private static void figure(GuiGraphics g, Config.Buddy look, Skins.Look skinData, double foot, double base, int s,
                               double yaw, double legR, double legL, double armR, double armL, double roll, double nod) {
        boolean slim = skinData.slim();
        double aw = slim ? 1.9 : 2.5;
        int au = slim ? 3 : 4;
        double flat = 1;
        List<Face> faces = new ArrayList<>();
        for (int layer = 0; layer < 2; layer++) {
            double grow = layer * 0.25;
            boolean o = layer == 1;
            limb(faces, foot, base, s, yaw, flat, -3.5, -6, 3.5, 6, 3, grow, 0, o ? 32 : 16, 4, 12, -6, 0, legR, 0);
            limb(faces, foot, base, s, yaw, flat, 0, -6, 3.5, 6, 3, grow, o ? 0 : 16, 48, 4, 12, -6, 0, legL, 0);
            limb(faces, foot, base, s, yaw, flat, -3.5, -12, 7, 6, 3, grow, 16, o ? 32 : 16, 8, 12, 0, 0, 0, 0);
            limb(faces, foot, base, s, yaw, flat, -3.5 - aw, -12, aw, 6.5, 3, grow, 40, o ? 32 : 16, au, 12, -11, -3.5, armR, -roll);
            limb(faces, foot, base, s, yaw, flat, 3.5, -12, aw, 6.5, 3, grow, o ? 48 : 32, 48, au, 12, -11, 3.5, armL, 0);
        }
        int shirt = SHIRT_COLORS[Math.floorMod(look.shirt, SHIRT_COLORS.length)];
        if (shirt != 0) block(faces, foot, base, s, yaw, -4, -12, -2, 8, 6, 4, shirt);
        int scarf = SCARF_COLORS[Math.floorMod(look.scarf, SCARF_COLORS.length)];
        if (scarf != 0) {
            block(faces, foot, base, s, yaw, -4.2, -12.3, -2.4, 8.4, 1.6, 4.8, scarf);
            block(faces, foot, base, s, yaw, 1, -11, 2, 2, 4, 0.8, scarf);
        }
        double headY = -20.5 + nod * 3;
        cube(faces, foot, base, s, yaw, -4.5, headY, -4.5, 9, 9, 9, 0, 0, 8, 8, 8, 0, 0, 0, 0, 0);
        cube(faces, foot, base, s, yaw, -4.9, headY - 0.4, -4.9, 9.8, 9.8, 9.8, 32, 0, 8, 8, 8, 0, 0, 0, 0, 0);
        hat(faces, look.hat, foot, base, s, yaw, headY);
        faces.sort(Comparator.comparingDouble(Face::depth));

        Identifier texture = skinData.texture();
        for (Face f : faces) {
            g.pose().pushMatrix();
            g.pose().mul(new Matrix3x2f(
                    (float) (f.ux / f.uw), (float) (f.uy / f.uw),
                    (float) (f.vx / f.vh), (float) (f.vy / f.vh),
                    (float) f.ox, (float) f.oy));
            if (f.color == 0) {
                g.blit(RenderPipelines.GUI_TEXTURED, texture, 0, 0, f.u, f.v, f.uw, f.vh, f.uw, f.vh, 64, 64, f.tint);
            } else {
                g.fill(0, 0, f.uw, f.vh, f.color);
            }
            g.pose().popMatrix();
        }
    }

    private static void limb(List<Face> out, double sx, double sy, int s, double yaw, double flat,
                             double x0, double y0, double w, double h, double d, double grow,
                             int u, int v, int tw, int th, double pivotY, double pivotX, double swing, double roll) {
        cube(out, sx, sy, s, yaw, x0 - grow, y0 - grow, (-d / 2 - grow) * flat,
                w + 2 * grow, h + 2 * grow, (d + 2 * grow) * flat, u, v, tw, th, 4, pivotY, pivotX, swing, roll, 0);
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
        double px = t[0] + fx * t[2], py = t[1] + (ry + fz * 0.2) * t[2];
        // наклон всей фигурки: раскачивание, полёт, сальто
        double tc = Math.cos(tilt), ts = Math.sin(tilt), ox = px - tiltX, oy = py - tiltY;
        return new double[]{tiltX + ox * tc - oy * ts, tiltY + ox * ts + oy * tc, fz};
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
