package maplenet2.invtabs.tab;

import java.util.UUID;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;

/** A 16x16 tab icon. Everything it needs is resolved once and cached; drawing allocates nothing. */
public sealed interface TabIcon {
    void render(GuiGraphics g, int x, int y);

    static TabIcon parse(JsonObject json) {
        if (json.has("player_head")) return new PlayerHead();
        if (json.has("item")) return new Item(ResourceLocation.parse(GsonHelper.getAsString(json, "item")));
        if (json.has("sprite")) return new Sprite(ResourceLocation.parse(GsonHelper.getAsString(json, "sprite")));
        if (json.has("texture")) {
            int size = GsonHelper.getAsInt(json, "size", 16);
            if (size <= 0) throw new JsonParseException("icon size must be positive");
            return new Texture(ResourceLocation.parse(GsonHelper.getAsString(json, "texture")), size);
        }
        throw new JsonParseException("icon needs one of: player_head, item, sprite, texture");
    }

    /** An item from the registry. A missing item shows as a barrier, so the mistake is visible. */
    final class Item implements TabIcon {
        private final ResourceLocation id;
        private ItemStack stack;

        Item(ResourceLocation id) {
            this.id = id;
        }

        @Override
        public void render(GuiGraphics g, int x, int y) {
            if (stack == null) {
                stack = BuiltInRegistries.ITEM.getOptional(id).map(ItemStack::new).orElseGet(() -> new ItemStack(Items.BARRIER));
            }
            g.renderFakeItem(stack, x, y);
        }
    }

    /** A sprite from the GUI atlas (textures/gui/sprites/...), drawn at 16x16. */
    record Sprite(ResourceLocation id) implements TabIcon {
        @Override
        public void render(GuiGraphics g, int x, int y) {
            g.blitSprite(id, x, y, 16, 16);
        }
    }

    /** A whole square texture of {@code size} pixels, scaled to 16x16. */
    record Texture(ResourceLocation id, int size) implements TabIcon {
        @Override
        public void render(GuiGraphics g, int x, int y) {
            g.blit(id, x, y, 16, 16, 0.0F, 0.0F, size, size, size, size);
        }
    }

    /** The local player's head, like Just Leveling's inventory tab. Rebuilt only when the player changes. */
    final class PlayerHead implements TabIcon {
        private ItemStack stack = ItemStack.EMPTY;
        private UUID owner;

        @Override
        public void render(GuiGraphics g, int x, int y) {
            var player = Minecraft.getInstance().player;
            if (player == null) return;
            if (!player.getUUID().equals(owner)) {
                stack = new ItemStack(Items.PLAYER_HEAD);
                stack.set(DataComponents.PROFILE, new ResolvableProfile(player.getGameProfile()));
                owner = player.getUUID();
            }
            g.renderFakeItem(stack, x, y);
        }
    }
}
