package maplenet2.invtabs.tab;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import maplenet2.invtabs.InventoryTabs;
import maplenet2.invtabs.compat.JustLevelingCompat;
import maplenet2.invtabs.config.TabsConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

/**
 * Loads tab definitions from {@code assets/<namespace>/invtabs/tabs/*.json} on every resource reload, and keeps the
 * filtered, ordered list of active tabs. All access is on the client thread; config changes only set a dirty flag
 * (config events can arrive on the file-watcher thread) and the list is rebuilt the next time it is read.
 */
public final class TabRegistry {
    public static final String DIRECTORY = "invtabs/tabs";
    private static final Gson GSON = new Gson();

    private static List<TabDefinition> loaded = List.of();
    private static List<TabDefinition> active = List.of();
    private static volatile boolean dirty = true;
    private static String lastLogLine;

    /** Screen class -> its tab, or a NONE marker. Cleared on rebuild. */
    private static final Map<Class<?>, TabDefinition> byScreenClass = new IdentityHashMap<>();
    private static final TabDefinition NONE = new TabDefinition("<none>", List.of(), null, null, 0, null, List.of(), CloseTo.MOD, null, null);

    public static void markDirty() {
        dirty = true;
    }

    /** The active tabs in display order; the inventory tab is first. Empty when the mod is disabled. */
    public static List<TabDefinition> tabs() {
        if (dirty) rebuild();
        return active;
    }

    /** True if a tab with this id is active (installed, not turned off). No allocation; safe to call per frame. */
    public static boolean isActive(String id) {
        for (TabDefinition tab : tabs()) {
            if (tab.id().equals(id)) return true;
        }
        return false;
    }

    /** The tab whose screen this is (matched on the class and its superclasses), or null. */
    @Nullable
    public static TabDefinition tabFor(@Nullable Screen screen) {
        if (screen == null) return null;
        if (dirty) rebuild();
        TabDefinition tab = byScreenClass.get(screen.getClass());
        if (tab == null) {
            tab = lookup(screen.getClass());
            byScreenClass.put(screen.getClass(), tab);
        }
        return tab == NONE ? null : tab;
    }

    /**
     * True if this tab lists the screen's class or a superclass. Unlike {@link #tabFor}, this also works for tabs that
     * share one screen class: every FTB window is a {@code ScreenWrapper}.
     */
    public static boolean isScreenOf(TabDefinition tab, Screen screen) {
        for (Class<?> c = screen.getClass(); c != null && c != Screen.class; c = c.getSuperclass()) {
            if (tab.screens().contains(c.getName())) return true;
        }
        return false;
    }

    private static TabDefinition lookup(Class<?> cls) {
        for (Class<?> c = cls; c != null && c != Screen.class && c != Object.class; c = c.getSuperclass()) {
            String name = c.getName();
            for (TabDefinition tab : active) {
                if (tab.screens().contains(name)) return tab;
            }
        }
        return NONE;
    }

    private static void rebuild() {
        dirty = false;
        byScreenClass.clear();
        if (!TabsConfig.enabled()) {
            active = List.of();
            log("[MKS Inventory Tabs] disabled in config (enabled = false)");
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        List<TabDefinition> kept = new ArrayList<>();
        Map<String, String> skipped = new LinkedHashMap<>();
        for (TabDefinition tab : loaded) {
            String missing = tab.requiredMods().stream().filter(m -> !ModList.get().isLoaded(m)).findFirst().orElse(null);
            String reason = missing != null ? "mod " + missing + " not loaded"
                    : !TabsConfig.showTab(tab.id()) ? "turned off in config"
                    : tab.availableWhen() != null && tab.availableWhen().problem() != null ? tab.availableWhen().problem()
                    : tab.action().unavailableReason(mc);
            if (reason == null) kept.add(tab);
            else skipped.put(tab.id(), reason);
        }

        List<? extends String> order = TabsConfig.tabOrder();
        // Ids in tabOrder that no tab file has (typos): named in the log line, otherwise ignored.
        List<String> unknownInOrder = order.stream().map(String::valueOf)
                .filter(id -> loaded.stream().noneMatch(t -> t.id().equals(id))).toList();
        kept.sort(Comparator.<TabDefinition>comparingInt(t -> t.isInventory() ? 0 : 1)
                .thenComparingInt(t -> order.contains(t.id()) ? order.indexOf(t.id()) : Integer.MAX_VALUE)
                .thenComparingInt(TabDefinition::order)
                .thenComparing(TabDefinition::id));

        if (loaded.isEmpty()) {
            // No tab file at all, not even our own: NeoForge's first, early resource load runs before mod resources
            // are added. The full load right after finds them; nothing to report yet.
            InventoryTabs.LOGGER.debug("[MKS Inventory Tabs] no tab files in this resource load (early load before mod resources); waiting");
            active = List.of();
            return;
        }
        if (kept.stream().noneMatch(TabDefinition::isInventory)) {
            // Without the inventory tab there is no way back; show nothing rather than a half bar.
            InventoryTabs.LOGGER.error("[MKS Inventory Tabs] no '{}' tab definition was loaded; the tab bar is off", TabDefinition.INVENTORY_ID);
            kept.clear();
        }
        active = List.copyOf(kept);
        log("[MKS Inventory Tabs] active: " + active.size() + " tabs " + active.stream().map(TabDefinition::id).toList()
                + (skipped.isEmpty() ? "" : "; skipped: " + skipped)
                + (unknownInOrder.isEmpty() ? "" : "; tabOrder has unknown ids " + unknownInOrder)
                + (JustLevelingCompat.describe() == null ? "" : "; JL tabs absorbed: " + JustLevelingCompat.describe()));
    }

    /** Logs the summary line once per distinct result, so config reloads don't spam the log. */
    private static void log(String line) {
        if (!line.equals(lastLogLine)) {
            lastLogLine = line;
            InventoryTabs.LOGGER.info(line);
        }
    }

    /** Resource reload listener: parse in the background, swap in on the client thread. */
    public static final class Loader extends SimplePreparableReloadListener<Map<ResourceLocation, JsonElement>> {
        @Override
        protected Map<ResourceLocation, JsonElement> prepare(ResourceManager manager, ProfilerFiller profiler) {
            Map<ResourceLocation, JsonElement> files = new HashMap<>();
            SimpleJsonResourceReloadListener.scanDirectory(manager, DIRECTORY, GSON, files);
            return files;
        }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
            Map<String, TabDefinition> byId = new LinkedHashMap<>();
            files.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(e -> {
                try {
                    TabDefinition tab = TabDefinition.parse(e.getKey().getPath(), GsonHelper.convertToJsonObject(e.getValue(), "tab"));
                    if (byId.put(tab.id(), tab) != null) {
                        InventoryTabs.LOGGER.warn("[MKS Inventory Tabs] tab id '{}' defined twice; {} wins", tab.id(), e.getKey());
                    }
                } catch (RuntimeException ex) {
                    InventoryTabs.LOGGER.error("[MKS Inventory Tabs] skipping tab file {}: {}", e.getKey(), ex.getMessage());
                }
            });
            loaded = List.copyOf(byId.values());
            rebuild(); // apply() runs on the client thread; rebuilding now logs the startup line at load time

        }
    }

    private TabRegistry() {}
}
