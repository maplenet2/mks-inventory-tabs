package maplenet2.invtabs.tab;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.ArrayList;
import java.util.List;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import maplenet2.invtabs.InventoryTabs;
import maplenet2.invtabs.client.ReturnToTab;
import maplenet2.invtabs.client.Screens;
import maplenet2.invtabs.client.WidgetCapture;
import maplenet2.invtabs.mixin.ImageButtonAccessor;
import maplenet2.invtabs.mixin.KeyMappingAccessor;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import org.jetbrains.annotations.Nullable;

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
            case "keybind" -> new Keybind(GsonHelper.getAsString(json, "key"), GsonHelper.getAsBoolean(json, "close_screen", true));
            case "widget" -> Widget.parse(json);
            case "screen" -> new ScreenAction(GsonHelper.getAsString(json, "class"));
            case "static_method" -> new StaticMethod(StaticCall.parse(json, "method"), GsonHelper.getAsBoolean(json, "close_screen", true));
            default -> throw new JsonParseException(
                    "unknown open type '" + type + "' (known: inventory, keybind, widget, screen, static_method)");
        };
    }

    /**
     * Calls the mod's own public static "open my menu" method, e.g. ParCool's {@code GuiHelper.openSkillTreeGui(Player)}
     * (which its key handler calls). For mods whose key can't be pressed through {@code KeyMapping.clickCount} because
     * they read it their own way. The current screen is closed first through onClose(), so container menus close
     * properly; the method is expected to open its screen at once.
     * <p>
     * {@code "close_screen": false} is for methods that only ask the server, which then makes the client open the screen
     * (FTB Teams): the current screen stays until the new one replaces it, however long the server takes.
     */
    final class StaticMethod implements OpenAction {
        private final StaticCall call;
        private final boolean closeScreen;

        StaticMethod(StaticCall call, boolean closeScreen) {
            this.call = call;
            this.closeScreen = closeScreen;
        }

        @Override
        public String unavailableReason(Minecraft mc) {
            return call.problem();
        }

        @Override
        public void run(Minecraft mc, TabDefinition tab) {
            if (call.problem() != null || mc.player == null) return;
            // Before the call: the screen can open during it.
            if (closeScreen) {
                Screens.closeAll(mc);
                ReturnToTab.expect(tab, true);
            } else {
                ReturnToTab.expectOver(tab, mc.screen);
            }
            try {
                call.call(mc);
            } catch (Throwable t) {
                InventoryTabs.LOGGER.error("[MKS Inventory Tabs] tab '{}': {} failed", tab.id(), call, t);
            }
        }
    }

    /**
     * Opens a mod's screen by constructing it: a public no-arg constructor of a {@code Screen} subclass, looked up by
     * name once (no compile dependency) and cached as a MethodHandle. The current screen is closed first through
     * onClose(), so container menus are closed properly.
     */
    final class ScreenAction implements OpenAction {
        private final String className;
        private MethodHandle constructor;
        private String problem;
        private boolean resolved;

        ScreenAction(String className) {
            this.className = className;
        }

        private void resolve() {
            if (resolved) return;
            resolved = true;
            try {
                Class<?> cls = Class.forName(className, false, OpenAction.class.getClassLoader());
                if (!Screen.class.isAssignableFrom(cls)) {
                    problem = className + " is not a Screen";
                    return;
                }
                constructor = MethodHandles.publicLookup().findConstructor(cls, MethodType.methodType(void.class));
            } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                problem = "can't construct " + className + " (" + e + ")";
            }
        }

        @Override
        public String unavailableReason(Minecraft mc) {
            resolve();
            return problem;
        }

        @Override
        public void run(Minecraft mc, TabDefinition tab) {
            resolve();
            if (constructor == null) return;
            Screen screen;
            try {
                screen = (Screen) constructor.invoke();
            } catch (Throwable t) {
                InventoryTabs.LOGGER.error("[MKS Inventory Tabs] tab '{}': creating {} failed", tab.id(), className, t);
                return;
            }
            Screens.closeAll(mc);
            ReturnToTab.expect(tab, false);
            mc.setScreen(screen);
        }
    }

    /**
     * Presses the button another mod adds to a screen (by default the inventory), found by its sprite or its message's
     * translation key. {@link WidgetCapture} finds the button when the screen initialises and can hide the original.
     * From a screen that doesn't have the button, the inventory is opened first and the button pressed there. With
     * {@code "press_anywhere": true} the button captured last time is pressed directly instead, which skips showing the
     * inventory in between. Only for buttons whose press doesn't use their screen (Confluence's just sends
     * {@code OpenMenuPacketC2S} with {@code player.containerMenu}'s carried item; the server's openMenu closes the
     * current container).
     */
    final class Widget implements OpenAction {
        private static final String INVENTORY_SCREEN = InventoryScreen.class.getName();

        @Nullable private final ResourceLocation sprite;
        @Nullable private final String message;
        private final boolean hideOriginal;
        private final boolean pressAnywhere;
        /** Class names of the screens the button lives on. */
        private final List<String> on;
        private boolean warned;

        private Widget(@Nullable ResourceLocation sprite, @Nullable String message, boolean hideOriginal, boolean pressAnywhere,
                       List<String> on) {
            this.sprite = sprite;
            this.message = message;
            this.hideOriginal = hideOriginal;
            this.pressAnywhere = pressAnywhere;
            this.on = on;
        }

        static Widget parse(JsonObject json) {
            String sprite = GsonHelper.getAsString(json, "sprite", null);
            String message = GsonHelper.getAsString(json, "message", null);
            if (sprite == null && message == null) throw new JsonParseException("widget needs 'sprite' or 'message'");
            List<String> on = new ArrayList<>();
            if (json.has("on")) {
                var array = GsonHelper.getAsJsonArray(json, "on");
                for (int i = 0; i < array.size(); i++) on.add(GsonHelper.convertToString(array.get(i), "on[" + i + "]"));
            } else {
                on.add(INVENTORY_SCREEN);
            }
            return new Widget(sprite == null ? null : ResourceLocation.parse(sprite), message,
                    GsonHelper.getAsBoolean(json, "hide_original", true), GsonHelper.getAsBoolean(json, "press_anywhere", false),
                    List.copyOf(on));
        }

        public boolean hideOriginal() {
            return hideOriginal;
        }

        /** True if {@code screen} (or a superclass) is one of the screens the button lives on. */
        public boolean hostedBy(Screen screen) {
            for (Class<?> c = screen.getClass(); c != null && c != Screen.class; c = c.getSuperclass()) {
                if (on.contains(c.getName())) return true;
            }
            return false;
        }

        public boolean matches(AbstractButton button) {
            if (sprite != null && button instanceof ImageButton image
                    && sprite.equals(((ImageButtonAccessor) image).invtabs$getSprites().enabled())) {
                return true;
            }
            return message != null && button.getMessage().getContents() instanceof TranslatableContents t && message.equals(t.getKey());
        }

        @Override
        public void run(Minecraft mc, TabDefinition tab) {
            AbstractButton button = WidgetCapture.find(mc.screen, tab);
            if (button == null && pressAnywhere) button = WidgetCapture.lastFound(tab);
            if (button == null && on.contains(INVENTORY_SCREEN) && !(mc.screen instanceof InventoryScreen)) {
                ReturnToTab.disarm();
                Screens.openInventory(mc); // initialises the inventory, which captures the button
                button = WidgetCapture.find(mc.screen, tab);
            }
            if (button == null) {
                if (!warned) {
                    warned = true;
                    InventoryTabs.LOGGER.warn("[MKS Inventory Tabs] tab '{}': its button ({}) is not on this screen", tab.id(),
                            sprite != null ? sprite : message);
                }
                return;
            }
            ReturnToTab.expect(tab, false);
            button.onPress();
        }
    }

    /** The built-in Inventory tab. */
    record Inventory() implements OpenAction {
        @Override
        public void run(Minecraft mc, TabDefinition tab) {
            if (mc.screen instanceof InventoryScreen) return;
            ReturnToTab.disarm();
            Screens.openInventory(mc);
        }
    }

    /**
     * Presses the mod's KeyMapping, exactly as the player would: close the current screen first (many mods open their
     * menu only when no screen is open), then add one click that the mod's own consumeClick() loop picks up.
     * <p>
     * {@code "close_screen": false} skips the close, for mods that read the key with a screen open and open their menu
     * through the server (Traveler's Backpack): the current screen stays until the new menu replaces it, instead of
     * showing the world for the server round trip. Only safe when the menu is opened by the server, whose openMenu
     * closes the current container properly.
     */
    final class Keybind implements OpenAction {
        private final String name;
        private final boolean closeScreen;
        private KeyMapping mapping;

        Keybind(String name, boolean closeScreen) {
            this.name = name;
            this.closeScreen = closeScreen;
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
            if (closeScreen) Screens.closeAll(mc);
            KeyMappingAccessor acc = (KeyMappingAccessor) key;
            acc.invtabs$setClickCount(acc.invtabs$getClickCount() + 1);
            ReturnToTab.expect(tab, true);
        }
    }
}
