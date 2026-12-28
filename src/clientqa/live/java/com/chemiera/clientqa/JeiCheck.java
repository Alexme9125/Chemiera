package com.chemiera.clientqa;

import com.chemiera.chera.Chemiera;
import com.chemiera.chera.compat.JeiLive;
import com.chemiera.chera.compat.JeiLive.RecipeInfo;
import com.chemiera.chera.compat.ViewerRefresh;
import java.util.List;
import java.util.Objects;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.slf4j.LoggerFactory;

/**
 * Uses public JEI lookups and actual category drawing. No recipe is read from Chemiera's catalog.
 */
final class JeiCheck {
    private static final String MILL = "slow_mill", PROFILES = "machine_profiles";
    private static final String CHARCOAL = "charcoal_milling",
            STONE = "stoneworks:milling/stone",
            SAND = "fieldwork:assay_sand";

    private JeiCheck() {}

    private static String waiting;

    private static boolean waitFor(String detail) {
        if (!detail.equals(waiting)) {
            LoggerFactory.getLogger("ChemieraQA").info("JEI waiting for {}", detail);
            waiting = detail;
        }
        return false;
    }

    private static List<RecipeInfo> rows(
            IJeiRuntime runtime, String path, ItemStack input, RecipeIngredientRole role) {
        var manager = runtime.getRecipeManager();
        var type = manager.getRecipeType(Chemiera.id(path)).orElse(null);
        if (type == null) return List.of();
        var lookup = manager.createRecipeLookup(type);
        if (!input.isEmpty()) {
            var focus =
                    runtime.getJeiHelpers()
                            .getFocusFactory()
                            .createFocus(role, VanillaTypes.ITEM_STACK, input);
            lookup = lookup.limitFocus(List.of(focus));
        }
        return lookup.get().map(JeiLive::describe).filter(Objects::nonNull).toList();
    }

    private static boolean check(List<RecipeInfo> rows, String id, String machine, int ticks) {
        var found = rows.stream().filter(row -> row.id().equals(id)).toList();
        return ticks == 0
                ? found.isEmpty()
                : found.size() == 1
                        && found.get(0).machine().equals(machine)
                        && found.get(0).ticks() == ticks
                        && found.get(0).fe() == 16;
    }

    static boolean matches(boolean enabled) {
        var runtime = JeiLive.runtime();
        if (runtime == null) return waitFor("runtime");
        var mill = rows(runtime, MILL, ItemStack.EMPTY, RecipeIngredientRole.INPUT);
        var additional = rows(runtime, PROFILES, ItemStack.EMPTY, RecipeIngredientRole.INPUT);
        if (!check(mill, CHARCOAL, MILL, ClientTour.expectedTicks(enabled)))
            return waitFor(
                    "charcoal duration "
                            + (ClientTour.expectedTicks(enabled))
                            + ", actual "
                            + mill.stream().filter(r -> r.id().contains("charcoal")).toList());
        if (!check(mill, STONE, MILL, enabled ? 120 : 0))
            return waitFor("stoneworks rows enabled=" + enabled);
        if (!check(additional, SAND, "fieldwork:assay_station", enabled ? 80 : 0))
            return waitFor("assay station enabled=" + enabled + " actual " + additional);
        if (!check(
                rows(runtime, MILL, new ItemStack(Items.CHARCOAL), RecipeIngredientRole.INPUT),
                CHARCOAL,
                MILL,
                ClientTour.expectedTicks(enabled))) return waitFor("charcoal ingredient focus");
        if (!check(
                        rows(
                                runtime,
                                MILL,
                                new ItemStack(Items.COBBLESTONE),
                                RecipeIngredientRole.INPUT),
                        STONE,
                        MILL,
                        enabled ? 120 : 0)
                || !check(
                        rows(
                                runtime,
                                MILL,
                                new ItemStack(Items.GRAVEL),
                                RecipeIngredientRole.OUTPUT),
                        STONE,
                        MILL,
                        enabled ? 120 : 0)) return waitFor("stoneworks indexes enabled=" + enabled);
        if (!check(
                        rows(
                                runtime,
                                PROFILES,
                                new ItemStack(Items.SAND),
                                RecipeIngredientRole.INPUT),
                        SAND,
                        "fieldwork:assay_station",
                        enabled ? 80 : 0)
                || !check(
                        rows(
                                runtime,
                                PROFILES,
                                new ItemStack(Items.CLAY_BALL),
                                RecipeIngredientRole.OUTPUT),
                        SAND,
                        "fieldwork:assay_station",
                        enabled ? 80 : 0)) return waitFor("assay indexes enabled=" + enabled);
        var manager = runtime.getRecipeManager();
        var type = manager.getRecipeType(Chemiera.id(PROFILES)).orElse(null);
        boolean visible =
                type != null
                        && manager.createRecipeCategoryLookup()
                                .limitTypes(List.of(type))
                                .get()
                                .findAny()
                                .isPresent();
        if (visible != !additional.isEmpty())
            return waitFor("profile tab visibility enabled=" + enabled);
        return true;
    }

    private static <T> boolean openRow(
            IJeiRuntime runtime, IRecipeCategory<T> category, boolean enabled) {
        var chosen =
                runtime.getRecipeManager()
                        .createRecipeLookup(category.getRecipeType())
                        .get()
                        .filter(row -> isCharcoal(JeiLive.describe(row), enabled))
                        .toList();
        if (chosen.size() != 1) return waitFor("one live charcoal recipe");
        runtime.getRecipesGui().showRecipes(category, chosen, List.of());
        waiting = null;
        return true;
    }

    static boolean openAssay() {
        var runtime = JeiLive.runtime();
        if (runtime == null) return false;
        var manager = runtime.getRecipeManager();
        var type = manager.getRecipeType(Chemiera.id(PROFILES)).orElse(null);
        return type != null && showAssay(runtime, manager.getRecipeCategory(type));
    }

    private static <T> boolean showAssay(IJeiRuntime runtime, IRecipeCategory<T> category) {
        var rows =
                runtime.getRecipeManager()
                        .createRecipeLookup(category.getRecipeType())
                        .get()
                        .filter(
                                row -> {
                                    var info = JeiLive.describe(row);
                                    return info != null && SAND.equals(info.id());
                                })
                        .toList();
        if (rows.size() != 1) return false;
        runtime.getRecipesGui().showRecipes(category, rows, List.of());
        return true;
    }

    static boolean assayVisible() {
        var row = JeiLive.visible(ViewerRefresh.screen());
        return row != null && SAND.equals(row.id());
    }

    static boolean assayGone() {
        return !(ViewerRefresh.screen() instanceof mezz.jei.api.runtime.IRecipesGui)
                && ViewerRefresh.screen() != JeiLive.runtime().getRecipesGui();
    }

    static boolean open(boolean enabled) {
        var runtime = JeiLive.runtime();
        if (runtime == null) return false;
        var manager = runtime.getRecipeManager();
        var type = manager.getRecipeType(Chemiera.id(MILL)).orElse(null);
        return type != null && openRow(runtime, manager.getRecipeCategory(type), enabled);
    }

    private static boolean isCharcoal(RecipeInfo row, boolean enabled) {
        return row != null
                && row.id().equals(CHARCOAL)
                && row.machine().equals(MILL)
                && row.ticks() == (ClientTour.expectedTicks(enabled))
                && row.fe() == 16;
    }

    static boolean visible(boolean enabled) {
        var screen = ViewerRefresh.screen();
        var observed = JeiLive.visible(screen);
        if (isCharcoal(observed, enabled)) return true;
        return waitFor(
                "painted charcoal "
                        + (ClientTour.expectedTicks(enabled))
                        + " t, got "
                        + observed
                        + " on "
                        + (screen == null ? "no screen" : screen.getClass().getName())
                        + " gui="
                        + (JeiLive.runtime() == null
                                ? "none"
                                : JeiLive.runtime().getRecipesGui().getClass().getName()));
    }
}
