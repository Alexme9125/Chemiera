package com.chemiera.qa;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;

final class Recipes {
    private Recipes() {}

    static ItemStack craft(ServerLevel level, ItemStack ash) {
        var dummy = ChestMenu.threeRows(1, Ports.operator(level).getInventory());
        var grid = new CraftingContainer(dummy, 2, 2);
        grid.setItem(0, ash);
        grid.setItem(1, new ItemStack(Items.BONE_MEAL));
        var recipe =
                level.getRecipeManager()
                        .getRecipeFor(RecipeType.CRAFTING, grid, level)
                        .orElseThrow();
        return recipe.assemble(grid);
    }

    static ItemStack grid(ServerLevel level, ItemStack... data) {
        var dummy = ChestMenu.threeRows(1, Ports.operator(level).getInventory());
        var grid = new CraftingContainer(dummy, 3, 3);
        for (int i = 0; i < data.length; i++) grid.setItem(i, data[i]);
        var recipe =
                level.getRecipeManager()
                        .getRecipeFor(RecipeType.CRAFTING, grid, level)
                        .orElse(null);
        if (recipe == null) return ItemStack.EMPTY;
        return recipe.assemble(grid);
    }
}
