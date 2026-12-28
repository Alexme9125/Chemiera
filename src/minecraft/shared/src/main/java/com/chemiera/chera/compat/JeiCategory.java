package com.chemiera.chera.compat;

import com.chemiera.chera.Chemiera;
import com.chemiera.chera.compat.ViewRecipe.Ingredient;
import com.machinera.mhera.gui.PanelCanvas;
import java.util.List;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.network.chat.Component;

/** Shared JEI layout. The drawing context and recipe type are supplied by the platform. */
abstract class JeiCategory implements IRecipeCategory<ViewRecipe> {
    private final String machine;
    private final IDrawable icon;
    private final RecipeIngredientRole fixtureRole;

    JeiCategory(String machine, IDrawable icon, RecipeIngredientRole fixtureRole) {
        this.machine = machine;
        this.icon = icon;
        this.fixtureRole = fixtureRole;
    }

    @Override
    public int getWidth() {
        return ViewRecipe.WIDTH;
    }

    @Override
    public int getHeight() {
        return ViewRecipe.HEIGHT + (JeiCatalog.PROFILES.equals(machine) ? 19 : 0);
    }

    @Override
    public Component getTitle() {
        return JeiCatalog.PROFILES.equals(machine)
                ? Component.translatable("gui.chera.jei_profiles")
                : ViewRecipe.title(machine);
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder layout, ViewRecipe batch, IFocusGroup focus) {
        slots(layout, 0, batch.inputs(), RecipeIngredientRole.INPUT);
        slots(layout, 1, batch.fixtures(), fixtureRole);
        slots(layout, 2, batch.outputs(), RecipeIngredientRole.OUTPUT);
    }

    private void slots(
            IRecipeLayoutBuilder layout,
            int group,
            List<Ingredient> parts,
            RecipeIngredientRole role) {
        for (int i = 0; i < parts.size(); i++) {
            var ingredient = parts.get(i);
            var part = ingredient.part();
            var slot =
                    layout.addSlot(
                                    role,
                                    ViewRecipe.x(group, i, parts.size()) + 1,
                                    ViewRecipe.y(group, i, parts.size())
                                            + 1
                                            + (JeiCatalog.PROFILES.equals(machine) ? 10 : 0))
                            .setStandardSlotBackground();
            ChemieraJeiPlugin.bind(slot, ingredient);
            if (ingredient.fluid()) {
                slot.setFluidRenderer(part.amount(), false, 16, 16);
                var vessels = ingredient.vessels();
                if (!vessels.isEmpty())
                    layout.addInvisibleIngredients(role)
                            .addItemStacks(
                                    vessels.stream()
                                            .map(v -> Chemiera.stack(v.filled(), 1))
                                            .toList());
            }
            if (part.variable() || !ingredient.role().isEmpty())
                slot.addRichTooltipCallback(
                        (view, tooltip) -> tooltip.add(ingredient.annotation()));
        }
    }

    @Override
    public void getTooltip(
            ITooltipBuilder tip, ViewRecipe batch, IRecipeSlotsView slots, double x, double y) {
        if (y >= (JeiCatalog.PROFILES.equals(machine) ? 78 : 59)) batch.details().forEach(tip::add);
    }

    static void panel(PanelCanvas canvas, ViewRecipe batch) {
        JeiLive.painted(batch);
        boolean profile = batch.machine().contains(":");
        int center = profile ? 10 : 0;
        int text = profile ? 19 : 0;
        int start = batch.fixtures().isEmpty() ? 66 : 91;
        canvas.fill(start, 29 + center, 97, 31 + center, 0xff24766a);
        for (int i = 0; i < 4; i++)
            canvas.fill(95 + i, 26 + i + center, 96 + i, 34 - i + center, 0xff24766a);
        canvas.fill(1, 59 + text, 159, 60 + text, 0xff8aa6a2);
        canvas.fittedText(batch.power(), 80, 63 + text, 156, 0xff225c56);
        canvas.fittedText(
                profile ? ViewRecipe.title(batch.machine()) : batch.info(),
                80,
                75 + text,
                156,
                0xff353a42);
    }
}
