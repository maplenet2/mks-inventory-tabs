package maplenet2.invtabs.tab;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import maplenet2.invtabs.InventoryTabs;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.util.GsonHelper;

/**
 * Where the panel of a non-container screen is, so the bar can sit on top of it.
 * Container screens never use this: their real leftPos/topPos/imageWidth are read instead.
 */
public sealed interface Frame {
    Frame DEFAULT = new Fixed(176, 166, false);

    /** Writes left, top, width into {@code out}. Returns false if the bounds can't be read. */
    boolean bounds(Screen screen, int[] out);

    /**
     * True if the screen draws a vanilla-style panel at this frame (light grey, white-and-dark border), so the selected
     * tab overlaps its top edge by 4 px and joins it, as on the inventory. False: every tab stops at the frame top.
     */
    boolean joinsTab();

    static Frame parse(JsonObject json) {
        boolean joinsTab = GsonHelper.getAsBoolean(json, "joins_tab", false);
        if (json.has("methods")) {
            var array = GsonHelper.getAsJsonArray(json, "methods");
            if (array.size() != 4) throw new JsonParseException("frame.methods needs 4 names: x, y, width, height");
            String[] names = new String[4];
            for (int i = 0; i < 4; i++) names[i] = GsonHelper.convertToString(array.get(i), "frame.methods[" + i + "]");
            return new Methods(List.of(names), joinsTab);
        }
        return new Fixed(GsonHelper.getAsInt(json, "width"), GsonHelper.getAsInt(json, "height"), joinsTab);
    }

    /** A centred panel of a fixed size. */
    record Fixed(int width, int height, boolean joinsTab) implements Frame {
        @Override
        public boolean bounds(Screen screen, int[] out) {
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
        private final Map<Class<?>, MethodHandle[]> handles = new HashMap<>();

        Methods(List<String> names, boolean joinsTab) {
            this.names = names;
            this.joinsTab = joinsTab;
        }

        @Override
        public boolean joinsTab() {
            return joinsTab;
        }

        @Override
        public boolean bounds(Screen screen, int[] out) {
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
                InventoryTabs.LOGGER.warn("[Inventory Tabs] {} has no public int methods {}; using a centred 176x166 frame ({})",
                        cls.getName(), names, e.toString());
                return null;
            }
        }
    }
}
