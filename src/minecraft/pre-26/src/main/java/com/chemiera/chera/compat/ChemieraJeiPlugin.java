package com.chemiera.chera.compat;

import com.chemiera.chera.Chemiera;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.registration.IAdvancedRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import net.minecraft.resources.ResourceLocation;

/** JEI's public dynamic recipe provider reads the current server snapshot on each lookup. */
@JeiPlugin
public final class ChemieraJeiPlugin extends JeiLive {
    @Override
    public ResourceLocation getPluginUid() {
        return Chemiera.id("processing");
    }

    static void bind(IRecipeSlotBuilder slot, ViewRecipe.Ingredient ingredient) {
        var part = ingredient.part();
        if (ingredient.fluid()) slot.addFluidStack(Chemiera.fluid(part.id()), part.amount());
        else slot.addItemStack(Chemiera.stack(part.id(), part.amount()));
        if (ingredient.alternative() != null)
            slot.addItemStack(Chemiera.stack(ingredient.alternative(), part.amount()));
    }

    @Override
    JeiCategory create(String path, IDrawable icon) {
        var type = RecipeType.create("chera", path, ViewRecipe.class);
        return new JeiDraw(path, icon) {
            @Override
            public RecipeType<ViewRecipe> getRecipeType() {
                return type;
            }

            @Override
            public ResourceLocation getRegistryName(ViewRecipe row) {
                return Chemiera.id("process/" + row.viewerPath());
            }
        };
    }

    @Override
    public void registerAdvanced(IAdvancedRegistration registration) {
        categories.forEach(
                (path, category) ->
                        registration.addTypedRecipeManagerPlugin(
                                category.getRecipeType(), catalog.queries(path)));
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        categories.forEach(
                (path, category) ->
                        registration.addRecipeCatalyst(
                                Chemiera.stack(JeiCatalog.icon(path), 1),
                                category.getRecipeType()));
    }
}
