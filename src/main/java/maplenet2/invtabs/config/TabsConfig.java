package maplenet2.invtabs.config;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.neoforged.neoforge.common.ModConfigSpec;
import org.jetbrains.annotations.Nullable;

/**
 * Client config, written to {@code config/invtabs-client.toml}.
 * <p>
 * Every built-in tab gets its own section under {@code [tabs]}. NeoForge builds the config layout when the mod is
 * constructed, before tab JSON files load, so each built-in tab is listed here once ({@link #tab}). Tabs added by
 * resource packs have no section; their JSON decides.
 */
public final class TabsConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue ENABLED;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> TAB_ORDER;
    public static final ModConfigSpec.BooleanValue RETURN_TO_INVENTORY;
    private static final Map<String, TabSettings> TABS = new LinkedHashMap<>();

    /** One tab's section. {@code hideOriginalButton} exists only for tabs that replace a button. */
    private record TabSettings(ModConfigSpec.BooleanValue showTab, @Nullable ModConfigSpec.BooleanValue hideOriginalButton) {}

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        ENABLED = b.comment("Show the tab bar at all.")
                .define("enabled", true);
        TAB_ORDER = b.comment("Optional order of tab ids. Tabs not listed follow, sorted by their built-in order.")
                .defineListAllowEmpty("tabOrder", List.of(), () -> "", TabsConfig::isString);
        RETURN_TO_INVENTORY = b.comment("Closing a full-screen menu that a tab opened (like the Antique Atlas map) goes back",
                        "to the inventory. Menus that look like the inventory (like Confluence's) close to the game, as the",
                        "inventory does. A menu opened with the mod's own key still closes to the game.")
                .define("returnToInventory", true);

        b.comment("One section per tab. A tab only appears when its mod is installed. The inventory tab is always shown.")
                .translation("invtabs.configuration.tabs").push("tabs");
        tab(b, "antique_atlas", "Antique Atlas", null);
        tab(b, "confluence", "Confluence", "Confluence's tree button next to the inventory");
        b.pop();

        SPEC = b.build();
    }

    /**
     * Adds a tab's section.
     *
     * @param replacedButton what the tab replaces, for the hideOriginalButton comment; null if it replaces nothing
     */
    private static void tab(ModConfigSpec.Builder b, String id, String name, @Nullable String replacedButton) {
        b.comment(name + " tab").translation("invtabs.configuration.tab." + id).push(id);
        var show = b.comment("Show the " + name + " tab.")
                .translation("invtabs.configuration.showTab")
                .define("showTab", true);
        var hide = replacedButton == null ? null : b
                .comment("Hide " + replacedButton + ". Takes effect the next time the inventory opens.")
                .translation("invtabs.configuration.hideOriginalButton")
                .define("hideOriginalButton", true);
        b.pop();
        TABS.put(id, new TabSettings(show, hide));
    }

    private static boolean isString(Object o) {
        return o instanceof String;
    }

    /** Safe before the config file is loaded: falls back to the default. */
    public static boolean enabled() {
        return SPEC.isLoaded() ? ENABLED.get() : true;
    }

    public static List<? extends String> tabOrder() {
        return SPEC.isLoaded() ? TAB_ORDER.get() : List.of();
    }

    public static boolean returnToInventory() {
        return SPEC.isLoaded() ? RETURN_TO_INVENTORY.get() : true;
    }

    /** False only if the tab has a section and it is switched off. */
    public static boolean showTab(String id) {
        TabSettings s = TABS.get(id);
        return s == null || !SPEC.isLoaded() || s.showTab().get();
    }

    /** The tab's own setting if it has one, otherwise the tab file's {@code hide_original}. */
    public static boolean hideOriginalButton(String id, boolean tabFileDefault) {
        TabSettings s = TABS.get(id);
        if (s == null || s.hideOriginalButton() == null || !SPEC.isLoaded()) return tabFileDefault;
        return s.hideOriginalButton().get();
    }

    private TabsConfig() {}
}
