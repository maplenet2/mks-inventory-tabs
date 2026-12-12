package maplenet2.invtabs.mixin;

import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Read/write access to the private click counter, so a tab can "press" a mod's key. */
@Mixin(KeyMapping.class)
public interface KeyMappingAccessor {
    @Accessor("clickCount")
    int invtabs$getClickCount();

    @Accessor("clickCount")
    void invtabs$setClickCount(int value);
}
