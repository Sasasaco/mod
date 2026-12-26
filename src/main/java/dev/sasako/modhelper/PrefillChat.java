package dev.sasako.modhelper;

import net.minecraft.client.gui.screens.ChatScreen;

/** Чат с готовым текстом и курсором в нужном месте */
public class PrefillChat extends ChatScreen {
    private final int cursor;

    public PrefillChat(String text, int cursor) {
        super(text, false);
        this.cursor = cursor;
    }

    @Override
    protected void init() {
        super.init();
        input.setCursorPosition(cursor);
        input.setHighlightPos(cursor);
    }
}
