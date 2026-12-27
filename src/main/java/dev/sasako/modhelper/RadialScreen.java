package dev.sasako.modhelper;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Круговое меню вокруг прицела */
public class RadialScreen extends Screen {
    private static final String[] LABELS = {"Закреп", "Ваниш", "Кик", "Мут", "Варн", "Флай", "ТП"};
    private final ModHelper mod;
    final String nick;

    public RadialScreen(ModHelper mod, String nick) {
        super(Component.literal(nick == null ? "Нет игрока в прицеле" : nick));
        this.mod = mod;
        this.nick = nick;
    }

    @Override
    protected void init() {
        int radius = Math.min(80, height / 2 - 20);
        for (int i = 0; i < LABELS.length; i++) {
            double angle = 2 * Math.PI * i / LABELS.length - Math.PI / 2;
            int x = width / 2 + (int) (Math.cos(angle) * radius) - 27;
            int y = height / 2 + (int) (Math.sin(angle) * radius) - 10;
            Runnable run = mod.action(ModHelper.IDS[i]);
            addRenderableWidget(Button.builder(Component.literal(LABELS[i]), b -> run.run())
                    .bounds(x, y, 54, 20).build());
        }
        addRenderableWidget(new StringWidget(width / 2 - 70, height / 2 + 8, 140, 12, title, font));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
