package maplenet2.invtabs.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;

/** Opening and closing screens the same way the player's own keys do, so menus stay in sync with the server. */
public final class Screens {
    /**
     * Closes whatever is open through {@code onClose()}, the Esc path (container screens send their close packet).
     * Some screens reopen another one when closed (Confluence's extra inventory reopens the inventory), so this
     * repeats a few times.
     */
    public static void closeAll(Minecraft mc) {
        for (int i = 0; i < 3 && mc.screen != null; i++) {
            mc.screen.onClose();
        }
        if (mc.screen != null) {
            if (mc.screen instanceof AbstractContainerScreen<?> && mc.player != null) {
                mc.player.closeContainer();
            } else {
                mc.setScreen(null);
            }
        }
    }

    /** Opens the player inventory like the inventory key does (Minecraft.handleKeybinds). */
    public static void openInventory(Minecraft mc) {
        if (mc.player == null || mc.gameMode == null) return;
        if (mc.screen instanceof AbstractContainerScreen<?> s && !(s instanceof InventoryScreen)) {
            s.onClose();
            if (mc.screen instanceof InventoryScreen) return;
        }
        if (mc.gameMode.isServerControlledInventory()) {
            mc.player.sendOpenInventory();
        } else {
            mc.setScreen(new InventoryScreen(mc.player));
        }
    }

    private Screens() {}
}
