package com.chemiera.chera.compat;

import com.chemiera.chera.Chemiera;
import java.lang.ref.WeakReference;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import mezz.jei.api.runtime.IRecipesGui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** Client-only lifecycle for JEI. Other integrations have no dependency on this class. */
public abstract class JeiLive implements IModPlugin {
    private static final String OWNER = "chera:jei";
    private static JeiLive active;
    private static Reopen pending;

    private record Reopen(
            WeakReference<Object> connection,
            WeakReference<Screen> old,
            WeakReference<Screen> parent,
            String id,
            long deadline) {}

    private IJeiRuntime runtime;
    private final Set<String> hidden = new HashSet<>();
    final Map<String, JeiCategory> categories = new LinkedHashMap<>();
    JeiCatalog catalog;
    private Screen painted;
    private Screen parent;
    private ViewRecipe shown;
    private ViewRecipe stale;
    private int age;

    abstract JeiCategory create(String path, IDrawable icon);

    @Override
    public final void registerCategories(IRecipeCategoryRegistration registration) {
        var helpers = registration.getJeiHelpers();
        catalog = new JeiCatalog(helpers.getPlatformFluidHelper().getFluidIngredientType());
        categories.clear();
        for (String path : JeiCatalog.paths()) {
            var icon =
                    helpers.getGuiHelper()
                            .createDrawableItemStack(Chemiera.stack(JeiCatalog.icon(path), 1));
            var category = create(path, icon);
            categories.put(path, category);
            registration.addRecipeCategories(category);
        }
    }

    @Override
    public final void onRuntimeAvailable(IJeiRuntime runtime) {
        if (active != null) active.onRuntimeUnavailable();
        active = this;
        this.runtime = runtime;
        ViewerRefresh.listen(OWNER, this::refresh);
        ViewerRefresh.everyTick(OWNER, this::tick);
        refresh();
    }

    @Override
    public final void onRuntimeUnavailable() {
        if (active == this) {
            // Some JEI builds close the GUI before dispatching this callback. The tick listener
            // already drops pages dismissed by the player. Carry only a just-painted page across
            // the synchronous restart, never the old runtime, recipe object or screen itself.
            var connection = Minecraft.getInstance().getConnection();
            var screen = ViewerRefresh.screen();
            if (connection != null
                    && shown != null
                    && painted != null
                    && (painted == runtime.getRecipesGui() || painted instanceof IRecipesGui)
                    && (screen == painted || screen == parent || screen == null)) {
                pending =
                        new Reopen(
                                new WeakReference<>(connection),
                                new WeakReference<>(painted),
                                new WeakReference<>(parent),
                                shown.id(),
                                System.nanoTime() + 10_000_000_000L);
            } else pending = null;
            active = null;
            ViewerRefresh.unlisten(OWNER);
        }
        hidden.clear();
        runtime = null;
        resetScreen();
    }

    private void refresh() {
        if (runtime == null) return;
        catalog.refresh();
        var manager = runtime.getRecipeManager();
        categories.forEach(
                (path, category) -> {
                    boolean empty = catalog.queries(path).getAllRecipes().isEmpty();
                    if (empty && hidden.add(path))
                        manager.hideRecipeCategory(category.getRecipeType());
                    else if (!empty && hidden.remove(path))
                        manager.unhideRecipeCategory(category.getRecipeType());
                });
        if (shown != null && !shown.equals(catalog.find(shown.id()))) stale = shown;
    }

    private void resetScreen() {
        painted = null;
        parent = null;
        shown = null;
        stale = null;
        age = 0;
    }

    // A JEI layout already on screen owns its old ingredient widgets. Rebuild it between frames,
    // only for an actual JEI screen whose Chemiera recipe just changed.
    private void tick() {
        if (runtime == null) return;
        if (pending != null) {
            var request = pending;
            pending = null;
            var connection = Minecraft.getInstance().getConnection();
            var current = ViewerRefresh.screen();
            if (connection != null
                    && connection == request.connection.get()
                    && System.nanoTime() - request.deadline < 0
                    && (current == null
                            || current == request.parent.get()
                            || current == request.old.get())) {
                var next = catalog.find(request.id);
                if (current != null && current == request.old.get())
                    ViewerRefresh.show(request.parent.get());
                if (next != null)
                    runtime.getRecipesGui()
                            .showRecipes(
                                    categories.get(JeiCatalog.section(next)),
                                    List.of(next),
                                    List.of());
            }
        }
        if (painted == null) return;
        var screen = ViewerRefresh.screen();
        if (screen != painted || ++age > 5) {
            resetScreen();
            return;
        }
        if (stale == null) return;
        var gui = runtime.getRecipesGui();
        var next = catalog.find(stale.id());
        resetScreen();
        if (screen != gui && !(screen instanceof IRecipesGui)) return;
        ViewerRefresh.show(gui.getParentScreen().orElse(null));
        if (next != null)
            gui.showRecipes(categories.get(JeiCatalog.section(next)), List.of(next), List.of());
    }

    static void painted(ViewRecipe row) {
        var current = active;
        if (current == null) return;
        var screen = ViewerRefresh.screen();
        if (screen == null) return;
        if (screen != current.painted) current.resetScreen();
        current.painted = screen;
        current.parent = current.runtime.getRecipesGui().getParentScreen().orElse(null);
        current.shown = row;
        current.age = 0;
        if (!row.equals(current.catalog.find(row.id()))) current.stale = row;
    }

    /** Returns JEI's current public runtime or null while the plugin is not available. */
    public static IJeiRuntime runtime() {
        return active == null ? null : active.runtime;
    }

    /** Stable fields exposed for read-only integration checks against the actual manager. */
    public record RecipeInfo(String id, String machine, int ticks, int fe) {}

    /** Identifies a Chemiera row returned by a JEI recipe lookup. */
    public static RecipeInfo describe(Object value) {
        return value instanceof ViewRecipe recipe
                ? new RecipeInfo(recipe.id(), recipe.machine(), recipe.ticks(), recipe.fe())
                : null;
    }

    /** Most recently painted Chemiera row on the given screen, never a predicted lookup. */
    public static RecipeInfo visible(Screen screen) {
        var current = active;
        return current == null
                        || screen == null
                        || current.painted != screen
                        || current.stale != null
                ? null
                : describe(current.shown);
    }
}
