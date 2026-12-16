package atalass.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.entrypoint.EntrypointContainer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Доступ к вложенным модам через рефлексию (компилировать их вместе не нужно). */
final class Mods {

    static Object entrypoint(String modId) {
        try {
            for (EntrypointContainer<ClientModInitializer> c :
                    FabricLoader.getInstance().getEntrypointContainers("client", ClientModInitializer.class)) {
                if (c.getProvider().getMetadata().getId().equals(modId)) {
                    return c.getEntrypoint();
                }
            }
        } catch (Throwable t) {
            AtalassClient.LOG.warn("entrypoint {} not found", modId, t);
        }
        return null;
    }

    /** Открыть экран мода с публичным конструктором без аргументов. */
    static void openScreen(String className) {
        try {
            Class<?> c = Class.forName(className, true, Mods.class.getClassLoader());
            Constructor<?> k = c.getDeclaredConstructor();
            k.setAccessible(true);
            Minecraft.getInstance().setScreen((Screen) k.newInstance());
        } catch (Throwable t) {
            AtalassClient.LOG.warn("cannot open {}", className, t);
        }
    }

    // ---- KitSort ----

    static void openKitSortPanel() {
        Object ks = entrypoint("modforcliend");
        if (ks == null) return;
        try {
            Class<?> panel = Class.forName("kitsort.Panel", true, ks.getClass().getClassLoader());
            Constructor<?> k = panel.getDeclaredConstructor(ks.getClass());
            k.setAccessible(true);
            Minecraft.getInstance().setScreen((Screen) k.newInstance(ks));
        } catch (Throwable t) {
            AtalassClient.LOG.warn("cannot open KitSort panel", t);
        }
    }

    private static final String[] KIT_FIELDS = {"toggleCode", "botCode", "markCode"};

    static int kitGet(int which) {
        Object ks = entrypoint("modforcliend");
        if (ks == null) return 0;
        try {
            Field f = ks.getClass().getDeclaredField(KIT_FIELDS[which]);
            f.setAccessible(true);
            return f.getInt(ks);
        } catch (Throwable t) {
            return 0;
        }
    }

    static void kitSet(int which, int code) {
        Object ks = entrypoint("modforcliend");
        if (ks == null) return;
        try {
            Method m = ks.getClass().getDeclaredMethod("bind", int.class, int.class);
            m.setAccessible(true);
            m.invoke(ks, which, code);
        } catch (Throwable t) {
            AtalassClient.LOG.warn("cannot bind KitSort key", t);
        }
    }

    private Mods() {
    }
}
