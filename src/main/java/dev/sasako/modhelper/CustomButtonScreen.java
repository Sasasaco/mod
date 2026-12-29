package dev.sasako.modhelper;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Редактор команды с кнопками-подстановками: для колеса, чата и меню по правой кнопке */
public class CustomButtonScreen extends Screen {
    private static final String[][] INSERTS = {{"Ник игрока", "{nick}"}, {"Мой ник", "{me}"}, {"Время", "{time}"},
            {"Дата", "{date}"}, {"Срок 2h", "2h"}, {"Пункт 2.5", "2.5"}};

    private final ModHelper mod;
    private final Config config;
    private final boolean menu;
    private final int index;
    private EditBox name, command;
    private boolean sendNow;
    private String startName = "", startCommand = "";

    /** Новая кнопка колеса и чата */
    public CustomButtonScreen(ModHelper mod, Config config) {
        this(mod, config, false, -1);
    }

    CustomButtonScreen(ModHelper mod, Config config, boolean menu, int index) {
        super(Component.literal("Команда"));
        this.mod = mod;
        this.config = config;
        this.menu = menu;
        this.index = index;
        if (menu && index >= 0) {
            Config.MenuAction old = config.menu().get(index);
            startName = old.label();
            startCommand = old.command();
            sendNow = old.sendNow();
        }
    }

    @Override
    protected void init() {
        int x = width / 2 - 150, y = Math.max(8, height / 2 - 96);
        String oldName = name == null ? startName : name.getValue();
        String oldCommand = command == null ? startCommand : command.getValue();
        name = new EditBox(font, x, y, 300, 20, Component.literal("Название"));
        name.setMaxLength(24);
        name.setHint(Component.literal("Название кнопки"));
        name.setValue(oldName);
        command = new EditBox(font, x, y + 26, 300, 20, Component.literal("Команда"));
        command.setMaxLength(256);
        command.setHint(Component.literal("Команда или сообщение"));
        command.setValue(oldCommand);
        addRenderableWidget(name);
        addRenderableWidget(command);

        for (int i = 0; i < INSERTS.length; i++) {
            String value = INSERTS[i][1];
            addRenderableWidget(Button.builder(Component.literal("+ " + INSERTS[i][0]), b -> {
                command.insertText(value);
                setFocused(command);
            }).bounds(x + (i % 3) * 101, y + 52 + (i / 3) * 22, 98, 20).build());
        }
        addRenderableWidget(Button.builder(Component.literal(mode()), b -> {
            sendNow = !sendNow;
            b.setMessage(Component.literal(mode()));
        }).bounds(x, y + 100, 300, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Сохранить"), b -> save())
                .bounds(x, y + 124, 148, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Отмена"), b -> back())
                .bounds(x + 152, y + 124, 148, 20).build());
    }

    private String mode() {
        return sendNow ? "Режим: отправить сразу" : "Режим: вставить в чат";
    }

    private void save() {
        if (name.getValue().isBlank() || command.getValue().isBlank()) return;
        if (menu) {
            Config.MenuAction action = new Config.MenuAction(name.getValue().trim(), command.getValue(), sendNow);
            if (index >= 0) config.menu().set(index, action);
            else config.menu().add(action);
        } else {
            config.custom.add(new Config.Custom("c" + System.currentTimeMillis(),
                    name.getValue().trim(), command.getValue(), sendNow));
        }
        config.save();
        back();
    }

    private void back() {
        Minecraft.getInstance().setScreen(menu ? new MenuEditScreen(mod, config) : new WheelEditScreen(mod, config));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);
        String example = Extras.fill(command.getValue()).replace("{nick}", "Steve");
        g.drawCenteredString(font, font.plainSubstrByWidth("Получится: " + example, width - 8),
                width / 2, Math.max(8, height / 2 - 96) + 150, 0xFFFFE066);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
