package maplenet2.invtabs.mixin;

import java.util.List;
import java.util.Set;

import maplenet2.invtabs.compat.JustLevelingGate;
import org.objectweb.asm.tree.ClassNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/**
 * Vanilla accessor mixins always apply. Mixins in {@code compat.JustLeveling*} apply only when exactly the supported
 * Just Leveling Fork version is installed ({@link JustLevelingGate}); otherwise they are skipped with a log line,
 * so a Just Leveling update can never crash the game through this mod.
 */
public final class InvTabsMixinPlugin implements IMixinConfigPlugin {
    private static final Logger LOG = LoggerFactory.getLogger("MKS Inventory Tabs");
    private boolean justLeveling;

    @Override
    public void onLoad(String mixinPackage) {
        JustLevelingGate.Result gate = JustLevelingGate.check();
        justLeveling = gate.active();
        if (justLeveling) {
            LOG.info("[MKS Inventory Tabs] Just Leveling mixin enabled: {}", gate.describe());
        } else if (gate.status() != JustLevelingGate.Status.NOT_INSTALLED) {
            LOG.warn("[MKS Inventory Tabs] Just Leveling mixin NOT applied: {}", gate.describe());
        }
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (mixinClassName.contains(".compat.JustLeveling")) return justLeveling;
        return true;
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
        if (mixinClassName.contains(".compat.")) {
            LOG.info("[MKS Inventory Tabs] Applied {} to {}", mixinClassName.substring(mixinClassName.lastIndexOf('.') + 1), targetClassName);
        }
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
}
