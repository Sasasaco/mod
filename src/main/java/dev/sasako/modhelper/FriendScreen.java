package dev.sasako.modhelper;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Картонный друг: впиши ник */
public class FriendScreen extends Screen {
    private final ModHelper mod;
    private final Config config;

    public FriendScreen(ModHelper mod, Config config) {
        super(Component.literal("Картонный друг"));
        this.mod = mod;
        this.config = config;
    }

    @Override
    protected void init() {
        int x = width / 2 - 100, y = height / 2 - 30;
        EditBox nick = new EditBox(font, x, y, 200, 20, Component.literal("Ник"));
        nick.setMaxLength(16);
        nick.setHint(Component.literal("Ник друга (пусто = убрать)"));
        nick.setValue(config.friendNick);
        addRenderableWidget(nick);
        addRenderableWidget(Button.builder(Component.literal("Сохранить"), b -> {
            config.friendNick = nick.getValue().trim();
            config.save();
            Minecraft.getInstance().setScreen(new CustomizeScreen(mod, config));
        }).bounds(x, y + 26, 200, 20).build());
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
