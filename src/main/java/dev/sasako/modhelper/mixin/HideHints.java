package dev.sasako.modhelper.mixin;

import dev.sasako.modhelper.ModHelper;
import net.minecraft.client.gui.components.CommandSuggestions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CommandSuggestions.class)
public class HideHints {
    @Inject(method = "showSuggestions", at = @At("HEAD"), cancellable = true)
    private void modhelper$hide(boolean narrate, CallbackInfo ci) {
        if (ModHelper.hideHints) ci.cancel();
    }
}
