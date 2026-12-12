package maplenet2.invtabs.client;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import maplenet2.invtabs.config.TabsConfig;
import maplenet2.invtabs.tab.OpenAction;
import maplenet2.invtabs.tab.TabDefinition;
import maplenet2.invtabs.tab.TabRegistry;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Finds the buttons that {@code widget} tabs press. Runs in {@code ScreenEvent.Init.Post} at LOWEST priority, after the
 * other mods have added their buttons, on every (re)initialisation of a screen that shows the tab bar.
 * <p>
 * A button to hide is removed from the screen ({@code removeListener}) instead of being made invisible: Confluence's
 * own mixin sets {@code visible} and the position again whenever the recipe book toggles, but a removed button is
 * neither drawn nor clickable, so those changes do nothing. We keep the reference and press it from the tab.
 */
public final class WidgetCapture {
    private static WeakReference<Screen> scanned = new WeakReference<>(null);
    private static final Map<String, AbstractButton> found = new HashMap<>();
    /** Widget tabs whose button belongs on the scanned screen (found or not). */
    private static final Set<String> hosted = new HashSet<>();
    /** The button each widget tab found last, on any screen; kept across screens for {@code press_anywhere}. */
    private static final Map<String, AbstractButton> last = new HashMap<>();

    static void onInitPost(ScreenEvent.Init.Post e) {
        Screen screen = e.getScreen();
        scanned = new WeakReference<>(screen);
        found.clear();
        hosted.clear();
        if (TabRegistry.tabFor(screen) == null) return; // no tab bar on this screen: leave its buttons alone

        List<GuiEventListener> toRemove = new ArrayList<>();
        for (TabDefinition tab : TabRegistry.tabs()) {
            if (!(tab.action() instanceof OpenAction.Widget widget) || !widget.hostedBy(screen)) continue;
            hosted.add(tab.id());
            for (GuiEventListener listener : e.getListenersList()) {
                if (listener instanceof AbstractButton button && widget.matches(button)) {
                    found.put(tab.id(), button);
                    last.put(tab.id(), button);
                    if (TabsConfig.hideOriginalButton(tab.id(), widget.hideOriginal())) toRemove.add(button);
                    break;
                }
            }
        }
        // getListenersList() is the screen's live children list, so remove after the loop.
        toRemove.forEach(e::removeListener);
    }

    /** The captured button of this tab on this screen, or null. */
    @Nullable
    public static AbstractButton find(@Nullable Screen screen, TabDefinition tab) {
        return screen != null && scanned.get() == screen ? found.get(tab.id()) : null;
    }

    /** The button this tab found last on any screen, or null if none has been seen yet. */
    @Nullable
    public static AbstractButton lastFound(TabDefinition tab) {
        return last.get(tab.id());
    }

    /**
     * False only when this screen should have the tab's button and doesn't (the mod turned it off, or changed it).
     * On other screens the tab stays, because its action opens the inventory first.
     */
    static boolean visibleOn(Screen screen, TabDefinition tab) {
        return scanned.get() != screen || !hosted.contains(tab.id()) || found.containsKey(tab.id());
    }

    private WidgetCapture() {}
}
