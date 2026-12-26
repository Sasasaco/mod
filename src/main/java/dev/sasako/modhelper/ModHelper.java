package dev.sasako.modhelper;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

public class ModHelper implements ClientModInitializer {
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

        add(category, "remind1", GLFW.GLFW_KEY_KP_1, () -> open(config.remind1));
        add(category, "remind2", GLFW.GLFW_KEY_KP_2, () -> open(config.remind2));
        add(category, "vanish", GLFW.GLFW_KEY_KP_3,
                () -> {
                    Minecraft.getInstance().player.connection.sendCommand(config.vanish);
                    Minecraft.getInstance().setScreen(null);
                });
        add(category, "kick", GLFW.GLFW_KEY_KP_4, () -> open(config.kick));
        add(category, "tempmute", GLFW.GLFW_KEY_KP_5, () -> open(config.tempmute));
        add(category, "tempwarn", GLFW.GLFW_KEY_KP_6, () -> open(config.tempwarn));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            for (Action a : actions) {
                while (a.key().consumeClick()) {
                    if (client.player != null && client.screen == null) a.run().run();
                }
            }
        });

        // Кнопки над строкой чата
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (screen instanceof ChatScreen) addButtons(screen, width, height);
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
        KeyMapping key = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.modhelper." + name, InputConstants.Type.KEYSYM, code, category));
        actions.add(new Action(key, run));
    }

    private void addButtons(Screen screen, int width, int height) {
        String[] labels = {"Таргет", "Задержка", "Ваниш", "Кик", "Мут", "Варн"};
        int w = Math.min(60, (width - 4) / labels.length - 2);
        for (int i = 0; i < labels.length; i++) {
            Runnable run = actions.get(i).run();
            Button button = Button.builder(Component.literal(labels[i]), b -> run.run())
                    .bounds(2 + i * (w + 2), height - 30, w, 14)
                    .build();
            Screens.getButtons(screen).add(button);
        }
    }

    /** Ник, уже набранный в открытом чате (если там только он) */
    private String typedNick(Screen screen) {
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
    private void open(String template) {
        Minecraft client = Minecraft.getInstance();
        String text = template;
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
        for (Pattern p : patterns) {
            if (p.matcher(text).find()) {
                lastDing = now;
                Minecraft.getInstance().getSoundManager().play(
                        SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.0f, 1.0f));
                return;
            }
        }
    }
}
