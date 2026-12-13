package maplenet2.invtabs.tab;

import com.google.gson.JsonObject;
import net.minecraft.ChatFormatting;
import maplenet2.invtabs.InventoryTabs;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.util.GsonHelper;
import org.jetbrains.annotations.Nullable;

/**
 * When a tab can be used: {@code "available_when": {"method": "package.Class.method", "args": ["player"],
 * "hint": "translation.key"}}. The method returns a boolean (e.g. Traveler's Backpack's
 * {@code AttachmentUtils.isWearingBackpack(Player)}). While it returns false the tab is greyed out with the hint in
 * its tooltip, or hidden, as {@code [tabs.<id>] whenUnavailable} says.
 * <p>
 * The result is cached for one client tick, so drawing and hit tests in the same tick call the method once.
 * If the call throws, the tab counts as available (logged once): a broken check must not lock the player out.
 */
public final class TabCondition {
    private static int clientTick;

    private final StaticCall call;
    @Nullable private final Component hint;
    private int checkedTick = -1;
    private boolean lastResult = true;
    private boolean warned;

    private TabCondition(StaticCall call, @Nullable Component hint) {
        this.call = call;
        this.hint = hint;
    }

    static TabCondition parse(JsonObject json) {
        String hint = GsonHelper.getAsString(json, "hint", null);
        return new TabCondition(StaticCall.parse(json, "method"), hint == null ? null : Component.translatable(hint).withStyle(ChatFormatting.GRAY));
    }

    /** Called once per client tick (TabEvents), so results are refreshed every tick. */
    public static void onClientTick() {
        clientTick++;
    }

    /** Null when the check can run; otherwise why the tab can't be shown at all. */
    @Nullable
    String problem() {
        return call.problem();
    }

    @Nullable
    public Component hint() {
        return hint;
    }

    public boolean test(Minecraft mc) {
        if (checkedTick == clientTick) return lastResult;
        checkedTick = clientTick;
        try {
            lastResult = !Boolean.FALSE.equals(call.call(mc));
        } catch (Throwable t) {
            if (!warned) {
                warned = true;
                InventoryTabs.LOGGER.warn("[MKS Inventory Tabs] availability check {} failed; treating the tab as available", call, t);
            }
            lastResult = true;
        }
        return lastResult;
    }
}
