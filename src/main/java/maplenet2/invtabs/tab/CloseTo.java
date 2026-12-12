package maplenet2.invtabs.tab;

import java.util.Locale;

import com.google.gson.JsonParseException;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

/** Where Esc (closing) leads from a tab's screen. JSON field {@code close_to}. */
public enum CloseTo {
    /** GAME for inventory-like (container) screens, INVENTORY for full-screen menus. */
    AUTO,
    /** Close everything, as Esc does in the inventory. Applies to Esc on this screen however it was opened. */
    GAME,
    /** Back to the inventory, but only when a tab opened the screen (the mod's own key still closes to the game). */
    INVENTORY,
    /** Leave the mod's own behaviour alone. */
    MOD;

    public CloseTo resolve(Screen screen) {
        if (this != AUTO) return this;
        return screen instanceof AbstractContainerScreen<?> ? GAME : INVENTORY;
    }

    static CloseTo parse(String value) {
        try {
            return valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new JsonParseException("close_to must be auto, game, inventory or mod, not '" + value + "'");
        }
    }
}
