package dev.sasako.modhelper;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Своя кнопка: название и команда */
public class CustomButtonScreen extends Screen {
    private final ModHelper mod;
    private final Config config;
    private EditBox name, command;
    private boolean sendNow;

    public CustomButtonScreen(ModHelper mod, Config config) {
        super(Component.literal("Своя кнопка"));
        this.mod = mod;
        this.config = config;
    }

    @Override
    protected void init() {
        int x = width / 2 - 140, y = height / 2 - 60;
        name = new EditBox(font, x, y, 280, 20, Component.literal("Название"));
        name.setMaxLength(12);
        name.setHint(Component.literal("Название, например 2.5"));
        command = new EditBox(font, x, y + 26, 280, 20, Component.literal("Команда"));
        command.setMaxLength(256);
        command.setHint(Component.literal("Команда, например /tempwarn {nick} 2h 2.5"));
        addRenderableWidget(name);
        addRenderableWidget(command);

        addRenderableWidget(Button.builder(Component.literal("Режим: вставить в чат"), b -> {
            sendNow = !sendNow;
            b.setMessage(Component.literal(sendNow ? "Режим: отправить сразу" : "Режим: вставить в чат"));
        }).bounds(x, y + 52, 280, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Сохранить"), b -> {
            if (name.getValue().isBlank() || command.getValue().isBlank()) return;
            config.custom.add(new Config.Custom("c" + System.currentTimeMillis(),
                    name.getValue().trim(), command.getValue(), sendNow));
            config.save();
            Minecraft.getInstance().setScreen(new WheelEditScreen(mod, config));
        }).bounds(x, y + 78, 138, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Отмена"),
                b -> Minecraft.getInstance().setScreen(new WheelEditScreen(mod, config))).bounds(x + 142, y + 78, 138, 20).build());
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
