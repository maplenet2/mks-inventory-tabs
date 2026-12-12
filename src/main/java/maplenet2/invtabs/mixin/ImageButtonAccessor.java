package maplenet2.invtabs.mixin;

import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.components.WidgetSprites;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Read access to an image button's sprites, so a {@code widget} tab can recognise another mod's button. */
@Mixin(ImageButton.class)
public interface ImageButtonAccessor {
    @Accessor("sprites")
    WidgetSprites invtabs$getSprites();
}
