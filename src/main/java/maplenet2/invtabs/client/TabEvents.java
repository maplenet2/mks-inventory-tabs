package maplenet2.invtabs.client;

import maplenet2.invtabs.tab.CloseTo;
import maplenet2.invtabs.tab.TabDefinition;
import maplenet2.invtabs.tab.TabRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ContainerScreenEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.lwjgl.glfw.GLFW;

/** All game-bus listeners. Screens without a tab cost one cached class lookup per event. */
public final class TabEvents {
    public static void register(IEventBus gameBus) {
        gameBus.addListener(EventPriority.LOWEST, WidgetCapture::onInitPost); // after mods add their buttons
        gameBus.addListener(TabEvents::onContainerBackground);
        gameBus.addListener(TabEvents::onRenderPost);
        gameBus.addListener(EventPriority.HIGH, TabEvents::onMousePressed);
        gameBus.addListener(TabEvents::onKeyPressed);
        gameBus.addListener(EventPriority.LOWEST, TabEvents::onOpening);
        gameBus.addListener(TabEvents::onClosing);
        gameBus.addListener(TabEvents::onClientTick);
    }

    /** Container screens: after the panel, before slots, items and tooltips. */
    private static void onContainerBackground(ContainerScreenEvent.Render.Background e) {
        if (TabBar.layout(e.getContainerScreen())) TabBar.render(e.getGuiGraphics());
    }

    /** Other screens draw the whole row here (on top). Every screen draws the tab tooltip here. */
    private static void onRenderPost(ScreenEvent.Render.Post e) {
        Screen screen = e.getScreen();
        if (!TabBar.layout(screen)) return;
        var g = e.getGuiGraphics();
        if (!(screen instanceof AbstractContainerScreen<?>)) {
            g.pose().pushPose();
            g.pose().translate(0.0F, 0.0F, 300.0F);
            TabBar.render(g);
            g.pose().popPose();
        }
        TabBar.renderTooltip(g, Minecraft.getInstance().font, e.getMouseX(), e.getMouseY());
    }

    /** A click on a tab never reaches the screen (so it can't drop the carried item as an "outside" click). */
    private static void onMousePressed(ScreenEvent.MouseButtonPressed.Pre e) {
        if (e.getButton() != 0 || !TabBar.layout(e.getScreen())) return;
        TabDefinition tab = TabBar.tabAt(e.getMouseX(), e.getMouseY());
        if (tab == null) return;
        e.setCanceled(true);
        if (tab == TabBar.selected()) return;
        Minecraft mc = Minecraft.getInstance();
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        ReturnToTab.run(mc, tab, TabBar.selected());
    }

    /**
     * Esc on a tab's screen whose close rule is {@link CloseTo#GAME} closes to the game, like Esc in the inventory, even
     * if the mod's own onClose() would reopen something (Confluence's extra inventory reopens the inventory).
     * {@code player.closeContainer()} is the vanilla container close (AbstractContainerScreen.onClose without the mod's
     * override): it sends the close packet, and the server returns a carried item as it does for any closed container.
     */
    private static void onKeyPressed(ScreenEvent.KeyPressed.Pre e) {
        if (e.getKeyCode() != GLFW.GLFW_KEY_ESCAPE) return;
        Screen screen = e.getScreen();
        if (!screen.shouldCloseOnEsc()) return;
        TabDefinition tab = TabRegistry.tabFor(screen);
        if (tab == null || tab.isInventory() || tab.closeTo().resolve(screen) != CloseTo.GAME) return;
        e.setCanceled(true);
        ReturnToTab.disarm();
        CursorKeeper.cancel(); // going to the game: the mouse must be grabbed
        Minecraft mc = Minecraft.getInstance();
        if (screen instanceof AbstractContainerScreen<?> && mc.player != null) {
            mc.player.closeContainer();
        } else {
            mc.setScreen(null);
        }
    }

    private static void onOpening(ScreenEvent.Opening e) {
        if (!e.isCanceled()) ReturnToTab.onOpening(e.getNewScreen());
    }

    private static void onClosing(ScreenEvent.Closing e) {
        ReturnToTab.onClosing(e.getScreen());
    }

    /** ReturnToTab first: a return it opens this tick ends the cursor hold in the same tick. */
    private static void onClientTick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        ReturnToTab.onClientTick(mc);
        CursorKeeper.onClientTick(mc);
    }

    private TabEvents() {}
}
