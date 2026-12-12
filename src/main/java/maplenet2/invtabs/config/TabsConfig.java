package maplenet2.invtabs.config;

import java.util.List;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Client config, written to {@code config/invtabs-client.toml}. */
public final class TabsConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue ENABLED;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> DISABLED_TABS;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> TAB_ORDER;
    public static final ModConfigSpec.BooleanValue RETURN_TO_INVENTORY;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        ENABLED = b.comment("Show the tab bar at all.")
                .define("enabled", true);
        DISABLED_TABS = b.comment("Tab ids to hide, for example [\"antique_atlas\"]. The inventory tab cannot be hidden.")
                .defineListAllowEmpty("disabledTabs", List.of(), () -> "", TabsConfig::isString);
        TAB_ORDER = b.comment("Optional order of tab ids. Tabs not listed follow, sorted by their built-in order.")
                .defineListAllowEmpty("tabOrder", List.of(), () -> "", TabsConfig::isString);
        RETURN_TO_INVENTORY = b.comment("Closing a menu that a tab opened goes back to the inventory.",
                        "A menu opened with the mod's own key still closes to the game.")
                .define("returnToInventory", true);
        SPEC = b.build();
    }

    private static boolean isString(Object o) {
        return o instanceof String;
    }

    /** Safe before the config file is loaded: falls back to the default. */
    public static boolean enabled() {
        return SPEC.isLoaded() ? ENABLED.get() : true;
    }

    public static List<? extends String> disabledTabs() {
        return SPEC.isLoaded() ? DISABLED_TABS.get() : List.of();
    }

    public static List<? extends String> tabOrder() {
        return SPEC.isLoaded() ? TAB_ORDER.get() : List.of();
    }

    public static boolean returnToInventory() {
        return SPEC.isLoaded() ? RETURN_TO_INVENTORY.get() : true;
    }

    private TabsConfig() {}
}
