package com.chemiera.chera.compat;

import com.chemiera.chera.api.Gameplay;
import com.chemiera.chera.data.Catalog;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.slf4j.LoggerFactory;

/** Client-thread bridge for optional recipe viewers. Only committed catalogues become visible. */
public final class ViewerRefresh {
    private static final Map<String, Runnable> listeners = new ConcurrentHashMap<>();
    private static final Map<String, Runnable> ticks = new ConcurrentHashMap<>();
    private static List<Catalog.Process> source;
    private static Gameplay.State rules;
    private static Object connection;

    private ViewerRefresh() {}

    /** Register or replace one viewer's catalogue-change listener. */
    public static void listen(String owner, Runnable callback) {
        listeners.put(owner, callback);
    }

    /** Allows a viewer to complete a pending asynchronous index update on the game thread. */
    public static void everyTick(String owner, Runnable callback) {
        ticks.put(owner, callback);
    }

    /** Remove both hooks when a runtime is discarded. */
    public static void unlisten(String owner) {
        listeners.remove(owner);
        ticks.remove(owner);
    }

    /** Current screen on the physical client. */
    public static Screen screen() {
        return ViewerScreen.screen();
    }

    /** Open an updated page using the native screen API. */
    public static void show(Screen screen) {
        ViewerScreen.show(screen);
    }

    /** Lifecycle hook called once at the end of a client tick on all five platforms. */
    public static void tick() {
        var player = Minecraft.getInstance().player;
        if (player != null
                && player.containerMenu instanceof com.chemiera.chera.machine.ProcessMenu menu)
            menu.refreshCatalog();
        if (listeners.isEmpty() && ticks.isEmpty()) {
            connection = null;
            source = null;
            rules = null;
            return;
        }
        var active = Minecraft.getInstance().getConnection();
        var table = Catalog.processes();
        var snapshot = Gameplay.current();
        if (active != connection || source != table || rules != snapshot) {
            connection = active;
            source = table;
            rules = snapshot;
            listeners.forEach(ViewerRefresh::call);
        }
        ticks.forEach(ViewerRefresh::call);
    }

    private static void call(String owner, Runnable action) {
        try {
            action.run();
        } catch (RuntimeException | LinkageError error) {
            unlisten(owner);
            LoggerFactory.getLogger("Chemiera")
                    .warn("Disabling failed recipe viewer refresh for {}", owner, error);
        }
    }
}
