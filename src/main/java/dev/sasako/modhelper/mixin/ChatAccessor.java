package dev.sasako.modhelper.mixin;

import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.gui.components.ChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

@Mixin(ChatComponent.class)
public interface ChatAccessor {
    @Accessor("trimmedMessages")
    List<GuiMessage.Line> modhelper$lines();

    @Accessor("chatScrollbarPos")
    int modhelper$scroll();
}
