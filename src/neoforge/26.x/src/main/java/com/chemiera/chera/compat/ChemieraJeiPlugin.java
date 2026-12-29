package com.chemiera.chera.compat;

import com.chemiera.chera.Chemiera;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.registration.IAdvancedRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import net.minecraft.resources.Identifier;

/** JEI's public dynamic recipe provider reads the current server snapshot on each lookup. */
@JeiPlugin
public final class ChemieraJeiPlugin extends JeiLive {
    @Override
    public Identifier getPluginUid() {
        return Chemiera.id("processing");
    }

    static void bind(IRecipeSlotBuilder slot, ViewRecipe.Ingredient ingredient) {
        var part = ingredient.part();
        if (ingredient.fluid()) slot.add(Chemiera.fluid(part.id()), part.amount());
        else slot.add(Chemiera.stack(part.id(), part.amount()));
        if (ingredient.alternative() != null)
            slot.add(Chemiera.stack(ingredient.alternative(), part.amount()));
    }

    @Override
    JeiCategory create(String path, IDrawable icon) {
        var type = IRecipeType.create("chera", path, ViewRecipe.class);
        return new JeiDraw(path, icon) {
            @Override
            public IRecipeType<ViewRecipe> getRecipeType() {
                return type;
            }

            @Override
            public Identifier getIdentifier(ViewRecipe row) {
                return Chemiera.id("process/" + row.viewerPath());
            }
        };
    }

    @Override
    public void registerAdvanced(IAdvancedRegistration registration) {
        categories.forEach(
                (path, category) ->
                        registration.addSimpleRecipeManagerPlugin(
                                category.getRecipeType(), catalog.queries(path)));
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        categories.forEach(
                (path, category) ->
                        registration.addCraftingStation(
                                category.getRecipeType(),
                                Chemiera.stack(JeiCatalog.icon(path), 1)));
    }
}
