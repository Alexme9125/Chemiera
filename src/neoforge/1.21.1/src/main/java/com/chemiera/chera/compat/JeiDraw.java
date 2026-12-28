package com.chemiera.chera.compat;

import com.machinera.mhera.gui.PanelGraphics;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.RecipeIngredientRole;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/** Bridge the native GUI drawing context to Machinera's panel canvas. */
abstract class JeiDraw extends JeiCategory {
    JeiDraw(String path, IDrawable icon) {
        super(path, icon, RecipeIngredientRole.CATALYST);
    }

    @Override
    public void draw(
            ViewRecipe recipe, IRecipeSlotsView slots, GuiGraphics graphics, double x, double y) {
        panel(PanelGraphics.at(graphics, Minecraft.getInstance().font, 0, 0), recipe);
    }
}
