package dev.sasako.modhelper.mixin;

import dev.sasako.modhelper.ModHelper;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.navigation.FocusNavigationEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Стрелки листают историю чата, а не выбирают кнопки мода */
@Mixin(AbstractWidget.class)
public class NoArrowFocus {
    @Inject(method = "nextFocusPath", at = @At("HEAD"), cancellable = true)
    private void modhelper$skip(FocusNavigationEvent event, CallbackInfoReturnable<ComponentPath> cir) {
        if (ModHelper.NO_FOCUS.contains(this)) cir.setReturnValue(null);
    }
}
