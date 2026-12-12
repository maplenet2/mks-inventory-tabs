package maplenet2.invtabs.tab;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/**
 * A public static method of another mod, written in a tab file as {@code "package.Class.method"} and called with no
 * arguments ({@code "args": []}, the default) or with the local player ({@code "args": ["player"]}). It is looked up by
 * name the first time it is needed (no compile dependency on the mod) and then called through a cached MethodHandle.
 */
public final class StaticCall {
    private static final MethodType WITH_PLAYER = MethodType.methodType(Object.class, Player.class);
    private static final MethodType NO_ARGS = MethodType.methodType(Object.class);

    private final String className;
    private final String methodName;
    private final boolean withPlayer;
    private MethodHandle handle;
    private String problem;
    private boolean resolved;

    private StaticCall(String className, String methodName, boolean withPlayer) {
        this.className = className;
        this.methodName = methodName;
        this.withPlayer = withPlayer;
    }

    /** Reads {@code methodKey} ("package.Class.method") and the optional {@code args} array from {@code json}. */
    static StaticCall parse(JsonObject json, String methodKey) {
        String target = GsonHelper.getAsString(json, methodKey);
        int dot = target.lastIndexOf('.');
        if (dot <= 0 || dot == target.length() - 1) {
            throw new JsonParseException(methodKey + " must be 'package.Class.method', got '" + target + "'");
        }
        boolean withPlayer = false;
        if (json.has("args")) {
            var args = GsonHelper.getAsJsonArray(json, "args");
            if (args.size() > 1) throw new JsonParseException("args supports [] or [\"player\"]");
            if (args.size() == 1) {
                String arg = GsonHelper.convertToString(args.get(0), "args[0]");
                if (!arg.equals("player")) throw new JsonParseException("unknown arg '" + arg + "' (known: player)");
                withPlayer = true;
            }
        }
        return new StaticCall(target.substring(0, dot), target.substring(dot + 1), withPlayer);
    }

    private void resolve() {
        if (resolved) return;
        resolved = true;
        try {
            Class<?> cls = Class.forName(className, false, StaticCall.class.getClassLoader());
            Method found = null;
            for (Method m : cls.getMethods()) {
                if (!m.getName().equals(methodName) || !Modifier.isStatic(m.getModifiers())) continue;
                Class<?>[] params = m.getParameterTypes();
                if (withPlayer ? params.length == 1 && params[0].isAssignableFrom(LocalPlayer.class) : params.length == 0) {
                    found = m;
                    break;
                }
            }
            if (found == null) {
                problem = "no public static " + methodName + (withPlayer ? "(Player)" : "()") + " in " + className;
                return;
            }
            handle = MethodHandles.publicLookup().unreflect(found).asType(withPlayer ? WITH_PLAYER : NO_ARGS);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            problem = "can't call " + className + "." + methodName + " (" + e + ")";
        }
    }

    /** Null when the method exists; otherwise why it can't be called. */
    @Nullable
    String problem() {
        resolve();
        return problem;
    }

    /**
     * Calls the method and returns its result (boxed; null for void). Returns null without calling when the method is
     * missing, or when it takes the player and there is none.
     */
    @Nullable
    Object call(Minecraft mc) throws Throwable {
        resolve();
        if (handle == null) return null;
        if (withPlayer) {
            if (mc.player == null) return null;
            return (Object) handle.invokeExact((Player) mc.player);
        }
        return (Object) handle.invokeExact();
    }

    @Override
    public String toString() {
        return className + "." + methodName + (withPlayer ? "(player)" : "()");
    }
}
