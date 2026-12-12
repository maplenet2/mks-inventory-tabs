package maplenet2.invtabs.client;

import java.util.List;

import maplenet2.invtabs.compat.JustLevelingCompat;
import maplenet2.invtabs.tab.Frame;
import maplenet2.invtabs.tab.TabDefinition;
import maplenet2.invtabs.tab.TabRegistry;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * Layout, drawing and hit-testing of the tab row. Geometry follows vanilla CreativeModeInventoryScreen
 * (renderTabButton / getTabX): 26x32 tabs, 27 px apart, 28 px above the panel. Uses the vanilla creative tab sprites,
 * so GUI resource packs restyle the bar too.
 * <p>
 * {@link #layout} is called before every draw/hit-test and only writes static fields: nothing is allocated per frame.
 */
public final class TabBar {
    private static final int TAB_WIDTH = 26;
    private static final int TAB_HEIGHT = 32;
    private static final int STEP = 27;
    /** Visible height above the panel; the selected tab's last 4 px overlap the panel edge. */
    private static final int ABOVE = 28;

    private static final ResourceLocation[] UNSELECTED = sprites("unselected");
    private static final ResourceLocation[] SELECTED = sprites("selected");

    private static final int[] frameOut = new int[3];
    private static int left;
    private static int top;
    private static int firstSlot;
    /** The selected tab overlaps the panel edge (container screens, and frames with joins_tab). */
    private static boolean joinSelected;
    /** The screen of the last layout; only read right after layout() on the same screen. */
    private static Screen screen;
    private static TabDefinition selected;
    private static List<TabDefinition> tabs = List.of();

    private static ResourceLocation[] sprites(String kind) {
        ResourceLocation[] out = new ResourceLocation[7];
        for (int i = 0; i < 7; i++) {
            out[i] = ResourceLocation.withDefaultNamespace("container/creative_inventory/tab_top_" + kind + "_" + (i + 1));
        }
        return out;
    }

    /** Works out where the bar goes on this screen. False if this screen gets no bar. */
    static boolean layout(Screen screen) {
        TabDefinition sel = TabRegistry.tabFor(screen);
        if (sel == null) return false;
        List<TabDefinition> list = TabRegistry.tabs();
        if (list.size() < 2) return false; // only the inventory tab: nothing to switch to
        if (screen instanceof AbstractContainerScreen<?> c) {
            left = c.getGuiLeft();
            top = c.getGuiTop();
            joinSelected = true;
        } else {
            Frame frame = sel.frame() != null ? sel.frame() : Frame.DEFAULT;
            if (!frame.bounds(screen, frameOut)) return false;
            left = frameOut[0];
            top = frameOut[1];
            joinSelected = frame.joinsTab();
        }
        if (top < ABOVE) return false; // no room above the panel (e.g. Antique Atlas full-screen at a large GUI scale)
        firstSlot = reservedSlots(screen, sel);
        TabBar.screen = screen;
        selected = sel;
        tabs = list;
        return true;
    }

    /**
     * Just Leveling Fork draws its own Inventory/Aptitudes tabs in slots 0-1 above the inventory and its own screen.
     * Normally they are hidden (absorbed); if not (unsupported JL version, or turned off in config), start our row
     * after them there.
     */
    private static int reservedSlots(Screen screen, TabDefinition sel) {
        boolean jlDrawsHere = screen instanceof InventoryScreen || JustLevelingCompat.TAB_ID.equals(sel.id());
        return jlDrawsHere && JustLevelingCompat.ownTabsVisible() ? 2 : 0;
    }

    static TabDefinition selected() {
        return selected;
    }

    /**
     * Draws the row, always after the panel. Unselected tabs are cut at the panel edge; the selected one overlaps it by
     * 4 px to join it, as in the creative inventory, when the panel is vanilla-style (container screens, and frames
     * with {@code joins_tab}). On other screens every tab stops at the panel edge.
     */
    static void render(GuiGraphics g) {
        int slot = firstSlot - 1;
        for (TabDefinition tab : tabs) {
            if (!shown(tab)) continue;
            slot++;
            int x = left + slot * STEP;
            int y = top - ABOVE;
            int column = Math.min(slot, 6);
            boolean isSelected = tab == selected;
            if (isSelected && joinSelected) {
                g.blitSprite(SELECTED[column], x, y, TAB_WIDTH, TAB_HEIGHT);
            } else {
                g.blitSprite(isSelected ? SELECTED[column] : UNSELECTED[column], TAB_WIDTH, TAB_HEIGHT, 0, 0, x, y, TAB_WIDTH, ABOVE);
            }
            g.pose().pushPose();
            g.pose().translate(0.0F, 0.0F, 100.0F);
            tab.icon().render(g, x + 5, y + 9);
            g.pose().popPose();
        }
    }

    @Nullable
    static TabDefinition tabAt(double mouseX, double mouseY) {
        if (mouseY < top - ABOVE || mouseY >= top) return null;
        double dx = mouseX - (left + firstSlot * STEP);
        if (dx < 0) return null;
        int i = (int) (dx / STEP);
        if (dx - i * STEP >= TAB_WIDTH) return null; // the 1 px gap between tabs
        for (TabDefinition tab : tabs) {
            if (!shown(tab)) continue;
            if (i-- == 0) return tab;
        }
        return null;
    }

    /** A tab can be missing from one screen only: a widget tab whose button this screen should have but doesn't. */
    private static boolean shown(TabDefinition tab) {
        return tab == selected || WidgetCapture.visibleOn(screen, tab);
    }

    static void renderTooltip(GuiGraphics g, Font font, int mouseX, int mouseY) {
        TabDefinition tab = tabAt(mouseX, mouseY);
        if (tab != null) g.renderTooltip(font, tab.title(), mouseX, mouseY);
    }

    private TabBar() {}
}
