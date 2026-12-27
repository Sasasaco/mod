package dev.sasako.modhelper.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(AbstractContainerScreen.class)
public interface ContainerAccessor {
    @Accessor("leftPos")
    int modhelper$left();

    @Accessor("topPos")
    int modhelper$top();

    @Accessor("imageWidth")
    int modhelper$width();
}
