package maplenet2.invtabs;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Entry point for Inventory Tabs.
 * Keep this class free of client-only imports so the mod is safe on a dedicated server.
 */
@Mod(InventoryTabs.MOD_ID)
public final class InventoryTabs {
    public static final String MOD_ID = "invtabs";
    public static final Logger LOGGER = LoggerFactory.getLogger("Inventory Tabs");

    public InventoryTabs(IEventBus modBus, ModContainer container) {
        LOGGER.info("[Inventory Tabs] Loaded.");
    }
}
