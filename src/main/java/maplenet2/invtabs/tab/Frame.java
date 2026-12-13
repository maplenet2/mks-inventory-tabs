package maplenet2.invtabs.tab;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import maplenet2.invtabs.InventoryTabs;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.util.GsonHelper;
import org.jetbrains.annotations.Nullable;

/**
 * Where the panel of a non-container screen is, so the bar can sit on top of it.
 * Container screens never use this: their real leftPos/topPos/imageWidth are read instead.
 * <p>
 * JSON: {@code "none"} (the screen fills the window: never draw the bar on it), {@code {"width": w, "height": h}}
 * (a centred panel) or {@code {"methods": [x, y, width, height]}} (the screen's own bounds methods). The two object
 * forms also take {@code "joins_tab": true} and {@code "skip_if": "methodName"} (a public no-arg boolean method on the
 * screen; while it returns true the bar is not drawn, e.g. ParCool's {@code isFullscreen}).
 */
public sealed interface Frame {
    Frame DEFAULT = new Fixed(176, 166, false, null);
    Frame NONE = new None();

    /** Writes left, top, width into {@code out}. Returns false if there is no bar on this screen right now. */
    boolean bounds(Screen screen, int[] out);

    /**
     * True if the screen draws a vanilla-style panel at this frame (light grey, white-and-dark border), so the selected
     * tab overlaps its top edge by 4 px and joins it, as on the inventory. False: every tab stops at the frame top.
     */
    boolean joinsTab();

    static Frame parse(JsonElement element) {
        if (element.isJsonPrimitive()) {
            String value = GsonHelper.convertToString(element, "frame");
            if (value.equals("none")) return NONE;
            throw new JsonParseException("frame must be \"none\" or an object, got '" + value + "'");
        }
        JsonObject json = GsonHelper.convertToJsonObject(element, "frame");
        boolean joinsTab = GsonHelper.getAsBoolean(json, "joins_tab", false);
        String skip = GsonHelper.getAsString(json, "skip_if", null);
        SkipIf skipIf = skip == null ? null : new SkipIf(skip);
        if (json.has("methods")) {
            var array = GsonHelper.getAsJsonArray(json, "methods");
            if (array.size() != 4) throw new JsonParseException("frame.methods needs 4 names: x, y, width, height");
            String[] names = new String[4];
            for (int i = 0; i < 4; i++) names[i] = GsonHelper.convertToString(array.get(i), "frame.methods[" + i + "]");
            return new Methods(List.of(names), joinsTab, skipIf);
        }
        return new Fixed(GsonHelper.getAsInt(json, "width"), GsonHelper.getAsInt(json, "height"), joinsTab, skipIf);
    }

    /** The screen fills the window (Confluence's Soul Overview): the tab works, but no bar is drawn on its screen. */
    final class None implements Frame {
        private None() {}

        @Override
        public boolean bounds(Screen screen, int[] out) {
            return false;
        }

        @Override
        public boolean joinsTab() {
            return false;
        }
    }

    /** A centred panel of a fixed size. */
    record Fixed(int width, int height, boolean joinsTab, @Nullable SkipIf skipIf) implements Frame {
        @Override
        public boolean bounds(Screen screen, int[] out) {
            if (skipIf != null && skipIf.test(screen)) return false;
            out[0] = (screen.width - width) / 2;
            out[1] = (screen.height - height) / 2;
            out[2] = width;
            return true;
        }
    }

    /**
     * Calls four public no-arg int methods on the screen (x, y, width, height), found by name. This follows a mod's own
     * layout (Antique Atlas full-screen mode) without compiling against it. Handles are cached per screen class.
     */
    final class Methods implements Frame {
        private final List<String> names;
        private final boolean joinsTab;
        @Nullable private final SkipIf skipIf;
        private final Map<Class<?>, MethodHandle[]> handles = new HashMap<>();

        Methods(List<String> names, boolean joinsTab, @Nullable SkipIf skipIf) {
            this.names = names;
            this.joinsTab = joinsTab;
            this.skipIf = skipIf;
        }

        @Override
        public boolean joinsTab() {
            return joinsTab;
        }

        @Override
        public boolean bounds(Screen screen, int[] out) {
            if (skipIf != null && skipIf.test(screen)) return false;
            MethodHandle[] mh = handles.computeIfAbsent(screen.getClass(), this::resolve);
            if (mh == null) return DEFAULT.bounds(screen, out);
            try {
                out[0] = (int) mh[0].invoke(screen);
                out[1] = (int) mh[1].invoke(screen);
                out[2] = (int) mh[2].invoke(screen);
                return true;
            } catch (Throwable t) {
                return false;
            }
        }

        private MethodHandle[] resolve(Class<?> cls) {
            MethodHandle[] mh = new MethodHandle[4];
            try {
                for (int i = 0; i < 4; i++) {
                    mh[i] = MethodHandles.publicLookup().findVirtual(cls, names.get(i), MethodType.methodType(int.class));
                }
                return mh;
            } catch (ReflectiveOperationException | RuntimeException e) {
                InventoryTabs.LOGGER.warn("[MKS Inventory Tabs] {} has no public int methods {}; using a centred 176x166 frame ({})",
                        cls.getName(), names, e.toString());
                return null;
            }
        }
    }

    /**
     * A public no-arg boolean method on the screen, found by name per screen class. While it returns true there is no
     * bar. A missing method is logged once per class and counts as false (the bar is drawn).
     */
    final class SkipIf {
        private static final MethodHandle MISSING = MethodHandles.constant(boolean.class, false);

        private final String name;
        private final Map<Class<?>, MethodHandle> handles = new HashMap<>();

        SkipIf(String name) {
            this.name = name;
        }

        boolean test(Screen screen) {
            MethodHandle mh = handles.computeIfAbsent(screen.getClass(), this::resolve);
            if (mh == MISSING) return false;
            try {
                return (boolean) mh.invoke(screen);
            } catch (Throwable t) {
                return false;
            }
        }

        private MethodHandle resolve(Class<?> cls) {
            try {
                return MethodHandles.publicLookup().findVirtual(cls, name, MethodType.methodType(boolean.class));
            } catch (ReflectiveOperationException | RuntimeException e) {
                InventoryTabs.LOGGER.warn("[MKS Inventory Tabs] {} has no public boolean {}(); frame.skip_if ignored ({})",
                        cls.getName(), name, e.toString());
                return MISSING;
            }
        }
    }
}
