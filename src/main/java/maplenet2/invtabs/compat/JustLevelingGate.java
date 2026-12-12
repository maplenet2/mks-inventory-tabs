package maplenet2.invtabs.compat;

import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.fml.loading.moddiscovery.ModFileInfo;
import net.neoforged.neoforgespi.language.IModInfo;

/**
 * Decides whether the Just Leveling mixin may apply. It was written against exactly one Just Leveling Fork release;
 * on any other version it is not applied (Just Leveling keeps its own tabs and our row sits next to them), with a
 * log line saying why. No Minecraft classes here: the mixin plugin calls this before the game starts.
 * Pattern from mods\_archive\AD-CompPatch (AdVersionGate).
 */
public final class JustLevelingGate {
    public static final String MOD_ID = "justlevelingfork";
    public static final String SUPPORTED_VERSION = "1.2.9";

    public enum Status { ACTIVE, NOT_INSTALLED, UNSUPPORTED_VERSION, CHECK_FAILED }

    public record Result(Status status, String detail) {
        public boolean active() {
            return status == Status.ACTIVE;
        }

        public String describe() {
            return switch (status) {
                case ACTIVE -> "Just Leveling Fork " + SUPPORTED_VERSION + " supported";
                case NOT_INSTALLED -> "Just Leveling Fork is not installed";
                case UNSUPPORTED_VERSION -> "Just Leveling Fork " + detail + " is installed but only " + SUPPORTED_VERSION
                        + " is supported; its own tabs stay visible";
                case CHECK_FAILED -> "could not read the Just Leveling Fork version (" + detail + "); its own tabs stay visible";
            };
        }
    }

    private static Result cached;

    /** Safe to call from the mixin config plugin (before mods are constructed) and at runtime. */
    public static synchronized Result check() {
        if (cached == null) cached = compute();
        return cached;
    }

    private static Result compute() {
        try {
            ModFileInfo file = LoadingModList.get().getModFileById(MOD_ID);
            if (file == null) return new Result(Status.NOT_INSTALLED, null);
            String version = null;
            for (IModInfo mod : file.getMods()) {
                if (MOD_ID.equals(mod.getModId())) {
                    version = mod.getVersion().toString();
                    break;
                }
            }
            return SUPPORTED_VERSION.equals(version)
                    ? new Result(Status.ACTIVE, version)
                    : new Result(Status.UNSUPPORTED_VERSION, String.valueOf(version));
        } catch (Throwable t) {
            return new Result(Status.CHECK_FAILED, t.toString());
        }
    }

    private JustLevelingGate() {}
}
