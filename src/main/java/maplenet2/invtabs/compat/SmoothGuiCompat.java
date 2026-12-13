package maplenet2.invtabs.compat;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import maplenet2.invtabs.InventoryTabs;
import net.neoforged.fml.ModList;

/**
 * Smooth GUI (smoothgui) slides a screen in by translating everything drawn inside {@code Screen.render}. On
 * non-container screens our tab row is drawn later, in {@code ScreenEvent.Render.Post}, so it would stay still while the
 * panel moves. {@link #offsetY()} gives the same vertical offset so the row can move with the panel.
 *
 * <p>Read from the public static field {@code com.ezzenix.smoothgui.SmoothGui.displacement} (checked in 2.1.0+mc1.21).
 * Smooth GUI sets it at the start of each screen render (0 when that screen isn't animated) and translates by
 * {@code -displacement}. No compile dependency: resolved once by reflection, and any failure turns this off with one
 * log line.
 */
public final class SmoothGuiCompat {
    private static final String MOD_ID = "smoothgui";
    private static final String CLASS = "com.ezzenix.smoothgui.SmoothGui";

    private static boolean resolved;
    private static MethodHandle displacement; // ()float, null when unavailable

    /** The vertical offset Smooth GUI applied to the current screen this frame, in GUI pixels (0 without it). */
    public static float offsetY() {
        if (!resolved) resolve();
        if (displacement == null) return 0.0F;
        try {
            return -(float) displacement.invokeExact();
        } catch (Throwable t) {
            displacement = null;
            InventoryTabs.LOGGER.warn("[MKS Inventory Tabs] Smooth GUI offset unreadable, tab row won't follow its animation: {}", t.toString());
            return 0.0F;
        }
    }

    private static void resolve() {
        resolved = true;
        if (!ModList.get().isLoaded(MOD_ID)) return;
        try {
            Class<?> cls = Class.forName(CLASS, false, SmoothGuiCompat.class.getClassLoader());
            displacement = MethodHandles.publicLookup().findStaticGetter(cls, "displacement", float.class);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            InventoryTabs.LOGGER.warn("[MKS Inventory Tabs] Smooth GUI found but {}.displacement is missing ({}); tab row won't follow its animation", CLASS, e.toString());
        }
    }

    private SmoothGuiCompat() {}
}
