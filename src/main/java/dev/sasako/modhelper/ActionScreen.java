package dev.sasako.modhelper;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Меню действий с игроком */
public class ActionScreen extends Screen {
    private final ModHelper mod;
    private final Config config;
    private final String nick;
    private int row;

    public ActionScreen(ModHelper mod, Config config, String nick) {
        super(Component.literal(nick));
        this.mod = mod;
        this.config = config;
        this.nick = nick;
    }

    @Override
    protected void init() {
        row = 0;
        addRenderableWidget(new StringWidget(width / 2 - 100, 12, 200, 12, title, font));
        button("Телепорт", () -> mod.send(fill(config.tp)));
        button("Спек", () -> mod.send(fill(config.spec)));
        button("Варн 2.5", () -> mod.prefill(fill(config.tempwarn)));
        button("Кик за ник", () -> mod.prefill(fill(config.kick)));
        button("Мут (вписать самому)", () -> mod.prefill(fill(config.tempmute)));
        for (Config.Reason r : config.muteReasons) {
            button("Мут: " + r.label(), () -> mod.prefill(fill(config.tempmute) + r.args()));
        }
    }

    private String fill(String template) {
        return template.replace("{nick}", nick);
    }

    private void button(String label, Runnable run) {
        int x = width / 2 - 154 + (row % 2) * 156;
        int y = 32 + (row / 2) * 22;
        row++;
        addRenderableWidget(Button.builder(Component.literal(label), b -> run.run())
                .bounds(x, y, 152, 20).build());
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
