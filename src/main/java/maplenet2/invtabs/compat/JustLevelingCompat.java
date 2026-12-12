package maplenet2.invtabs.compat;

import maplenet2.invtabs.config.TabsConfig;
import maplenet2.invtabs.tab.TabRegistry;
import net.neoforged.fml.ModList;

/**
 * Runtime side of the Just Leveling absorption. The mixin on Just Leveling's {@code DrawTabs} asks
 * {@link #hideOwnTabs()} every frame, so the config can switch it live.
 */
public final class JustLevelingCompat {
    public static final String TAB_ID = "aptitudes";

    /**
     * Hide Just Leveling's own Inventory/Aptitudes tabs? Only when the mixin is applied (supported version), our Aptitudes
     * tab is active (otherwise the player would lose the way in), and its hideOriginalButton setting is on.
     */
    public static boolean hideOwnTabs() {
        return JustLevelingGate.check().active()
                && TabsConfig.hideOriginalButton(TAB_ID, true)
                && TabRegistry.isActive(TAB_ID);
    }

    /** Just Leveling is installed and still draws its own two tabs. */
    public static boolean ownTabsVisible() {
        return ModList.get().isLoaded(JustLevelingGate.MOD_ID) && !hideOwnTabs();
    }

    /** For the startup log line; null when Just Leveling isn't installed. */
    public static String describe() {
        if (!ModList.get().isLoaded(JustLevelingGate.MOD_ID)) return null;
        JustLevelingGate.Result gate = JustLevelingGate.check();
        if (!gate.active()) return "no (" + gate.describe() + ")";
        if (!TabRegistry.isActive(TAB_ID)) return "no (the aptitudes tab is off)";
        if (!TabsConfig.hideOriginalButton(TAB_ID, true)) return "no ([tabs.aptitudes] hideOriginalButton = false)";
        return "yes";
    }

    private JustLevelingCompat() {}
}
