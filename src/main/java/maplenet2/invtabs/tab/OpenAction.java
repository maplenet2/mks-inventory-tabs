package maplenet2.invtabs.tab;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import maplenet2.invtabs.client.ReturnToInventory;
import maplenet2.invtabs.client.Screens;
import maplenet2.invtabs.mixin.KeyMappingAccessor;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.util.GsonHelper;

/** How a tab opens its menu. None of these compile against the target mod. */
public sealed interface OpenAction {
    /** Runs on the client thread from a tab click. */
    void run(Minecraft mc, TabDefinition tab);

    /** Null when everything this action needs exists; otherwise why the tab can't be shown. */
    default String unavailableReason(Minecraft mc) {
        return null;
    }

    static OpenAction parse(JsonObject json) {
        String type = GsonHelper.getAsString(json, "type");
        return switch (type) {
            case "inventory" -> new Inventory();
            case "keybind" -> new Keybind(GsonHelper.getAsString(json, "key"));
            default -> throw new JsonParseException("unknown open type '" + type + "' (known: inventory, keybind)");
        };
    }

    /** The built-in Inventory tab. */
    record Inventory() implements OpenAction {
        @Override
        public void run(Minecraft mc, TabDefinition tab) {
            if (mc.screen instanceof InventoryScreen) return;
            ReturnToInventory.disarm();
            Screens.openInventory(mc);
        }
    }

    /**
     * Presses the mod's KeyMapping, exactly as the player would: close the current screen first (many mods open their
     * menu only when no screen is open), then add one click that the mod's own consumeClick() loop picks up.
     */
    final class Keybind implements OpenAction {
        private final String name;
        private KeyMapping mapping;

        Keybind(String name) {
            this.name = name;
        }

        private KeyMapping find(Minecraft mc) {
            if (mapping == null) {
                for (KeyMapping k : mc.options.keyMappings) {
                    if (k.getName().equals(name)) {
                        mapping = k;
                        break;
                    }
                }
            }
            return mapping;
        }

        @Override
        public String unavailableReason(Minecraft mc) {
            return find(mc) == null ? "no key mapping named '" + name + "'" : null;
        }

        @Override
        public void run(Minecraft mc, TabDefinition tab) {
            KeyMapping key = find(mc);
            if (key == null) return;
            Screens.closeAll(mc);
            KeyMappingAccessor acc = (KeyMappingAccessor) key;
            acc.invtabs$setClickCount(acc.invtabs$getClickCount() + 1);
            ReturnToInventory.expect(tab, true);
        }
    }
}
