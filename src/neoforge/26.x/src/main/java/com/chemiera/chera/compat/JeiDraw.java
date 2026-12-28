package com.chemiera.chera.compat;

import com.machinera.mhera.gui.PanelGraphics;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.RecipeIngredientRole;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Bridge the native GUI drawing context to Machinera's panel canvas. */
abstract class JeiDraw extends JeiCategory {
    JeiDraw(String path, IDrawable icon) {
        super(path, icon, RecipeIngredientRole.CRAFTING_STATION);
    }

    @Override
    public void draw(
            ViewRecipe recipe,
            IRecipeSlotsView slots,
            GuiGraphicsExtractor graphics,
            double x,
            double y) {
        panel(PanelGraphics.at(graphics, Minecraft.getInstance().font, 0, 0), recipe);
    }
}
