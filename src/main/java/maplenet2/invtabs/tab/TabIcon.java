package maplenet2.invtabs.tab;

import java.util.UUID;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.systems.RenderSystem;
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
            return new Texture(ResourceLocation.parse(GsonHelper.getAsString(json, "texture")), size, parseColor(json, "tint"), parseColor(json, "background"));
        }
        throw new JsonParseException("icon needs one of: player_head, item, sprite, texture");
    }

    /** Optional {@code "<key>": "#RRGGBB"} (texture icons: {@code tint}, {@code background}); -1 = none. */
    private static int parseColor(JsonObject json, String key) {
        if (!json.has(key)) return -1;
        String s = GsonHelper.getAsString(json, key);
        String hex = s.startsWith("#") ? s.substring(1) : s;
        try {
            if (hex.length() == 6) return Integer.parseInt(hex, 16);
        } catch (NumberFormatException ignored) {
            // reported below
        }
        throw new JsonParseException(key + " must be #RRGGBB, got '" + s + "'");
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

    /**
     * A whole square texture of {@code size} pixels, scaled to 16x16. Optional (0xRRGGBB, -1 = none): {@code tint}
     * multiplies the texture's colour; {@code background} draws a square behind it with a soft half-transparent
     * 1 px edge, so an icon made for a light box (ParCool's skill icons: white figure, black outline, transparent
     * background) reads clearly on the tab.
     */
    record Texture(ResourceLocation id, int size, int tint, int background) implements TabIcon {
        @Override
        public void render(GuiGraphics g, int x, int y) {
            if (background >= 0) {
                int edge = 0x80000000 | background;
                g.fill(x - 1, y, x + 17, y + 16, edge);
                g.fill(x, y - 1, x + 16, y, edge);
                g.fill(x, y + 16, x + 16, y + 17, edge);
                g.fill(x, y, x + 16, y + 16, 0xFF000000 | background);
                g.flush(); // fill() is batched, blit() draws at once: draw the square first so the figure lands on top
            }
            if (tint < 0) {
                g.blit(id, x, y, 16, 16, 0.0F, 0.0F, size, size, size, size);
                return;
            }
            // Multiply with the current colour (a greyed-out tab draws darker) and put it back afterwards.
            float[] c = RenderSystem.getShaderColor();
            float r = c[0], gr = c[1], b = c[2], a = c[3];
            g.setColor(r * ((tint >> 16) & 0xFF) / 255.0F, gr * ((tint >> 8) & 0xFF) / 255.0F, b * (tint & 0xFF) / 255.0F, a);
            g.blit(id, x, y, 16, 16, 0.0F, 0.0F, size, size, size, size);
            g.setColor(r, gr, b, a);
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
