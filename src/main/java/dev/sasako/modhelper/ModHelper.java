package dev.sasako.modhelper;

import com.mojang.blaze3d.platform.InputConstants;
import dev.sasako.modhelper.mixin.ChatAccessor;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.multiplayer.PlayerInfo;
import java.util.regex.Matcher;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Util;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import java.net.URI;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.world.entity.player.Player;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

public class ModHelper implements ClientModInitializer {
    private static final Pattern SPEC = Pattern.compile("(?<![\\p{L}\\p{N}_])(спек|spec)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    static final String[] IDS = {"pin", "vanish", "kick", "tempmute", "tempwarn", "ban", "fly", "tp", "guide", "settings"};
    private static final String[] CHAT_IDS = {"pin", "vanish", "kick", "tempmute", "tempwarn", "ban", "fly", "guide", "hints"};
    /** Кнопки над чатом: стрелки клавиатуры их пропускают (см. mixin/NoArrowFocus) */
    public static final Set<Object> NO_FOCUS = Collections.newSetFromMap(new WeakHashMap<>());
    public static boolean hideHints;
    KeyMapping menuKey;
    private String clickedLine = "";
    /** Объявления о наказаниях: на них не звеним */
    private static final Pattern PUNISH = Pattern.compile(
            "(забанил|забанен|замутил|замучен|заблокировал|кикнул|предупредил|выдал[аи]? (бан|мут|варн|пред)|\\b(banned|muted|warned|kicked)\\b)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    /** Куски текста закрепа, кто бы его ни отправил */
    private static final String[] PIN_PARTS = {"не хочет начинать пвп", "задержка дуэлей как", "лезьте на прицел"};
    private Config config;
    private final List<Pattern> patterns = new ArrayList<>();
    private String lastSent = "";
    private long lastSentAt, lastDing;

    private record Action(KeyMapping key, Runnable run) {}
    private final List<Action> actions = new ArrayList<>();

    @Override
    public void onInitializeClient() {
        config = Config.load();
        hideHints = !config.showHints;
        for (String w : config.words) {
            boolean prefix = w.endsWith("*");
            String body = Pattern.quote(prefix ? w.substring(0, w.length() - 1) : w);
            String end = prefix ? "" : "(?![\\p{L}\\p{N}_])";
            patterns.add(Pattern.compile("(?<![\\p{L}\\p{N}_])" + body + end,
                    Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE));
        }

        KeyMapping.Category category = KeyMapping.Category.register(
                Identifier.fromNamespaceAndPath("modhelper", "main"));

        add(category, "pin", GLFW.GLFW_KEY_KP_1, this::pin);
        add(category, "vanish", GLFW.GLFW_KEY_KP_3,
                () -> send(config.vanish));
        add(category, "kick", GLFW.GLFW_KEY_KP_4, () -> open(config.kick));
        add(category, "tempmute", GLFW.GLFW_KEY_KP_5, () -> open(config.tempmute));
        add(category, "tempwarn", GLFW.GLFW_KEY_KP_6, () -> open(config.tempwarn));

        add(category, "fly", GLFW.GLFW_KEY_KP_7, () -> send(config.fly));
        add(category, "tp", GLFW.GLFW_KEY_KP_9, () -> open(config.tp));

        add(category, "ban", GLFW.GLFW_KEY_UNKNOWN, () -> open(config.ban));
        add(category, "guide", GLFW.GLFW_KEY_UNKNOWN,
                () -> Util.getPlatform().openUri(URI.create(config.guide)));
        add(category, "settings", GLFW.GLFW_KEY_O,
                () -> Minecraft.getInstance().setScreen(new SettingsScreen(this, config)));

        add(category, "reply", GLFW.GLFW_KEY_Y, () -> {
            if (Extras.lastPm != null) prefill("/msg " + Extras.lastPm + " ");
        });
        add(category, "hints", GLFW.GLFW_KEY_UNKNOWN, this::toggleHints);

        menuKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.modhelper.menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, category));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menuKey.consumeClick()) {
                if (client.player != null && client.screen == null) {
                    String nick = client.crosshairPickEntity instanceof Player p ? p.getScoreboardName() : null;
                    client.setScreen(new RadialScreen(this, config, nick));
                }
            }
            tickPin(client);
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            for (Action a : actions) {
                while (a.key().consumeClick()) {
                    if (client.player != null && client.screen == null) a.run().run();
                }
            }
        });

        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("modhelper", "popups"),
                (graphics, tick) -> Popups.draw(graphics, config));
        ClientTickEvents.END_CLIENT_TICK.register(this::watchNicks);
        // по желанию прячем объявления о наказаниях из чата
        ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) ->
                overlay || !config.hidePunish || !PUNISH.matcher(message.getString()).find());

        // Кнопки над строкой чата
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (screen instanceof AbstractContainerScreen<?>) {
                ScreenEvents.afterRender(screen).register((s, graphics, mouseX, mouseY, delta) ->
                        Chibi.draw(graphics, config, (AbstractContainerScreen<?>) screen, mouseX, mouseY));
                Chibi.reset();
                boolean[] taken = {false};
                ScreenMouseEvents.allowMouseClick(screen).register((s, click) -> {
                    taken[0] = Chibi.press(config, click.x(), click.y(), click.button());
                    return !taken[0];
                });
                // отпускание тоже забираем, иначе предмет с курсора может выпасть на землю
                ScreenMouseEvents.allowMouseRelease(screen).register((s, click) -> {
                    boolean mine = taken[0];
                    if (mine) Chibi.release(config, (AbstractContainerScreen<?>) screen);
                    taken[0] = false;
                    return !mine;
                });
            }
            if (!(screen instanceof ChatScreen)) return;
            addButtons(screen, width, height);
            addReply(screen, height);
            ScreenMouseEvents.allowMouseClick(screen).register((s, click) -> {
                if (click.button() != GLFW.GLFW_MOUSE_BUTTON_RIGHT) return true;
                String nick = nickAt(click.x(), click.y(), height);
                if (nick == null) return true;
                client.setScreen(new ActionScreen(this, config, nick, clickedLine));
                return false;
            });
        });

        // Запоминаем свои сообщения, чтобы не дзинькать на самого себя
        ClientSendMessageEvents.CHAT.register(message -> {
            lastSent = message.startsWith("!") ? message.substring(1) : message;
            lastSentAt = System.currentTimeMillis();
        });

        ClientReceiveMessageEvents.CHAT.register((message, signed, sender, params, time) -> {
            Player me = Minecraft.getInstance().player;
            if (sender != null && me != null && sender.id().equals(me.getUUID())) return;
            check(message.getString());
        });
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) check(message.getString());
        });
    }

    private final Set<String> seenNicks = new java.util.HashSet<>();
    private int nickTicks;

    /** Раз в секунду ищем среди зашедших ники с 1488 или svo */
    private void watchNicks(Minecraft client) {
        if (client.getConnection() == null) {
            seenNicks.clear();
            return;
        }
        if (++nickTicks < 20) return;
        nickTicks = 0;
        Set<String> online = new java.util.HashSet<>();
        for (PlayerInfo info : client.getConnection().getOnlinePlayers()) {
            String name = info.getProfile().name();
            online.add(name);
            if (!config.joinAlert || seenNicks.contains(name)) continue;
            String lower = name.toLowerCase();
            if (config.badNicks.stream().anyMatch(bad -> lower.contains(bad.toLowerCase()))) {
                Popups.add(config, "Подозрительный ник зашёл", name);
                playDing(false);
            }
        }
        seenNicks.clear();
        seenNicks.addAll(online);
    }

    private void add(KeyMapping.Category category, String name, int code, Runnable run) {
        KeyMapping key = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.modhelper." + name, InputConstants.Type.KEYSYM, code, category));
        actions.add(new Action(key, run));
    }

    private String pendingPin;
    private int pinTicks;

    /** Одна кнопка: обе части уходят сами, вторая с паузой (в одну строку чата не влезают) */
    private void pin() {
        Minecraft client = Minecraft.getInstance();
        if (pendingPin != null) return;
        client.player.connection.sendChat(config.remind1);
        pendingPin = config.remind2;
        pinTicks = config.pinDelaySeconds * 20;
        client.setScreen(null);
    }

    private void tickPin(Minecraft client) {
        if (pendingPin == null) return;
        if (client.player == null) {
            pendingPin = null;
        } else if (--pinTicks <= 0) {
            client.player.connection.sendChat(pendingPin);
            pendingPin = null;
        }
    }

    /** test = проиграть даже при выключенном звуке (кнопка «Проверить») */
    void playDing(boolean test) {
        if (!config.soundOn && !test) return;
        if (config.soundType == 4 && CustomSound.play(config.soundVolume)) return;
        SoundEvent sound = switch (config.soundType) {
            case 1 -> SoundEvents.NOTE_BLOCK_BELL.value();
            case 2 -> SoundEvents.NOTE_BLOCK_PLING.value();
            case 3 -> SoundEvents.PLAYER_LEVELUP;
            default -> SoundEvents.EXPERIENCE_ORB_PICKUP;
        };
        Minecraft.getInstance().getSoundManager().play(
                SimpleSoundInstance.forUI(sound, 1.0f, config.soundVolume / 100f));
    }

    /** Скрыть или показать список подсказок команд в чате */
    private void toggleHints() {
        Minecraft client = Minecraft.getInstance();
        config.showHints = !config.showHints;
        config.save();
        hideHints = !config.showHints;
        Screen screen = client.screen;
        if (screen instanceof ChatScreen) { // открываем чат заново с тем же текстом
            for (AbstractWidget widget : Screens.getButtons(screen)) {
                if (widget instanceof EditBox box) {
                    prefill(box.getValue());
                    return;
                }
            }
        }
    }

    Runnable action(String name) {
        for (Action a : actions) {
            if (a.key().getName().equals("key.modhelper." + name)) return a.run();
        }
        throw new IllegalArgumentException(name);
    }

    private void addButtons(Screen screen, int width, int height) {
        List<Wheel.Entry> row = ChatRow.visible(this, config);
        if (row.isEmpty()) return;
        int w = Math.min(60, (width - 4) / row.size() - 2);
        for (int i = 0; i < row.size(); i++) {
            Runnable run = row.get(i).run();
            StyledButton button = new StyledButton(2 + i * (w + 2), height - 30, w, 14, row.get(i).label(), config, () -> {
                run.run();
                // возвращаем курсор в строку чата, чтобы Enter не нажимал кнопку
                for (AbstractWidget widget : Screens.getButtons(screen)) {
                    if (widget instanceof EditBox box) screen.setFocused(box);
                }
            });
            NO_FOCUS.add(button);
            Screens.getButtons(screen).add(button);
        }
    }

    /** Над кнопками: ответить на последнее личное сообщение и принять присланного чибика */
    private void addReply(Screen screen, int height) {
        if (Extras.lastPm != null) {
            String nick = Extras.lastPm;
            extra(screen, new StyledButton(2, height - 46, 130, 14, "↩ Ответить " + nick, config,
                    () -> prefill("/msg " + nick + " ")));
        }
        if (Extras.offered != null) {
            extra(screen, new StyledButton(136, height - 46, 130, 14, "Принять чибика " + Extras.offered.nick, config, () -> {
                if (Extras.offered != null) config.buddies.add(Extras.offered);
                Extras.offered = null;
                config.save();
                Popups.add(config, "Чибик добавлен", "Открой инвентарь");
            }));
        }
    }

    private void extra(Screen screen, StyledButton button) {
        NO_FOCUS.add(button);
        Screens.getButtons(screen).add(button);
    }

    void send(String command) {
        Minecraft client = Minecraft.getInstance();
        client.player.connection.sendCommand(command.startsWith("/") ? command.substring(1) : command);
        client.setScreen(null);
    }

    void prefill(String text) {
        Minecraft.getInstance().setScreen(new PrefillChat(text, text.length()));
    }

    /** Ник онлайн-игрока в той строке чата, по которой кликнули */
    private String nickAt(double x, double y, int height) {
        Minecraft client = Minecraft.getInstance();
        ChatAccessor chat = (ChatAccessor) client.gui.getChat();
        double scale = client.options.chatScale().get();
        int lineHeight = (int) (9.0 * (client.options.chatLineSpacing().get() + 1.0));
        double fromBottom = height - 40 - y;
        if (fromBottom < 0 || scale <= 0) return null;
        int index = (int) (fromBottom / (scale * lineHeight)) + chat.modhelper$scroll();
        if (index >= chat.modhelper$lines().size()) return null;

        StringBuilder line = new StringBuilder();
        chat.modhelper$lines().get(index).content().accept((i, style, codePoint) -> {
            line.appendCodePoint(codePoint);
            return true;
        });

        clickedLine = line.toString();
        String best = null;
        int bestAt = Integer.MAX_VALUE;
        for (PlayerInfo info : client.getConnection().getOnlinePlayers()) {
            String name = info.getProfile().name();
            if (name.equals(client.player.getScoreboardName()) || !name.matches("[A-Za-z0-9_]{3,16}")) continue;
            Matcher m = Pattern.compile("(?<![A-Za-z0-9_])" + name + "(?![A-Za-z0-9_])").matcher(line);
            if (m.find() && m.start() < bestAt) {
                best = name;
                bestAt = m.start();
            }
        }
        return best;
    }

    /** Ник, уже набранный в открытом чате (если там только он) */
    private String typedNick(Screen screen) {
        if (screen instanceof RadialScreen radial) return radial.nick;
        if (screen instanceof ChatScreen) {
            for (AbstractWidget widget : Screens.getButtons(screen)) {
                if (widget instanceof EditBox box && box.getValue().trim().matches("[A-Za-z0-9_]{3,16}")) {
                    return box.getValue().trim();
                }
            }
        }
        return null;
    }

    /** {nick} берётся из игрока под прицелом, иначе курсор встаёт на место ника */
    void open(String template) {
        Minecraft client = Minecraft.getInstance();
        String text = Extras.fill(template);
        int cursor = text.length();
        int at = text.indexOf("{nick}");
        if (at >= 0) {
            String nick = typedNick(client.screen);
            if (nick == null && client.crosshairPickEntity instanceof Player target) {
                nick = target.getScoreboardName();
            }
            if (nick != null) {
                text = text.replace("{nick}", nick);
                cursor = text.length();
            } else {
                text = text.replace("{nick}", "");
                cursor = at;
            }
        }
        client.setScreen(new PrefillChat(text, cursor));
    }

    private void check(String full) {
        Config.Buddy shared = Extras.parse(full);
        if (shared != null) {
            if (!shared.nick.equals(Minecraft.getInstance().getUser().getName())) {
                Extras.offered = shared;
                Popups.add(config, "Тебе прислали чибика", "Открой чат, чтобы принять");
            }
            return;
        }
        String sender = Extras.privateSender(config, full);
        if (sender != null && !sender.equals(Minecraft.getInstance().getUser().getName())) {
            Extras.lastPm = sender;
            Popups.add(config, "ЛС от " + sender, "Открой чат и нажми «Ответить»");
            playDing(false);
            return;
        }
        if (PUNISH.matcher(full).find()) return;
        String lower = full.toLowerCase();
        for (String part : PIN_PARTS) {
            if (lower.contains(part)) return;
        }

        long now = System.currentTimeMillis();
        if (!lastSent.isEmpty() && now - lastSentAt < 5000 && full.contains(lastSent)) return;

        // Ищем только в тексте сообщения, чтобы префиксы [Хелпер]/[Модер] не звенели
        String text = full;
        for (int i = 0; i < full.length(); i++) {
            if (":»➜›→".indexOf(full.charAt(i)) >= 0) {
                text = full.substring(i + 1);
                break;
            }
        }

        if (now - lastDing < 1000) return;

        // «спек» в чате: уведомление в углу экрана и дзинь
        if (config.alertSpec && SPEC.matcher(text).find()) {
            lastDing = now;
            Minecraft client = Minecraft.getInstance();
            Popups.add(config, "Просят спек", full);
                playDing(false);
            return;
        }
        for (Config.Extra e : config.extra) {
            if (config.alertExtra && text.toLowerCase().contains(e.word().toLowerCase())) {
                lastDing = now;
                Popups.add(config, e.title(), full);
                playDing(false);
                return;
            }
        }
        for (Pattern p : patterns) {
            if (config.alertWords && p.matcher(text).find()) {
                lastDing = now;
                Popups.add(config, "Упоминание", full);
                playDing(false);
                return;
            }
        }
    }
}
