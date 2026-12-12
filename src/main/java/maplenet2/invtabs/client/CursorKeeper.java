package maplenet2.invtabs.client;

import net.minecraft.client.Minecraft;

/**
 * Keeps the mouse cursor where it is while a tab switches screens.
 * <p>
 * Vanilla moves the cursor to the middle of the window whenever the game passes through "no screen":
 * {@code setScreen(null)} grabs the mouse ({@code MouseHandler.grabMouse}, which centres and hides it) and the next
 * {@code setScreen(screen)} releases it ({@code releaseMouse}, centred again). A direct screen-to-screen switch keeps
 * it. Many tab actions must close the current screen first (Antique Atlas only opens when no screen is open; container
 * menus must be closed properly), so while a switch is in flight the grab is skipped
 * ({@code mixin.MouseHandlerMixin}). The mouse is then never grabbed, so the release does nothing either.
 * <p>
 * The hold ends at the end of the first client tick that has a screen open. If no screen opens within
 * {@link #HOLD_TICKS}, the skipped grab is done then, so the game never stays without a screen and with a free cursor.
 */
public final class CursorKeeper {
    private static final int HOLD_TICKS = 10;
    private static int ticks;

    public static void hold() {
        ticks = HOLD_TICKS;
    }

    public static void cancel() {
        ticks = 0;
    }

    /** Read by the grabMouse mixin. */
    public static boolean holding() {
        return ticks > 0;
    }

    static void onClientTick(Minecraft mc) {
        if (ticks == 0) return;
        if (mc.screen != null) {
            ticks = 0;
        } else if (--ticks == 0 && mc.level != null && !mc.mouseHandler.isMouseGrabbed()) {
            mc.mouseHandler.grabMouse();
        }
    }

    private CursorKeeper() {}
}
