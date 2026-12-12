package maplenet2.invtabs.mixin;

import maplenet2.invtabs.client.CursorKeeper;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Skips the mouse grab (and its cursor recentring) only while a tab switches screens. See {@link CursorKeeper}. */
@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
    @Inject(method = "grabMouse()V", at = @At("HEAD"), cancellable = true)
    private void invtabs$keepCursor(CallbackInfo ci) {
        if (CursorKeeper.holding()) ci.cancel();
    }
}
