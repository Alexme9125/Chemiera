package com.chemiera.chera.compat;

import com.machinera.mhera.gui.PanelGraphics;
import com.mojang.blaze3d.vertex.PoseStack;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.RecipeIngredientRole;
import net.minecraft.client.Minecraft;

/** Bridge the native GUI drawing context to Machinera's panel canvas. */
abstract class JeiDraw extends JeiCategory {
    JeiDraw(String path, IDrawable icon) {
        super(path, icon, RecipeIngredientRole.CATALYST);
    }

    @Override
    public void draw(
            ViewRecipe recipe, IRecipeSlotsView slots, PoseStack graphics, double x, double y) {
        panel(PanelGraphics.at(graphics, Minecraft.getInstance().font, 0, 0), recipe);
    }
}
