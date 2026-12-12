package maplenet2.invtabs.mixin.compat;

import maplenet2.invtabs.compat.JustLevelingCompat;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hides Just Leveling Fork 1.2.9's own Inventory/Aptitudes tabs ({@code client.gui.DrawTabs}) while our Aptitudes tab
 * replaces them. Applied only on that exact version (InvTabsMixinPlugin). Cancelling {@code render} also stops JL
 * from creating two new screens every frame; cancelling {@code mouseClicked} keeps its invisible tabs from reacting.
 * JL calls these from its InventoryScreen mixin (renderBg) and from JustLevelingScreen; both are covered here.
 * Its Wormhole ender-chest button is drawn elsewhere and is not touched.
 */
@Pseudo
@Mixin(targets = "com.seniors.justlevelingfork.client.gui.DrawTabs")
public abstract class JustLevelingDrawTabsMixin {
    @Inject(method = "render(Lnet/minecraft/client/gui/GuiGraphics;IIIII)V", at = @At("HEAD"), cancellable = true)
    private static void invtabs$hideTabs(GuiGraphics graphics, int mouseX, int mouseY, int textureWidth, int textureHeight,
                                         int recipeOffset, CallbackInfo ci) {
        if (JustLevelingCompat.hideOwnTabs()) ci.cancel();
    }

    @Inject(method = "mouseClicked(I)V", at = @At("HEAD"), cancellable = true)
    private static void invtabs$ignoreClicks(int button, CallbackInfo ci) {
        if (JustLevelingCompat.hideOwnTabs()) ci.cancel();
    }
}
