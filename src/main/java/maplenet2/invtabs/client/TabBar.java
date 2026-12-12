package maplenet2.invtabs.client;

import java.util.List;

import maplenet2.invtabs.compat.JustLevelingCompat;
import maplenet2.invtabs.config.TabsConfig;
import maplenet2.invtabs.tab.Frame;
import maplenet2.invtabs.tab.TabDefinition;
import maplenet2.invtabs.tab.TabRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * Layout, drawing and hit-testing of the tab row. Geometry follows vanilla CreativeModeInventoryScreen
 * (renderTabButton / getTabX): 26x32 tabs, 27 px apart, 28 px above the panel. Uses the vanilla creative tab sprites,
 * so GUI resource packs restyle the bar too.
 * <p>
 * When the tabs don't fit the panel width, the vanilla recipe-book page arrows take the two ends of the bar and the
 * visible tabs are centred between them. Arrows and the mouse wheel over the bar scroll by one tab. The scroll
 * position is kept for the session; when a screen opens, its selected tab is scrolled into view.
 * <p>
 * {@link #layout} is called before every draw/hit-test and only writes static fields: nothing is allocated per frame.
 */
public final class TabBar {
    private static final int TAB_WIDTH = 26;
    private static final int TAB_HEIGHT = 32;
    private static final int STEP = 27;
    /** Visible height above the panel; the selected tab's last 4 px overlap the panel edge. */
    private static final int ABOVE = 28;
    private static final int ARROW_WIDTH = 12;
    private static final int ARROW_HEIGHT = 17;
    /** An arrow plus the 1 px gap before the tabs. */
    private static final int ARROW_SPACE = ARROW_WIDTH + 1;
    /** Colour multiplier for greyed-out tabs. */
    private static final float GREY = 0.5F;

    private static final ResourceLocation[] UNSELECTED = sprites("unselected");
    private static final ResourceLocation[] SELECTED = sprites("selected");
    private static final ResourceLocation ARROW_LEFT = ResourceLocation.withDefaultNamespace("recipe_book/page_backward");
    private static final ResourceLocation ARROW_LEFT_HOVER = ResourceLocation.withDefaultNamespace("recipe_book/page_backward_highlighted");
    private static final ResourceLocation ARROW_RIGHT = ResourceLocation.withDefaultNamespace("recipe_book/page_forward");
    private static final ResourceLocation ARROW_RIGHT_HOVER = ResourceLocation.withDefaultNamespace("recipe_book/page_forward_highlighted");

    private static final int[] frameOut = new int[3];
    /** Panel bounds. */
    private static int left;
    private static int top;
    private static int width;
    /** The part of the bar that is ours (Just Leveling's own tabs may take its start). */
    private static int barX;
    private static int barWidth;
    /** x of the first visible tab. */
    private static int rowX;
    /** How many tabs are drawn. */
    private static int visible;
    private static boolean arrows;
    /** The selected tab overlaps the panel edge (container screens, and frames with joins_tab). */
    private static boolean joinSelected;
    /** Indexes into {@link #tabs} of the tabs shown on this screen, in order; the first {@link #shownCount} count. */
    private static int[] shown = new int[8];
    /** Parallel to {@link #shown}: drawn greyed out (its condition is false and it is set to GREYED_OUT). */
    private static boolean[] greyed = new boolean[8];
    private static int shownCount;
    /** Index into {@link #shown} of the first visible tab. Kept for the session. */
    private static int scroll;
    /** The screen of the last layout; only read right after layout() on the same screen. */
    private static Screen screen;
    /** The screen whose selected tab was last scrolled into view. */
    private static Screen scrolledFor;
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
            width = c.getXSize();
            joinSelected = true;
        } else {
            Frame frame = sel.frame() != null ? sel.frame() : Frame.DEFAULT;
            if (!frame.bounds(screen, frameOut)) return false;
            left = frameOut[0];
            top = frameOut[1];
            width = frameOut[2];
            joinSelected = frame.joinsTab();
        }
        if (top < ABOVE) return false; // no room above the panel (e.g. Antique Atlas full-screen at a large GUI scale)
        TabBar.screen = screen;
        selected = sel;
        tabs = list;

        int selectedAt = collectShown(sel);
        int reserved = reservedSlots(screen, sel) * STEP;
        barX = left + reserved;
        barWidth = Math.max(0, width - reserved);
        int fit = (barWidth + 1) / STEP;
        if (shownCount <= fit) {
            arrows = false;
            visible = shownCount;
            rowX = barX;
        } else {
            arrows = true;
            visible = Math.max(1, (barWidth - 2 * ARROW_SPACE + 1) / STEP);
            int slack = Math.max(0, barWidth - 2 * ARROW_SPACE - (visible * STEP - 1));
            rowX = barX + ARROW_SPACE + slack / 2;
        }
        if (screen != scrolledFor) {
            scrolledFor = screen;
            if (selectedAt < scroll) scroll = selectedAt;
            else if (selectedAt >= scroll + visible) scroll = selectedAt - visible + 1;
        }
        scroll = Math.max(0, Math.min(scroll, shownCount - visible));
        return true;
    }

    /** Fills {@link #shown}; returns the selected tab's position in it. */
    private static int collectShown(TabDefinition sel) {
        if (shown.length < tabs.size()) {
            shown = new int[tabs.size()];
            greyed = new boolean[tabs.size()];
        }
        Minecraft mc = Minecraft.getInstance();
        shownCount = 0;
        int selectedAt = 0;
        for (int i = 0; i < tabs.size(); i++) {
            TabDefinition tab = tabs.get(i);
            // A widget tab whose button this screen should have but doesn't is left out on this screen.
            if (tab != sel && !WidgetCapture.visibleOn(screen, tab)) continue;
            // A tab whose condition is false (no backpack worn) is greyed out or left out, per its config.
            boolean unavailable = tab != sel && tab.availableWhen() != null && !tab.availableWhen().test(mc);
            if (unavailable && TabsConfig.whenUnavailable(tab.id()) == TabsConfig.WhenUnavailable.HIDDEN) continue;
            if (tab == sel) selectedAt = shownCount;
            greyed[shownCount] = unavailable;
            shown[shownCount++] = i;
        }
        return selectedAt;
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
    static void render(GuiGraphics g, int mouseX, int mouseY) {
        int y = top - ABOVE;
        for (int k = 0; k < visible; k++) {
            TabDefinition tab = tabs.get(shown[scroll + k]);
            int x = rowX + k * STEP;
            int column = column(x);
            boolean isSelected = tab == selected;
            boolean dim = greyed[scroll + k];
            if (dim) g.setColor(GREY, GREY, GREY, 1.0F);
            if (isSelected && joinSelected) {
                g.blitSprite(SELECTED[column], x, y, TAB_WIDTH, TAB_HEIGHT);
            } else {
                g.blitSprite(isSelected ? SELECTED[column] : UNSELECTED[column], TAB_WIDTH, TAB_HEIGHT, 0, 0, x, y, TAB_WIDTH, ABOVE);
            }
            g.pose().pushPose();
            g.pose().translate(0.0F, 0.0F, 100.0F);
            tab.icon().render(g, x + 5, y + 9);
            g.pose().popPose();
            if (dim) g.setColor(1.0F, 1.0F, 1.0F, 1.0F); // flushes the icon first, so it is drawn dimmed too
        }
        if (arrows) {
            int arrowY = y + (ABOVE - ARROW_HEIGHT) / 2;
            int hover = arrowAt(mouseX, mouseY);
            if (canScroll(-1)) {
                g.blitSprite(hover < 0 ? ARROW_LEFT_HOVER : ARROW_LEFT, barX, arrowY, ARROW_WIDTH, ARROW_HEIGHT);
            }
            if (canScroll(1)) {
                g.blitSprite(hover > 0 ? ARROW_RIGHT_HOVER : ARROW_RIGHT, barX + barWidth - ARROW_WIDTH, arrowY, ARROW_WIDTH, ARROW_HEIGHT);
            }
        }
    }

    /**
     * Which creative-tab sprite column to use: column 1 and 7 have edges that join the panel's left and right corners,
     * so they are used only for a tab flush with that corner. Everything else uses a middle column.
     */
    private static int column(int x) {
        if (x == left) return 0;
        if (x + TAB_WIDTH == left + width) return 6;
        return 1;
    }

    private static boolean inRow(double mouseY) {
        return mouseY >= top - ABOVE && mouseY < top;
    }

    @Nullable
    static TabDefinition tabAt(double mouseX, double mouseY) {
        int i = indexAt(mouseX, mouseY);
        return i < 0 ? null : tabs.get(shown[i]);
    }

    /** True if the tab under the mouse is greyed out (it can't be used right now). */
    static boolean greyedAt(double mouseX, double mouseY) {
        int i = indexAt(mouseX, mouseY);
        return i >= 0 && greyed[i];
    }

    /** Index into {@link #shown} of the tab under the mouse, or -1. */
    private static int indexAt(double mouseX, double mouseY) {
        if (!inRow(mouseY)) return -1;
        double dx = mouseX - rowX;
        if (dx < 0) return -1;
        int k = (int) (dx / STEP);
        if (k >= visible || dx - k * STEP >= TAB_WIDTH) return -1; // past the last tab, or the 1 px gap between tabs
        return scroll + k;
    }

    /** -1 over the left arrow, 1 over the right one, 0 elsewhere. Only arrows that can scroll count. */
    static int arrowAt(double mouseX, double mouseY) {
        if (!arrows || !inRow(mouseY)) return 0;
        if (mouseX >= barX && mouseX < barX + ARROW_WIDTH && canScroll(-1)) return -1;
        if (mouseX >= barX + barWidth - ARROW_WIDTH && mouseX < barX + barWidth && canScroll(1)) return 1;
        return 0;
    }

    /** True over our part of the bar when it has arrows (the mouse wheel scrolls it there). */
    static boolean scrollableAt(double mouseX, double mouseY) {
        return arrows && inRow(mouseY) && mouseX >= barX && mouseX < barX + barWidth;
    }

    private static boolean canScroll(int direction) {
        return direction < 0 ? scroll > 0 : scroll + visible < shownCount;
    }

    /** Moves the row by one tab; false if it is already at that end. */
    static boolean scroll(int direction) {
        if (!canScroll(direction)) return false;
        scroll += direction;
        return true;
    }

    /** The tab's title; a greyed-out tab adds its hint (what it needs) as a second, grey line. */
    static void renderTooltip(GuiGraphics g, Font font, int mouseX, int mouseY) {
        int i = indexAt(mouseX, mouseY);
        if (i < 0) return;
        TabDefinition tab = tabs.get(shown[i]);
        Component hint = greyed[i] ? tab.availableWhen().hint() : null;
        if (hint == null) {
            g.renderTooltip(font, tab.title(), mouseX, mouseY);
        } else {
            g.renderComponentTooltip(font, List.of(tab.title(), hint), mouseX, mouseY);
        }
    }

    private TabBar() {}
}
