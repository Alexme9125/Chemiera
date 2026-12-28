package com.chemiera.chera.compat;

import com.chemiera.chera.Chemiera;
import com.chemiera.chera.compat.ViewRecipe.Ingredient;
import com.chemiera.chera.machine.ProcessMenu;
import com.wikiera.core.api.EraRecipeProvider;
import com.wikiera.core.model.WikiBlock;
import com.wikiera.core.model.WikiItemStack;
import com.wikiera.core.model.WikiMachineRecipe;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/** Wikiera SPI. Look up fluids by registry id, named cell or bucket. */
public final class ChemieraRecipes implements EraRecipeProvider {
    @Override
    public String id() {
        return "chera";
    }

    @Override
    public List<WikiMachineRecipe> getRecipesForOutput(String key) {
        return query(key, true);
    }

    @Override
    public List<WikiMachineRecipe> getRecipesForInput(String key) {
        return query(key, false);
    }

    private static List<WikiMachineRecipe> query(String key, boolean output) {
        if (key == null || key.isBlank()) return List.of();
        var results = new ArrayList<WikiMachineRecipe>();
        for (var batches : ViewRecipe.categories().values())
            for (var p : batches) {
                boolean found =
                        output
                                ? p.outputs().stream().anyMatch(i -> i.matches(key))
                                : (com.chemiera.chera.machine.MachineRules.icon(p.machine()))
                                                .equals(key)
                                        || p.inputs().stream().anyMatch(i -> i.matches(key))
                                        || p.fixtures().stream().anyMatch(i -> i.matches(key));
                if (found) results.add(convert(p));
            }
        return List.copyOf(results);
    }

    private static WikiMachineRecipe convert(ViewRecipe p) {
        var inputs = new ArrayList<>(items(p.inputs()));
        inputs.addAll(items(p.fixtures()));
        String output = p.outputs().isEmpty() ? p.info().getString() : fluids(p.outputs());
        return new WikiMachineRecipe(
                com.chemiera.chera.machine.MachineRules.icon(p.machine()),
                ViewRecipe.title(p.machine()).getString(),
                inputs,
                items(p.outputs()),
                (long) p.fe(),
                p.ticks(),
                fluids(p.inputs()),
                output,
                WikiBlock.ProgressStyle.ARROW,
                "FE");
    }

    private static List<WikiItemStack> items(List<Ingredient> parts) {
        return parts.stream()
                .filter(i -> !i.fluid())
                .map(
                        i -> {
                            var part = i.part();
                            String suffix = i.annotation().getString();
                            if (suffix.isBlank()) return WikiItemStack.of(part.id(), part.amount());
                            String text =
                                    Chemiera.stack(part.id(), 1).getHoverName().getString()
                                            + " ("
                                            + suffix
                                            + ")";
                            return new WikiItemStack(part.id(), part.amount(), text, "");
                        })
                .toList();
    }

    private static String fluids(List<Ingredient> parts) {
        return parts.stream()
                .filter(Ingredient::fluid)
                .map(
                        i -> {
                            String id = i.part().id();
                            String text = ProcessMenu.fluidName(id).getString();
                            String amount =
                                    i.role().equals("variable_rate")
                                            ? ""
                                            : i.part().amount() + " mB ";
                            String suffix = i.annotation().getString();
                            return amount + text + (suffix.isBlank() ? "" : " (" + suffix + ")");
                        })
                .collect(Collectors.joining(" + "));
    }
}
