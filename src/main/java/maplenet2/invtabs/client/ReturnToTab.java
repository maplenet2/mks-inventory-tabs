package maplenet2.invtabs.client;

import maplenet2.invtabs.InventoryTabs;
import maplenet2.invtabs.config.TabsConfig;
import maplenet2.invtabs.tab.CloseTo;
import maplenet2.invtabs.tab.TabDefinition;
import maplenet2.invtabs.tab.TabRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.jetbrains.annotations.Nullable;

/**
 * Runs tab actions and handles what happens after them:
 * <ul>
 * <li>If nothing opened within a few ticks (the mod refused, e.g. Antique Atlas with requireItem and no atlas),
 * reopen the inventory so the click isn't a silent "close".</li>
 * <li>If the tab's close rule resolves to {@link CloseTo#INVENTORY} for the screen that opened (full-screen menus),
 * closing that screen goes back to the tab the player came from (by running that tab's action again). If that tab
 * can't be reopened (its action fails, or nothing opens), the inventory opens instead.</li>
 * </ul>
 * NeoForge order matters here: {@code ScreenEvent.Opening} for the new screen fires <b>before</b>
 * {@code ScreenEvent.Closing} for the old one, and Opening never fires for "no screen". So a screen that closes to
 * another screen has already disarmed this class before its Closing event, and only a close to "no screen" returns.
 */
public final class ReturnToTab {
    private static final int WAIT_TICKS = 3;

    /** Set only while {@link #run} runs a tab's action: the tab the player was on. */
    @Nullable private static TabDefinition clickOrigin;
    /** The tab whose screen should open next. */
    @Nullable private static TabDefinition expected;
    /** Where closing that screen goes back to (null or the inventory tab: the inventory). */
    @Nullable private static TabDefinition returnTab;
    /** The open screen whose closing returns. */
    @Nullable private static Screen target;
    /** The screen that was still open when the tab's screen replaced it ({@link #expectOver}). */
    @Nullable private static Screen covered;
    private static boolean pending;
    /** Ticks left before the inventory reopens if no screen opened. 0 = no fallback. */
    private static int fallbackTicks;

    /**
     * Runs a tab's action, keeping the cursor where it is.
     *
     * @param from the tab of the screen the player is on, which closing a full-screen menu returns to; null for none
     * @return false if the action threw (logged)
     */
    static boolean run(Minecraft mc, TabDefinition tab, @Nullable TabDefinition from) {
        CursorKeeper.hold();
        clickOrigin = from;
        try {
            tab.action().run(mc, tab);
            return true;
        } catch (RuntimeException ex) {
            InventoryTabs.LOGGER.error("[MKS Inventory Tabs] tab '{}' failed to open", tab.id(), ex);
            return false;
        } finally {
            clickOrigin = null;
        }
    }

    /** Called by an action that will open its screen later (or now). */
    public static void expect(TabDefinition tab, boolean fallbackIfNothingOpens) {
        expected = tab;
        returnTab = clickOrigin;
        target = null;
        covered = null;
        pending = false;
        fallbackTicks = fallbackIfNothingOpens ? WAIT_TICKS : 0;
    }

    /**
     * Like {@link #expect}, for a screen that opens over {@code current} once the server answers. FTB's screens remember
     * that screen and reopen the same object when they close. A container screen is dead by then (its menu is closed),
     * so {@link #onOpening} blocks that and the usual return opens the tab afresh.
     */
    public static void expectOver(TabDefinition tab, @Nullable Screen current) {
        expect(tab, false);
        covered = current;
    }

    /** A tab ran its action and its screen hasn't opened yet (e.g. a menu the server opens). */
    static boolean awaitingScreen() {
        return expected != null && target == null;
    }

    public static void disarm() {
        expected = null;
        returnTab = null;
        target = null;
        covered = null;
        pending = false;
        fallbackTicks = 0;
    }

    /** @return true if this screen must not open (the caller cancels the event) */
    static boolean onOpening(Screen newScreen) {
        if (covered != null && newScreen == covered) {
            covered = null;
            return true;
        }
        if (expected != null && target == null && TabRegistry.isScreenOf(expected, newScreen)) {
            fallbackTicks = 0;
            // Decided on the real screen: "auto" returns only from full-screen (non-container) menus.
            if (expected.closeTo().resolve(newScreen) == CloseTo.INVENTORY
                    && TabsConfig.fullScreenMenusCloseTo() != TabsConfig.CloseFullScreen.GAME) {
                target = newScreen;
            } else {
                Screen stillCovered = covered;
                disarm();
                covered = stillCovered;
            }
        } else if (target != null && newScreen != target && TabRegistry.isScreenOf(expected, newScreen)) {
            // The menu opened another screen of the same tab (ParCool: skill tree -> settings): follow it.
            target = newScreen;
            pending = false; // FTB's sub-windows close to "no screen" first, then reopen the quest book
        } else if (newScreen != target) {
            disarm();
        }
        return false;
    }

    static void onClosing(Screen screen) {
        if (target != null && screen == target) {
            pending = true;
            CursorKeeper.hold(); // the return opens a screen next tick: don't recentre the cursor in between
        }
    }

    static void onClientTick(Minecraft mc) {
        if (pending) {
            TabDefinition back = returnTab;
            disarm();
            if (mc.screen == null && canOpen(mc)) goBack(mc, back);
        } else if (fallbackTicks > 0 && --fallbackTicks == 0) {
            disarm();
            if (mc.screen == null && canOpen(mc)) Screens.openInventory(mc);
        }
    }

    /** Reopens the tab the player came from; the inventory if that is off, gone or fails. */
    private static void goBack(Minecraft mc, @Nullable TabDefinition back) {
        if (back != null && !back.isInventory()
                && TabsConfig.fullScreenMenusCloseTo() == TabsConfig.CloseFullScreen.PREVIOUS_TAB
                && TabRegistry.tabs().contains(back)
                && run(mc, back, null)) {
            // Opened now (screen), or the mod opens it later (keybind, server menu): reopen the inventory if it never does.
            if (mc.screen == null && fallbackTicks == 0) fallbackTicks = WAIT_TICKS;
            return;
        }
        CursorKeeper.hold();
        Screens.openInventory(mc);
    }

    private static boolean canOpen(Minecraft mc) {
        return mc.player != null && mc.level != null && mc.player.isAlive();
    }

    private ReturnToTab() {}
}
