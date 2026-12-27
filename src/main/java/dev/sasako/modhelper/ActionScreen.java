package dev.sasako.modhelper;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/** Меню игрока по центру экрана с сообщением, по которому кликнули */
public class ActionScreen extends Screen {
    private final ModHelper mod;
    private final Config config;
    private final String nick;
    private final String message;
    private List<FormattedCharSequence> quote;
    private int left, top, panelHeight, buttonsTop, count;

    public ActionScreen(ModHelper mod, Config config, String nick, String message) {
        super(Component.literal(nick));
        this.mod = mod;
        this.config = config;
        this.nick = nick;
        this.message = message;
    }

    @Override
    protected void init() {
        quote = font.split(Component.literal(message), 290);
        if (quote.size() > 3) quote = quote.subList(0, 3);
        int rows = (6 + config.muteReasons.size() + 1) / 2;
        panelHeight = 36 + quote.size() * 10 + 8 + rows * 22 + 6;
        left = width / 2 - 158;
        top = Math.max(2, height / 2 - panelHeight / 2);
        buttonsTop = top + 36 + quote.size() * 10 + 8;
        count = 0;
        button("Телепорт", () -> mod.send(fill(config.tp)));
        button("Варн 2h 2.5", () -> mod.prefill(fill(config.tempwarn)));
        button("Бан 2h 2.5", () -> mod.prefill(fill(config.ban)));
        button("Кик за ник", () -> mod.prefill(fill(config.kick)));
        button("Мут (вписать самому)", () -> mod.prefill(fill(config.tempmute)));
        for (Config.Reason r : config.muteReasons) {
            button("Мут: " + r.label(), () -> mod.prefill(fill(config.tempmute) + r.args()));
        }
        button("Закрыть", this::onClose);
    }

    private String fill(String template) {
        return template.replace("{nick}", nick);
    }

    private void button(String label, Runnable run) {
        int x = left + 6 + (count % 2) * 154;
        int y = buttonsTop + (count / 2) * 22;
        count++;
        addRenderableWidget(Button.builder(Component.literal(label), b -> run.run())
                .bounds(x, y, 150, 20).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        int color = Theme.color(config);
        g.fill(left - 2, top - 2, left + 318, top + panelHeight + 2, color);
        g.fill(left, top, left + 316, top + panelHeight, 0xF0181822);
        g.fill(left, top, left + 316, top + 22, color);
        g.centeredText(font, "Игрок: " + nick, width / 2, top + 7, 0xFFFFFFFF);
        g.fill(left + 6, top + 26, left + 310, top + 34 + quote.size() * 10, 0xFF2A2A3A);
        g.fill(left + 6, top + 26, left + 9, top + 34 + quote.size() * 10, color);
        for (int i = 0; i < quote.size(); i++) {
            g.text(font, quote.get(i), left + 14, top + 30 + i * 10, 0xFFFFFFFF);
        }
        super.extractRenderState(g, mouseX, mouseY, delta);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
