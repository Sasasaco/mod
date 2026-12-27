package dev.sasako.modhelper;

import com.mojang.blaze3d.platform.InputConstants;
import dev.sasako.modhelper.mixin.ChatAccessor;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.gui.screen().v1.ScreenMouseEvents;
import net.minecraft.client.multiplayer.PlayerInfo;
import java.util.regex.Matcher;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.gui.screen().v1.ScreenEvents;
import net.fabricmc.fabric.api.client.gui.screen().v1.Screens;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

public class ModHelper implements ClientModInitializer {
    private static final Pattern SPEC = Pattern.compile("(?<![\\p{L}\\p{N}_])(спек|spec)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    static final String[] IDS = {"pin", "vanish", "kick", "tempmute", "tempwarn", "fly", "tp"};
    private Config config;
    private final List<Pattern> patterns = new ArrayList<>();
    private String lastSent = "";
    private long lastSentAt, lastDing;

    private record Action(KeyMapping key, Runnable run) {}
    private final List<Action> actions = new ArrayList<>();

    @Override
    public void onInitializeClient() {
        config = Config.load();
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

        KeyMapping menuKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.modhelper.menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, category));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menuKey.consumeClick()) {
                if (client.player != null && client.gui.screen() == null) {
                    String nick = client.crosshairPickEntity instanceof Player p ? p.getScoreboardName() : null;
                    client.gui.setScreen(new RadialScreen(this, nick));
                }
            }
            tickPin(client);
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            for (Action a : actions) {
                while (a.key().consumeClick()) {
                    if (client.player != null && client.gui.screen() == null) a.run().run();
                }
            }
        });

        // Кнопки над строкой чата
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!(screen instanceof ChatScreen)) return;
            addButtons(screen, width, height);
            ScreenMouseEvents.allowMouseClick(screen).register((s, click) -> {
                if (click.button() != GLFW.GLFW_MOUSE_BUTTON_RIGHT) return true;
                String nick = nickAt(click.x(), click.y(), height);
                if (nick == null) return true;
                client.gui.setScreen(new ActionScreen(this, config, nick));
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

    private void add(KeyMapping.Category category, String name, int code, Runnable run) {
        KeyMapping key = KeyMappingHelper.registerKeyMapping(new KeyMapping(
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
        client.gui.setScreen(null);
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

    Runnable action(String name) {
        for (Action a : actions) {
            if (a.key().getName().equals("key.modhelper." + name)) return a.run();
        }
        throw new IllegalArgumentException(name);
    }

    private void addButtons(Screen screen, int width, int height) {
        String[] labels = {"Закреп", "Ваниш", "Кик", "Мут", "Варн", "Флай", "ТП"};
        int w = Math.min(60, (width - 4) / labels.length - 2);
        for (int i = 0; i < labels.length; i++) {
            Runnable run = action(IDS[i]);
            Button button = Button.builder(Component.literal(labels[i]), b -> run.run())
                    .bounds(2 + i * (w + 2), height - 30, w, 14)
                    .build();
            Screens.getWidgets(screen).add(button);
        }
    }

    void send(String command) {
        Minecraft client = Minecraft.getInstance();
        client.player.connection.sendCommand(command.startsWith("/") ? command.substring(1) : command);
        client.gui.setScreen(null);
    }

    void prefill(String text) {
        Minecraft.getInstance().gui.setScreen(new PrefillChat(text, text.length()));
    }

    /** Ник онлайн-игрока в той строке чата, по которой кликнули */
    private String nickAt(double x, double y, int height) {
        Minecraft client = Minecraft.getInstance();
        ChatAccessor chat = (ChatAccessor) client.gui.hud.getChat();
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
            for (AbstractWidget widget : Screens.getWidgets(screen)) {
                if (widget instanceof EditBox box && box.getValue().trim().matches("[A-Za-z0-9_]{3,16}")) {
                    return box.getValue().trim();
                }
            }
        }
        return null;
    }

    /** {nick} берётся из игрока под прицелом, иначе курсор встаёт на место ника */
    private void open(String template) {
        Minecraft client = Minecraft.getInstance();
        String text = template;
        int cursor = text.length();
        int at = text.indexOf("{nick}");
        if (at >= 0) {
            String nick = typedNick(client.gui.screen());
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
        client.gui.setScreen(new PrefillChat(text, cursor));
    }

    private void check(String full) {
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
        if (SPEC.matcher(text).find()) {
            lastDing = now;
            Minecraft client = Minecraft.getInstance();
            SystemToast.add(client.gui.toastManager(), SystemToast.SystemToastId.PERIODIC_NOTIFICATION,
                    Component.literal("Просят спек"), Component.literal(full));
            client.getSoundManager().play(
                    SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.0f, 1.0f));
            return;
        }
        for (Pattern p : patterns) {
            if (p.matcher(text).find()) {
                lastDing = now;
                SystemToast.add(Minecraft.getInstance().gui.toastManager(),
                        SystemToast.SystemToastId.PERIODIC_NOTIFICATION,
                        Component.literal("Упоминание"), Component.literal(full));
                Minecraft.getInstance().getSoundManager().play(
                        SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.0f, 1.0f));
                return;
            }
        }
    }
}
