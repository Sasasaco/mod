package dev.sasako.modhelper;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.nio.file.Path;
import java.util.List;

import java.util.function.Supplier;

/** Гардероб: ты и друзья, изменения видны сразу */
public class BuddiesScreen extends Screen {
    private final ModHelper mod;
    private final Config config;
    private int selected;
    private String status = "Свой скин: перетащи сюда .png";

    public BuddiesScreen(ModHelper mod, Config config) {
        super(Component.literal("Гардероб"));
        this.mod = mod;
        this.config = config;
    }

    private Config.Buddy current() {
        selected = Math.floorMod(selected, config.buddies.size() + 1);
        return selected == 0 ? config.me : config.buddies.get(selected - 1);
    }

    @Override
    protected void init() {
        int x = width / 2 - 155, y = Math.max(4, height / 2 - 108);
        EditBox nick = new EditBox(font, x, y, 200, 20, Component.literal("Ник"));
        nick.setMaxLength(16);
        nick.setHint(Component.literal("Ник друга"));
        addRenderableWidget(nick);
        addRenderableWidget(Button.builder(Component.literal("+ Добавить"), b -> {
            if (nick.getValue().isBlank()) return;
            Config.Buddy friend = new Config.Buddy();
            friend.nick = nick.getValue().trim();
            config.buddies.add(friend);
            selected = config.buddies.size();
            config.save();
            rebuildWidgets();
        }).bounds(x + 204, y, 106, 20).build());

        option(x + 156, y + 30, () -> "Шапка: " + Chibi.HATS[Math.floorMod(current().hat, Chibi.HATS.length)],
                () -> current().hat = (current().hat + 1) % Chibi.HATS.length);
        option(x + 156, y + 52, () -> "Кофта: " + Chibi.SHIRTS[Math.floorMod(current().shirt, Chibi.SHIRTS.length)],
                () -> current().shirt = (current().shirt + 1) % Chibi.SHIRTS.length);
        option(x + 156, y + 74, () -> "Шарф: " + Chibi.SCARFS[Math.floorMod(current().scarf, Chibi.SCARFS.length)],
                () -> current().scarf = (current().scarf + 1) % Chibi.SCARFS.length);
        option(x + 156, y + 96, () -> "Характер: " + Chibi.CHARACTERS[Math.floorMod(current().character, Chibi.CHARACTERS.length)],
                () -> current().character = (current().character + 1) % Chibi.CHARACTERS.length);
        addRenderableWidget(Button.builder(Component.literal("Убрать друга"), b -> {
            if (selected > 0) config.buddies.remove(selected - 1);
            selected = 0;
            config.save();
            rebuildWidgets();
        }).bounds(x + 156, y + 118, 154, 20).build());

        option(x, y + 172, () -> "Ники над чибиками: " + (config.chibiNames ? "да" : "нет"),
                () -> config.chibiNames = !config.chibiNames);
        option(x + 156, y + 172, () -> "Обновить скин", () -> Skins.refresh(currentName()));
        action(x, y + 194, 74, "Код ⧉", () -> {
            Minecraft.getInstance().keyboardHandler.setClipboard(Extras.code(current()));
            status = "Код скопирован";
        });
        action(x + 78, y + 194, 74, "Вставить", () -> {
            Config.Buddy friend = Extras.parse(Minecraft.getInstance().keyboardHandler.getClipboard());
            if (friend == null) {
                status = "В буфере нет кода чибика";
                return;
            }
            config.buddies.add(friend);
            selected = config.buddies.size();
            config.save();
            rebuildWidgets();
        });
        action(x + 156, y + 194, 74, "В /msg", () -> {
            String to = nick.getValue().trim();
            if (!to.matches("[A-Za-z0-9_]{3,16}")) {
                status = "Впиши ник получателя в поле сверху";
                return;
            }
            Minecraft.getInstance().player.connection.sendCommand("msg " + to + " " + Extras.code(current()));
            status = "Отправлено " + to;
        });
        action(x + 234, y + 194, 76, "Одежда ✎", () -> Minecraft.getInstance().setScreen(new PaintScreen(mod, config, current())));
        addRenderableWidget(Button.builder(Component.literal("◀"), b -> {
            selected--;
            current();
            rebuildWidgets();
        }).bounds(x, y + 150, 40, 20).build());
        addRenderableWidget(Button.builder(Component.literal("▶"), b -> {
            selected++;
            current();
            rebuildWidgets();
        }).bounds(x + 104, y + 150, 40, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Готово"),
                b -> Minecraft.getInstance().setScreen(new CustomizeScreen(mod, config))).bounds(x + 156, y + 150, 154, 20).build());
    }

    private void action(int x, int y, int w, String label, Runnable run) {
        addRenderableWidget(Button.builder(Component.literal(label), b -> run.run()).bounds(x, y, w, 20).build());
    }

    private String currentName() {
        Config.Buddy look = current();
        return look.nick.isBlank() ? Minecraft.getInstance().getUser().getName() : look.nick;
    }

    @Override
    public void onFilesDrop(List<Path> paths) {
        if (paths.isEmpty()) return;
        status = Skins.importFile(currentName(), paths.get(0))
                ? "Скин установлен для " + currentName() : "Нужен скин .png 64x64 или 64x32";
    }

    private void option(int x, int y, Supplier<String> label, Runnable change) {
        addRenderableWidget(Button.builder(Component.literal(label.get()), b -> {
            change.run();
            config.save();
            b.setMessage(Component.literal(label.get()));
        }).bounds(x, y, 154, 20).build());
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);
        int x = width / 2 - 155, y = Math.max(4, height / 2 - 108);
        Config.Buddy look = current();
        g.fill(x, y + 30, x + 144, y + 144, 0x80181822);
        Chibi.preview(g, look, x + 72, y + 132, 4);
        g.drawCenteredString(font, status, width / 2, y + 218, 0xFFCCCCCC);
        String name = look.nick.isBlank() ? "Я" : look.nick;
        g.drawCenteredString(font, name + " — " + Chibi.CHARACTERS[Chibi.character(look)], x + 72, y + 34, 0xFFFFFFFF);
        g.drawCenteredString(font, (selected + 1) + " / " + (config.buddies.size() + 1), x + 72, y + 156, 0xFFAAAAAA);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
