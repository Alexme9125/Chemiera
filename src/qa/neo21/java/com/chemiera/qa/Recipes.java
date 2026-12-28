package com.chemiera.qa;

import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;

final class Recipes {
    private Recipes() {}

    static ItemStack craft(ServerLevel level, ItemStack ash) {
        var grid = CraftingInput.of(2, 1, List.of(ash, new ItemStack(Items.BONE_MEAL)));
        var recipe =
                level.getRecipeManager()
                        .getRecipeFor(RecipeType.CRAFTING, grid, level)
                        .orElseThrow();
        return recipe.value().assemble(grid, level.registryAccess());
    }

    static ItemStack grid(ServerLevel level, ItemStack... data) {
        var slots = new java.util.ArrayList<ItemStack>(List.of(data));
        while (slots.size() < 9) slots.add(ItemStack.EMPTY);
        var grid = CraftingInput.of(3, 3, slots);
        var recipe =
                level.getRecipeManager()
                        .getRecipeFor(RecipeType.CRAFTING, grid, level)
                        .orElse(null);
        if (recipe == null) return ItemStack.EMPTY;
        return recipe.value().assemble(grid, level.registryAccess());
    }
}
