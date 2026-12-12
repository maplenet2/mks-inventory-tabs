package maplenet2.invtabs.client;

import maplenet2.invtabs.config.TabsConfig;
import maplenet2.invtabs.tab.CloseTo;
import maplenet2.invtabs.tab.TabDefinition;
import maplenet2.invtabs.tab.TabRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/**
 * Two jobs after a tab runs its action:
 * <ul>
 * <li>If nothing opened within a few ticks (the mod refused, e.g. Antique Atlas with requireItem and no atlas),
 * reopen the inventory so the click isn't a silent "close".</li>
 * <li>If the tab's close rule resolves to {@link CloseTo#INVENTORY} for the screen that opened (full-screen menus),
 * closing that screen goes back to the inventory.</li>
 * </ul>
 * NeoForge order matters here: {@code ScreenEvent.Opening} for the new screen fires <b>before</b>
 * {@code ScreenEvent.Closing} for the old one, and Opening never fires for "no screen".
 */
public final class ReturnToInventory {
    private static final int WAIT_TICKS = 3;

    private static TabDefinition expected;
    private static int waitTicks;
    private static Screen target;
    private static boolean pending;

    /** Called by an action that will open its screen later (or now). */
    public static void expect(TabDefinition tab, boolean fallbackIfNothingOpens) {
        expected = tab;
        waitTicks = fallbackIfNothingOpens ? WAIT_TICKS : 0;
        target = null;
        pending = false;
    }

    public static void disarm() {
        expected = null;
        waitTicks = 0;
        target = null;
        pending = false;
    }

    static void onOpening(Screen newScreen) {
        if (expected != null && target == null && TabRegistry.tabFor(newScreen) == expected) {
            waitTicks = 0;
            // Decided on the real screen: "auto" returns to the inventory only from full-screen (non-container) menus.
            if (expected.closeTo().resolve(newScreen) == CloseTo.INVENTORY && TabsConfig.returnToInventory()) {
                target = newScreen;
            } else {
                disarm();
            }
        } else if (newScreen != target) {
            disarm();
        }
    }

    static void onClosing(Screen screen) {
        if (target != null && screen == target) pending = true;
    }

    static void onClientTick(Minecraft mc) {
        if (pending) {
            disarm();
            if (mc.screen == null && canOpen(mc)) Screens.openInventory(mc);
        } else if (waitTicks > 0 && --waitTicks == 0 && target == null) {
            disarm();
            if (mc.screen == null && canOpen(mc)) Screens.openInventory(mc);
        }
    }

    private static boolean canOpen(Minecraft mc) {
        return mc.player != null && mc.level != null && mc.player.isAlive();
    }

    private ReturnToInventory() {}
}
