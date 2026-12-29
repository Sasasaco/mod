package dev.sasako.modhelper;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.Collections;
import java.util.List;

/** Редактор меню, которое открывается правой кнопкой по чату */
public class MenuEditScreen extends Screen {
    private final ModHelper mod;
    private final Config config;

    public MenuEditScreen(ModHelper mod, Config config) {
        super(Component.literal("Меню игрока"));
        this.mod = mod;
        this.config = config;
    }

    @Override
    protected void init() {
        int x = width / 2 - 140;
        List<Config.MenuAction> list = config.menu();
        for (int i = 0; i < Math.min(9, list.size()); i++) {
            int n = i, y = 6 + i * 21;
            small(x, y, 200, list.get(i).label(), () -> Minecraft.getInstance().setScreen(new CustomButtonScreen(mod, config, true, n)));
            small(x + 204, y, 36, "▲", () -> {
                if (n > 0) Collections.swap(list, n, n - 1);
                config.save();
                rebuildWidgets();
            });
            small(x + 244, y, 36, "✖", () -> {
                list.remove(n);
                config.save();
                rebuildWidgets();
            });
        }
        int y = 6 + Math.min(9, list.size()) * 21 + 4;
        small(x, y, 138, "+ Добавить", () -> {
            if (list.size() < 9) Minecraft.getInstance().setScreen(new CustomButtonScreen(mod, config, true, -1));
        });
        small(x + 142, y, 138, "Готово", this::onClose);
    }

    private void small(int x, int y, int w, String label, Runnable run) {
        addRenderableWidget(Button.builder(Component.literal(label), b -> run.run()).bounds(x, y, w, 20).build());
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
