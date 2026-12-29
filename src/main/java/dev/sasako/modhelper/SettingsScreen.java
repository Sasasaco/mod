package dev.sasako.modhelper;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.nio.file.Path;
import java.util.List;

/** Настройки мода. Свой звук: перетащи .wav прямо в это окно */
public class SettingsScreen extends Screen {
    private static final String[] SOUNDS = {"Опыт", "Колокольчик", "Пинг", "Новый уровень", "Свой"};
    private final ModHelper mod;
    private final Config config;
    private Button toggle, type, volume, importHint;

    public SettingsScreen(ModHelper mod, Config config) {
        super(Component.literal("Настройки"));
        this.mod = mod;
        this.config = config;
    }

    @Override
    protected void init() {
        int x = width / 2 - 100;
        int y = height / 2 - 76;
        toggle = button(x, y, 200, () -> config.soundOn = !config.soundOn);
        type = button(x, y + 24, 200, () -> {
            config.soundType = (config.soundType + 1) % SOUNDS.length;
            mod.playDing(true);
        });
        button(x, y + 48, 40, () -> setVolume(-10)).setMessage(Component.literal("-"));
        volume = button(x + 44, y + 48, 112, () -> mod.playDing(true));
        button(x + 160, y + 48, 40, () -> setVolume(10)).setMessage(Component.literal("+"));
        importHint = button(x, y + 72, 200, () -> { });
        importHint.setMessage(Component.literal("Свой звук: перетащи .mp3 или .wav"));
        addRenderableWidget(Button.builder(Component.literal("Колесо, чат, чибики..."),
                b -> Minecraft.getInstance().setScreen(new CustomizeScreen(mod, config))).bounds(x, y + 104, 200, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Уведомления..."),
                b -> Minecraft.getInstance().setScreen(new NotifyScreen(mod, config))).bounds(x, y + 128, 200, 20).build());
        button(x, y + 152, 200, this::onClose).setMessage(Component.literal("Готово"));
        refresh();
    }

    @Override
    public void onFilesDrop(List<Path> paths) {
        if (paths.isEmpty()) return;
        boolean ok = CustomSound.importFile(paths.get(0));
        if (ok) {
            config.soundType = 4;
            config.save();
            mod.playDing(true);
        }
        importHint.setMessage(Component.literal(ok ? "Звук загружен" : "Не вышло: нужен .mp3 или .wav"));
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
