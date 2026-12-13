package maplenet2.invtabs;

import maplenet2.invtabs.client.DarkTheme;
import maplenet2.invtabs.client.TabEvents;
import maplenet2.invtabs.config.TabsConfig;
import maplenet2.invtabs.tab.TabRegistry;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Entry point for MKS Inventory Tabs. Client only: with {@code dist = CLIENT} this class is never loaded on a dedicated
 * server, so it may use client classes.
 */
@Mod(value = InventoryTabs.MOD_ID, dist = Dist.CLIENT)
public final class InventoryTabs {
    public static final String MOD_ID = "invtabs";
    public static final Logger LOGGER = LoggerFactory.getLogger("MKS Inventory Tabs");

    public InventoryTabs(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, TabsConfig.SPEC);
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);

        modBus.addListener(RegisterClientReloadListenersEvent.class, e -> e.registerReloadListener(new TabRegistry.Loader()));
        modBus.addListener(ModConfigEvent.Loading.class, e -> onConfig(e.getConfig()));
        modBus.addListener(ModConfigEvent.Reloading.class, e -> {
            onConfig(e.getConfig());
            if (e.getConfig().getSpec() == TabsConfig.SPEC) DarkTheme.onConfigChanged();
        });
        modBus.addListener(AddPackFindersEvent.class, DarkTheme::onAddPackFinders);

        TabEvents.register(NeoForge.EVENT_BUS);
        LOGGER.info("[MKS Inventory Tabs] Loaded (client); tabs are listed after resources load.");
    }

    private static void onConfig(ModConfig config) {
        if (config.getSpec() == TabsConfig.SPEC) TabRegistry.markDirty();
    }
}
