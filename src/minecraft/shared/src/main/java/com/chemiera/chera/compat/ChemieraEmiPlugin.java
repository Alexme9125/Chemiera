package com.chemiera.chera.compat;

import com.chemiera.chera.Chemiera;
import com.chemiera.chera.compat.ViewRecipe.Ingredient;
import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.BasicEmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.WidgetHolder;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** EMI workstations with native fluid stacks, process fixtures and chance-weighted outputs. */
@EmiEntrypoint
public final class ChemieraEmiPlugin implements EmiPlugin {
    @Override
    public void register(EmiRegistry registry) {
        EmiLive.install();
        var snapshot = ViewRecipe.categories();
        var transfer =
                new EmiLive.Station(
                        "fluid_transfer", EmiStack.of(Chemiera.item("mhera:fluid_cell")), snapshot);
        registry.addCategory(transfer);
        var seen = new HashSet<String>();
        snapshot.forEach(
                (path, batches) -> {
                    var icon =
                            EmiStack.of(
                                    Chemiera.stack(
                                            com.chemiera.chera.machine.MachineRules.icon(path), 1));
                    var category = new EmiLive.Station(path, icon, snapshot);
                    registry.addCategory(category);
                    registry.addWorkstation(category, icon);
                    for (var batch : batches) {
                        registry.addRecipe(new Batch(category, batch));
                        for (var ingredient : batch.inputs())
                            containers(registry, transfer, ingredient, false, seen);
                        for (var product : batch.outputs())
                            containers(registry, transfer, product, true, seen);
                    }
                });
    }

    // Show only directions supported by actual inlet or product tanks. An empty shell is always
    // returned.
    private static void containers(
            EmiRegistry registry,
            EmiRecipeCategory category,
            Ingredient part,
            boolean fill,
            Set<String> seen) {
        if (!part.fluid() || !seen.add((fill ? "fill/" : "pour/") + part.part().id())) return;
        for (var vessel : part.vessels())
            registry.addRecipe(new Transfer(category, part.part().id(), vessel, fill));
    }

    private static final class Transfer extends BasicEmiRecipe {
        Transfer(
                EmiRecipeCategory category, String medium, ViewRecipe.Vessel vessel, boolean fill) {
            super(
                    category,
                    Chemiera.id((fill ? "/fill/" : "/pour/") + vessel.filled().replace(':', '/')),
                    160,
                    42);
            var shell = EmiStack.of(Chemiera.item(vessel.shell()));
            var full = EmiStack.of(Chemiera.item(vessel.filled()));
            var volume = EmiStack.of(Chemiera.fluid(medium), 1000);
            if (fill) {
                inputs.add(shell);
                inputs.add(volume);
                outputs.add(full);
            } else {
                inputs.add(full);
                outputs.add(volume);
                outputs.add(shell);
            }
        }

        @Override
        public boolean supportsRecipeTree() {
            return false;
        }

        @Override
        public void addWidgets(WidgetHolder widgets) {
            EmiLive.track(widgets, this);
            for (int i = 0; i < inputs.size(); i++) widgets.addSlot(inputs.get(i), 19 + 20 * i, 3);
            widgets.addFillingArrow(68, 4, 800);
            for (int i = 0; i < outputs.size(); i++)
                widgets.addSlot(outputs.get(i), 104 + 20 * i, 3).recipeContext(this);
            Batch.label(widgets, Component.translatable("gui.chera.transfer_hint"), 29, 0xff245f5b);
        }
    }

    /** Recipe object published by the EMI manager for one complete process snapshot. */
    public static final class Batch extends BasicEmiRecipe {
        private final ViewRecipe batch;

        Batch(EmiRecipeCategory category, ViewRecipe batch) {
            super(
                    category,
                    Chemiera.id("/process/" + batch.viewerPath()),
                    ViewRecipe.WIDTH,
                    ViewRecipe.HEIGHT);
            this.batch = batch;
            for (var ingredient : batch.inputs()) {
                var stack = stack(ingredient);
                inputs.add(
                        ingredient.alternative() == null
                                ? stack
                                : EmiIngredient.of(
                                        List.of(
                                                stack,
                                                EmiStack.of(
                                                        Chemiera.stack(
                                                                ingredient.alternative(),
                                                                ingredient.part().amount()))),
                                        ingredient.part().amount()));
            }
            batch.fixtures().forEach(ingredient -> catalysts.add(stack(ingredient)));
            batch.outputs().forEach(ingredient -> outputs.add(stack(ingredient)));
        }

        /** Duration attached to this EMI recipe, in game ticks. */
        public int ticks() {
            return batch.ticks();
        }

        /** True after this exact recipe has drawn on the current EMI recipe page. */
        public boolean wasDrawn() {
            return EmiLive.visible(this);
        }

        private static EmiStack stack(Ingredient ingredient) {
            var part = ingredient.part();
            var stack =
                    ingredient.fluid()
                            ? EmiStack.of(Chemiera.fluid(part.id()), part.amount())
                            : EmiStack.of(Chemiera.stack(part.id(), part.amount()));
            return stack.setChance(part.chance() / 10000f);
        }

        @Override
        public boolean supportsRecipeTree() {
            return !batch.inputs().isEmpty() && !batch.outputs().isEmpty();
        }

        @Override
        public void addWidgets(WidgetHolder widgets) {
            EmiLive.track(widgets, this);
            slots(widgets, 0, batch.inputs(), inputs);
            slots(widgets, 1, batch.fixtures(), catalysts);
            slots(widgets, 2, batch.outputs(), outputs);
            if (catalysts.isEmpty())
                widgets.addFillingArrow(68, 21, Math.max(1000, batch.ticks() * 50));
            else widgets.addText(Component.literal("›"), 93, 26, 0xff236b66, false);
            label(widgets, batch.power(), 62, 0xff245f5b);
            label(widgets, batch.info(), 75, 0xff353a42);
            widgets.addTooltipText(
                    batch.details(), 0, 59, ViewRecipe.WIDTH, ViewRecipe.HEIGHT - 59);
        }

        private void slots(
                WidgetHolder widgets,
                int group,
                List<Ingredient> parts,
                List<? extends EmiIngredient> stacks) {
            for (int i = 0; i < parts.size(); i++) {
                var slot =
                        widgets.addSlot(
                                stacks.get(i),
                                ViewRecipe.x(group, i, parts.size()),
                                ViewRecipe.y(group, i, parts.size()));
                if (group == 1) slot.catalyst(true);
                if (group == 2) slot.recipeContext(this);
                if (!parts.get(i).role().isEmpty() || parts.get(i).part().bonus() > 0) {
                    slot.appendTooltip(parts.get(i).annotation());
                }
            }
        }

        private static void label(WidgetHolder widgets, Component label, int y, int color) {
            var font = Minecraft.getInstance().font;
            String text = label.getString();
            if (font.width(text) > 156) text = font.plainSubstrByWidth(text, 147) + "…";
            widgets.addText(
                    Component.literal(text),
                    (ViewRecipe.WIDTH - font.width(text)) / 2,
                    y,
                    color,
                    false);
        }
    }
}
