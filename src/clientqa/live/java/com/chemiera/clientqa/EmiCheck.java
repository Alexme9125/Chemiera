package com.chemiera.clientqa;

import com.chemiera.chera.Chemiera;
import com.chemiera.chera.compat.ChemieraEmiPlugin.Batch;
import dev.emi.emi.api.EmiApi;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeManager;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.runtime.EmiReloadManager;
import dev.emi.emi.screen.RecipeScreen;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.item.Items;
import org.slf4j.LoggerFactory;

/** Observe the real EMI manager, the recipe category actually in focus and the rendered row. */
final class EmiCheck {
    private static final String MILL = "charcoal_milling";
    private static final String STONE = "stoneworks/milling/stone";
    private static final String ASSAY = "fieldwork/assay_sand";
    private static String waiting;

    private EmiCheck() {}

    private static boolean waitFor(String what) {
        if (!what.equals(waiting)) {
            waiting = what;
            LoggerFactory.getLogger("ChemieraQA").info("EMI waiting for {}", what);
        }
        return false;
    }

    private static int count(List<EmiRecipe> recipes, String path) {
        var id = Chemiera.id("/process/" + path);
        return (int) recipes.stream().filter(r -> id.equals(r.getId())).count();
    }

    private static Batch charcoal(EmiRecipeManager manager) {
        var id = Chemiera.id("/process/" + MILL);
        for (var row : manager.getRecipes())
            if (id.equals(row.getId()) && row instanceof Batch b) return b;
        return null;
    }

    static boolean matches(boolean enabled) {
        if (!EmiReloadManager.isLoaded()) return waitFor("EMI index");
        var manager = EmiApi.getRecipeManager();
        if (manager == null) return waitFor("EMI manager");
        var row = charcoal(manager);
        int ticks = ClientTour.expectedTicks(enabled);
        if (row == null || row.ticks() != ticks || count(manager.getRecipes(), MILL) != 1)
            return waitFor("one charcoal_milling at " + ticks + " t");
        if (!row.getCategory().getId().equals(Chemiera.id("slow_mill"))
                || !manager.getRecipes(row.getCategory()).contains(row))
            return waitFor("slow mill category");
        int expected = enabled ? 1 : 0;
        if (count(manager.getRecipes(), STONE) != expected
                || count(manager.getRecipes(row.getCategory()), STONE) != expected
                || count(manager.getRecipesByInput(EmiStack.of(Items.COBBLESTONE)), STONE)
                        != expected
                || count(manager.getRecipesByOutput(EmiStack.of(Items.GRAVEL)), STONE) != expected)
            return waitFor("stoneworks recipe and indexes x" + expected);
        var station = Chemiera.id("fieldwork/assay_station");
        var stations =
                manager.getCategories().stream().filter(c -> station.equals(c.getId())).toList();
        if (stations.size() != expected
                || count(manager.getRecipes(), ASSAY) != expected
                || count(manager.getRecipesByInput(EmiStack.of(Items.SAND)), ASSAY) != expected
                || count(manager.getRecipesByOutput(EmiStack.of(Items.CLAY_BALL)), ASSAY)
                        != expected
                || enabled && count(manager.getRecipes(stations.get(0)), ASSAY) != 1)
            return waitFor("assay station and indexes x" + expected);
        return true;
    }

    private static Batch assay() {
        var id = Chemiera.id("/process/" + ASSAY);
        for (var row : EmiApi.getRecipeManager().getRecipes())
            if (id.equals(row.getId()) && row instanceof Batch batch) return batch;
        return null;
    }

    static boolean openAssay() {
        var game = Minecraft.getInstance();
        var row = assay();
        if (row == null || game.player == null) return false;
        if (!(LiveAccess.screen(game) instanceof AbstractContainerScreen<?>))
            LiveAccess.show(game, new InventoryScreen(game.player));
        EmiApi.displayRecipeCategory(row.getCategory());
        EmiApi.focusRecipe(row);
        return LiveAccess.screen(game) instanceof RecipeScreen;
    }

    static boolean assayVisible() {
        var row = assay();
        return row != null && row.wasDrawn();
    }

    static boolean assayGone() {
        return !(LiveAccess.screen(Minecraft.getInstance()) instanceof RecipeScreen);
    }

    static boolean open(boolean enabled) {
        if (!matches(enabled)) return false;
        var game = Minecraft.getInstance();
        if (game.player == null) return false;
        var row = charcoal(EmiApi.getRecipeManager());
        if (row == null) return false;
        if (!(LiveAccess.screen(game) instanceof AbstractContainerScreen<?>)
                && !(LiveAccess.screen(game) instanceof RecipeScreen))
            LiveAccess.show(game, new InventoryScreen(game.player));
        EmiApi.displayRecipeCategory(row.getCategory());
        EmiApi.focusRecipe(row);
        return LiveAccess.screen(game) instanceof RecipeScreen || waitFor("recipe screen");
    }

    static boolean visible(boolean enabled) {
        if (!matches(enabled)) return false;
        var game = Minecraft.getInstance();
        var row = charcoal(EmiApi.getRecipeManager());
        if (row == null
                || !(LiveAccess.screen(game) instanceof RecipeScreen page)
                || page.getFocusedCategory() != row.getCategory())
            return waitFor("published category on screen");
        if (!row.wasDrawn()) return waitFor("live charcoal_milling widget");
        String state =
                "charcoal_milling "
                        + row.ticks()
                        + " t, stoneworks="
                        + enabled
                        + ", assay="
                        + enabled;
        if (!state.equals(waiting)) {
            LoggerFactory.getLogger("ChemieraQA").info("CHERA-QA EMI visible {}", state);
            waiting = state;
        }
        return true;
    }
}
