package com.chemiera.chera.compat;

import com.chemiera.chera.Chemiera;
import dev.emi.emi.api.EmiApi;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.recipe.EmiRecipeManager;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.WidgetHolder;
import dev.emi.emi.runtime.EmiReloadManager;
import dev.emi.emi.screen.RecipeScreen;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.slf4j.LoggerFactory;

/**
 * EMI creates its recipe and search indexes on its own worker. Let that worker publish all indexes
 * together, then replace only a Chemiera page which still references a retired category.
 */
final class EmiLive {
    private static final String OWNER = "chera:emi";
    private static boolean installed, pending, outdated;
    private static Object connection;
    private static long tick, earliest;
    private static int attempts;
    private static WeakReference<EmiRecipeManager> checked = new WeakReference<>(null);
    private static WeakReference<RecipeScreen> painted = new WeakReference<>(null);
    private static final Map<EmiRecipe, Long> visible = new IdentityHashMap<>();
    private static EmiRecipe anchor;
    private static long lastDraw;

    private EmiLive() {}

    /**
     * Each registration gets fresh categories. The generation is the shared immutable viewer map.
     */
    static final class Station extends EmiRecipeCategory {
        private final String path;
        private final WeakReference<Object> generation;

        Station(String path, EmiStack icon, Object generation) {
            super(Chemiera.id(path.replace(':', '/')), icon);
            this.path = path;
            this.generation = new WeakReference<>(generation);
        }

        @Override
        public Component getName() {
            return path.equals("fluid_transfer")
                    ? Component.translatable("gui.chera.transfer")
                    : ViewRecipe.title(path);
        }
    }

    static void install() {
        // Plugin registration may run off-thread and is repeated for every native EMI rebuild.
        Minecraft.getInstance()
                .execute(
                        () -> {
                            if (installed) return;
                            installed = true;
                            ViewerRefresh.listen(OWNER, EmiLive::changed);
                            ViewerRefresh.everyTick(OWNER, EmiLive::tick);
                        });
    }

    private static void changed() {
        pending = true;
        attempts = 0;
        // Server recipe and tag packets often trigger EMI's own reload immediately afterwards.
        earliest = tick + 6;
    }

    private static void tick() {
        tick++;
        var game = Minecraft.getInstance();
        var play = game.level == null || game.player == null ? null : game.getConnection();
        if (play != null && !play.getConnection().isConnected()) play = null;
        if (connection != play) {
            connection = play;
            checked.clear();
            clearPage();
            changed();
        }
        if (play == null) return;
        var screen = ViewerRefresh.screen();
        if (anchor != null && (screen == null || painted.get() != screen)) clearPage();
        if (!EmiReloadManager.isLoaded()) return;
        var manager = EmiApi.getRecipeManager();
        if (manager == null) return;
        if (pending || !checked.refersTo(manager)) {
            outdated = !active(manager);
            if (outdated && attempts < 2) {
                if (tick < earliest) return;
                attempts++;
                earliest = tick + 80;
                pending = true;
                // The public EmiRecipeManager is read-only. Never mutate its backing collections.
                EmiReloadManager.reload();
                return;
            }
            if (outdated && pending) {
                if (tick < earliest) return;
                LoggerFactory.getLogger("Chemiera")
                        .warn("EMI has not published the new process catalog");
            }
            pending = false;
            checked = new WeakReference<>(manager);
            if (!outdated) attempts = 0;
        }
        if (screen instanceof RecipeScreen page
                && page.getFocusedCategory() instanceof Station old) {
            if (outdated) ViewerRefresh.show(page.old);
            else restore(manager, page, old);
        }
    }

    private static boolean active(EmiRecipeManager manager) {
        var current = ViewRecipe.categories();
        boolean found = false;
        for (var category : manager.getCategories()) {
            if (!(category instanceof Station station)) continue;
            if (!station.generation.refersTo(current)) return false;
            found = true;
        }
        return found;
    }

    private static void clearPage() {
        painted.clear();
        anchor = null;
        lastDraw = -1;
        visible.clear();
    }

    /** The widget has no graphics or input handlers. It identifies the rows actually on screen. */
    static void track(WidgetHolder widgets, EmiRecipe recipe) {
        widgets.addDrawable(
                0,
                0,
                1,
                1,
                (graphics, mouseX, mouseY, delta) -> {
                    if (!(ViewerRefresh.screen() instanceof RecipeScreen page)
                            || page.getFocusedCategory() != recipe.getCategory()) return;
                    if (painted.get() != page) {
                        clearPage();
                        painted = new WeakReference<>(page);
                    }
                    if (lastDraw != tick
                            || mouseX >= 0
                                    && mouseY >= 0
                                    && mouseX < recipe.getDisplayWidth()
                                    && mouseY < recipe.getDisplayHeight()) anchor = recipe;
                    lastDraw = tick;
                    visible.put(recipe, tick);
                });
    }

    static boolean visible(EmiRecipe recipe) {
        return !outdated
                && recipe.getCategory() instanceof Station station
                && station.generation.refersTo(ViewRecipe.categories())
                && painted.get() != null
                && painted.get() == ViewerRefresh.screen()
                && visible.getOrDefault(recipe, -20L) >= tick - 4;
    }

    private static void restore(EmiRecipeManager manager, RecipeScreen page, Station old) {
        EmiRecipeCategory target = null;
        for (var category : manager.getCategories()) {
            if (category == old) return;
            if (category instanceof Station && category.getId().equals(old.getId()))
                target = category;
        }
        EmiRecipe focus = null;
        if (painted.get() == page && anchor != null && anchor.getCategory() == old) {
            for (var candidate : manager.getRecipes()) {
                if (candidate.getCategory() instanceof Station
                        && anchor.getId().equals(candidate.getId())) {
                    focus = candidate;
                    target = candidate.getCategory();
                    break;
                }
            }
        }
        clearPage();
        if (target == null || manager.getRecipes(target).isEmpty()) {
            ViewerRefresh.show(page.old);
            return;
        }
        // Direct replacement avoids pushing the obsolete screen onto EMI's navigation history.
        var tabs = new LinkedHashMap<EmiRecipeCategory, List<EmiRecipe>>();
        tabs.put(target, new ArrayList<>(manager.getRecipes(target)));
        var replacement = new RecipeScreen(page.old, tabs);
        ViewerRefresh.show(replacement);
        if (focus != null) replacement.focusRecipe(focus);
    }
}
