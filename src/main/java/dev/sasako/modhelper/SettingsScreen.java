package dev.sasako.modhelper;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Настройки звука упоминаний */
public class SettingsScreen extends Screen {
    private static final String[] SOUNDS = {"Опыт", "Колокольчик", "Пинг", "Новый уровень"};
    private final ModHelper mod;
    private final Config config;
    private Button toggle, type, volume;

    public SettingsScreen(ModHelper mod, Config config) {
        super(Component.literal("Настройки"));
        this.mod = mod;
        this.config = config;
    }

    @Override
    protected void init() {
        int x = width / 2 - 100;
        int y = height / 2 - 60;
        toggle = button(x, y, 200, () -> config.soundOn = !config.soundOn);
        type = button(x, y + 24, 200, () -> {
            config.soundType = (config.soundType + 1) % SOUNDS.length;
            mod.playDing(true);
        });
        button(x, y + 48, 40, () -> setVolume(-10)).setMessage(Component.literal("-"));
        volume = button(x + 44, y + 48, 112, () -> mod.playDing(true));
        button(x + 160, y + 48, 40, () -> setVolume(10)).setMessage(Component.literal("+"));
        button(x, y + 80, 200, this::onClose).setMessage(Component.literal("Готово"));
        addRenderableWidget(Button.builder(Component.literal("Колесо и чибик..."),
                b -> Minecraft.getInstance().gui.setScreen(new CustomizeScreen(config))).bounds(x, y + 104, 200, 20).build());
        refresh();
    }

    private void setVolume(int step) {
        config.soundVolume = Math.max(10, Math.min(100, config.soundVolume + step));
        mod.playDing(true);
    }

    private Button button(int x, int y, int w, Runnable run) {
        return addRenderableWidget(Button.builder(Component.empty(), b -> {
            run.run();
            config.save();
            refresh();
        }).bounds(x, y, w, 20).build());
    }

    private void refresh() {
        if (volume == null) return;
        toggle.setMessage(Component.literal("Звук: " + (config.soundOn ? "включён" : "выключен")));
        type.setMessage(Component.literal("Мелодия: " + SOUNDS[Math.floorMod(config.soundType, SOUNDS.length)]));
        volume.setMessage(Component.literal("Громкость " + config.soundVolume + "%"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
