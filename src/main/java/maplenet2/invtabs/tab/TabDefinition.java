package maplenet2.invtabs.tab;

import java.util.ArrayList;
import java.util.List;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.network.chat.Component;
import net.minecraft.util.GsonHelper;
import org.jetbrains.annotations.Nullable;

/**
 * One tab, parsed from {@code assets/<namespace>/invtabs/tabs/<id>.json}. See DESIGN.md for the format.
 *
 * @param screens fully qualified class names; while one of them (or a subclass) is open, this tab is selected
 * @param frame   panel bounds for non-container screens; null means a centred 176x166 panel
 */
public record TabDefinition(
        String id,
        List<String> requiredMods,
        Component title,
        TabIcon icon,
        int order,
        OpenAction action,
        List<String> screens,
        boolean returnToInventory,
        @Nullable Frame frame) {

    public static final String INVENTORY_ID = "inventory";

    public static TabDefinition parse(String fileId, JsonObject json) {
        String id = GsonHelper.getAsString(json, "id", fileId);
        return new TabDefinition(
                id,
                stringList(json, "requires_mod"),
                Component.translatable(GsonHelper.getAsString(json, "title", "invtabs.tab." + id)),
                TabIcon.parse(GsonHelper.getAsJsonObject(json, "icon")),
                GsonHelper.getAsInt(json, "order", 1000),
                OpenAction.parse(GsonHelper.getAsJsonObject(json, "open")),
                stringList(json, "screens"),
                GsonHelper.getAsBoolean(json, "return_to_inventory", true),
                json.has("frame") ? Frame.parse(GsonHelper.getAsJsonObject(json, "frame")) : null);
    }

    /** Accepts a single string or an array of strings; missing means empty. */
    private static List<String> stringList(JsonObject json, String key) {
        if (!json.has(key)) return List.of();
        JsonElement e = json.get(key);
        if (e.isJsonPrimitive()) return List.of(GsonHelper.convertToString(e, key));
        JsonArray array = GsonHelper.convertToJsonArray(e, key);
        List<String> out = new ArrayList<>(array.size());
        for (int i = 0; i < array.size(); i++) out.add(GsonHelper.convertToString(array.get(i), key + "[" + i + "]"));
        return List.copyOf(out);
    }

    public boolean isInventory() {
        return INVENTORY_ID.equals(id);
    }
}
