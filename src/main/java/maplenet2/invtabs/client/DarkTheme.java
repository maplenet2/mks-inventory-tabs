package maplenet2.invtabs.client;

import java.io.InputStream;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import javax.annotation.Nullable;
import maplenet2.invtabs.InventoryTabs;
import maplenet2.invtabs.config.TabsConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.metadata.MetadataSectionSerializer;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.IoSupplier;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.AddPackFindersEvent;

/**
 * Dark textures for other mods' menus that a dark GUI resource pack misses (phase 7).
 *
 * <p>The textures live in our jar under {@code resourcepacks/dark_menus} (made by {@code tools/DarkTextures.java}).
 * They are served by a <b>required, hidden</b> client pack at the top of the pack list, so the player never has to
 * enable it. Whether it serves anything is decided each time resources load ({@link Pack.ResourcesSupplier#openFull}
 * runs for every selected pack in {@code PackRepository.openAllSelected}, after the new selection is set): with the
 * dark theme off it is an empty pack. Turning the dark GUI pack on or off in the Resource Packs menu reloads resources,
 * so the dark textures follow it without any other hook.
 *
 * <p>Just Leveling's header text uses its public static {@code Utils.FONT_COLOR} (0x3E3E3E), which the dark pack's
 * text shader doesn't lighten (it only matches vanilla's label grey). It is switched to the shader's light grey while
 * the theme is on, the next time a screen opens (so JL's client class isn't loaded during a resource reload).
 */
public final class DarkTheme {
    public static final String PACK_ID = "mod/" + InventoryTabs.MOD_ID + ":dark_menus";
    private static final String PACK_FOLDER = "resourcepacks/dark_menus";

    private static final String JL_UTILS = "com.seniors.justlevelingfork.client.core.Utils";
    /** The dark pack's text shader turns vanilla's label grey into this (0.6667 = 0xAA). */
    private static final int JL_DARK_FONT_COLOR = 0xFFAAAAAA;

    @Nullable
    private static Boolean active; // null until the first resource load decides
    private static String reason = "";
    private static boolean jlApplied; // JL's colour matches 'active'
    private static boolean jlResolved;
    @Nullable
    private static VarHandle jlFontColor;
    private static int jlOriginalColor;

    /** Mod bus: AddPackFindersEvent. */
    public static void onAddPackFinders(AddPackFindersEvent e) {
        if (e.getPackType() != PackType.CLIENT_RESOURCES) return;
        Path root = ModList.get().getModFileById(InventoryTabs.MOD_ID).getFile().findResource(PACK_FOLDER);
        PackLocationInfo info = new PackLocationInfo(PACK_ID, Component.literal("MKS Inventory Tabs: dark mod menus"),
                PackSource.BUILT_IN, Optional.empty());
        Pack.ResourcesSupplier supplier = new Pack.ResourcesSupplier() {
            @Override
            public PackResources openPrimary(PackLocationInfo location) {
                return new PathPackResources(location, root); // pack.mcmeta, read when the pack is discovered
            }

            @Override
            public PackResources openFull(PackLocationInfo location, Pack.Metadata metadata) {
                return decide() ? new PathPackResources(location, root) : new EmptyPack(location);
            }
        };
        Pack pack = Pack.readMetaAndCreate(info, supplier, PackType.CLIENT_RESOURCES,
                new PackSelectionConfig(true, Pack.Position.TOP, false));
        if (pack == null) {
            InventoryTabs.LOGGER.error("[MKS Inventory Tabs] dark menus pack at {} could not be read; dark theme unavailable", root);
            return;
        }
        e.addRepositorySource(consumer -> consumer.accept(pack.hidden()));
    }

    /** Decides for this resource load, logs when the result changes. */
    private static boolean decide() {
        boolean on = switch (TabsConfig.darkTheme()) {
            case ON -> { reason = "darkTheme = ON"; yield true; }
            case OFF -> { reason = "darkTheme = OFF"; yield false; }
            case AUTO -> autoDetect();
        };
        if (active == null || active != on) {
            InventoryTabs.LOGGER.info("[MKS Inventory Tabs] dark theme for mod menus: {} ({})", on ? "on" : "off", reason);
            jlApplied = false;
        }
        active = on;
        return on;
    }

    private static boolean autoDetect() {
        List<? extends String> names = TabsConfig.darkThemePacks();
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.getResourcePackRepository() != null) {
            for (String id : mc.getResourcePackRepository().getSelectedIds()) {
                String lower = id.toLowerCase(Locale.ROOT);
                for (String name : names) {
                    if (!name.isBlank() && lower.contains(name.toLowerCase(Locale.ROOT))) {
                        reason = "darkTheme = AUTO, pack " + id + " enabled";
                        return true;
                    }
                }
            }
        }
        reason = "darkTheme = AUTO, no pack from darkThemePacks " + names + " enabled";
        return false;
    }

    /**
     * Config changed: if the decision would differ from the loaded one, reload resources so the textures follow. Called
     * from the config reload event (any thread).
     */
    public static void onConfigChanged() {
        if (active == null) return; // resources haven't loaded yet; the first load decides
        boolean want = switch (TabsConfig.darkTheme()) {
            case ON -> true;
            case OFF -> false;
            case AUTO -> autoDetect();
        };
        if (want != active) {
            Minecraft mc = Minecraft.getInstance();
            mc.execute(mc::reloadResourcePacks);
        }
    }

    /** Any screen opening: bring Just Leveling's text colour in line with the theme (once per change). */
    static void onScreenOpening() {
        if (jlApplied || active == null) return;
        jlApplied = true;
        if (!ModList.get().isLoaded("justlevelingfork")) return;
        if (!jlResolved) {
            jlResolved = true;
            try {
                Class<?> utils = Class.forName(JL_UTILS, true, DarkTheme.class.getClassLoader());
                jlFontColor = MethodHandles.publicLookup().findStaticVarHandle(utils, "FONT_COLOR", int.class);
                jlOriginalColor = (int) jlFontColor.get();
            } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
                InventoryTabs.LOGGER.warn("[MKS Inventory Tabs] {}.FONT_COLOR not found ({}); Aptitudes text keeps its colour", JL_UTILS, ex.toString());
                return;
            }
        }
        if (jlFontColor != null) jlFontColor.set(active ? JL_DARK_FONT_COLOR : jlOriginalColor);
    }

    /** The pack's stand-in while the theme is off: serves nothing. */
    private record EmptyPack(PackLocationInfo location) implements PackResources {
        @Nullable
        @Override
        public IoSupplier<InputStream> getRootResource(String... path) {
            return null;
        }

        @Nullable
        @Override
        public IoSupplier<InputStream> getResource(PackType type, ResourceLocation location) {
            return null;
        }

        @Override
        public void listResources(PackType type, String namespace, String path, ResourceOutput output) {}

        @Override
        public Set<String> getNamespaces(PackType type) {
            return Set.of();
        }

        @Nullable
        @Override
        public <T> T getMetadataSection(MetadataSectionSerializer<T> serializer) {
            return null;
        }

        @Override
        public void close() {}
    }

    private DarkTheme() {}
}
