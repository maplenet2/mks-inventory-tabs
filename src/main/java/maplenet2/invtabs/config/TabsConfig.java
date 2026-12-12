package maplenet2.invtabs.config;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.TranslatableEnum;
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
    public static final ModConfigSpec.EnumValue<CloseFullScreen> FULL_SCREEN_MENUS_CLOSE_TO;
    private static final Map<String, TabSettings> TABS = new LinkedHashMap<>();

    /** Where closing a full-screen menu that a tab opened goes. */
    public enum CloseFullScreen implements TranslatableEnum {
        /** The tab the player clicked it from (the inventory if that tab can't reopen). */
        PREVIOUS_TAB,
        INVENTORY,
        GAME;

        @Override
        public Component getTranslatedName() {
            return Component.translatable("invtabs.configuration.fullScreenMenusCloseTo." + name().toLowerCase(Locale.ROOT));
        }
    }

    /** One tab's section. {@code hideOriginalButton} exists only for tabs that replace a button. */
    private record TabSettings(ModConfigSpec.BooleanValue showTab, @Nullable ModConfigSpec.BooleanValue hideOriginalButton) {}

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        ENABLED = b.comment("Show the tab bar at all.")
                .define("enabled", true);
        TAB_ORDER = b.comment("Optional order of tab ids. Tabs not listed follow, sorted by their built-in order.")
                .defineListAllowEmpty("tabOrder", List.of(), () -> "", TabsConfig::isString);
        FULL_SCREEN_MENUS_CLOSE_TO = b.comment("Where closing a full-screen menu that a tab opened (like the Antique Atlas map) goes:",
                        "PREVIOUS_TAB = back to the tab you clicked it from (the inventory if that tab can't reopen),",
                        "INVENTORY = always the inventory, GAME = the game. Menus that look like the inventory (like",
                        "Confluence's) always close to the game, as the inventory does. A menu opened with the mod's own key",
                        "closes to the game.")
                .defineEnum("fullScreenMenusCloseTo", CloseFullScreen.PREVIOUS_TAB);

        b.comment("One section per tab. A tab only appears when its mod is installed. The inventory tab is always shown.")
                .translation("invtabs.configuration.tabs").push("tabs");
        tab(b, "aptitudes", "Aptitudes", "Hide Just Leveling's own Inventory and Aptitudes tabs above the inventory. Applies at once.");
        tab(b, "antique_atlas", "Antique Atlas", null);
        tab(b, "confluence", "Confluence",
                "Hide Confluence's tree button next to the inventory. Takes effect the next time the inventory opens.");
        b.pop();

        SPEC = b.build();
    }

    /**
     * Adds a tab's section.
     *
     * @param hideComment the hideOriginalButton comment (what it hides, and when that applies); null if the tab replaces
     *                    nothing
     */
    private static void tab(ModConfigSpec.Builder b, String id, String name, @Nullable String hideComment) {
        b.comment(name + " tab").translation("invtabs.configuration.tab." + id).push(id);
        var show = b.comment("Show the " + name + " tab.")
                .translation("invtabs.configuration.showTab")
                .define("showTab", true);
        var hide = hideComment == null ? null : b
                .comment(hideComment)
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

    public static CloseFullScreen fullScreenMenusCloseTo() {
        return SPEC.isLoaded() ? FULL_SCREEN_MENUS_CLOSE_TO.get() : CloseFullScreen.PREVIOUS_TAB;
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
