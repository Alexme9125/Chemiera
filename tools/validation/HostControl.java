package control;

import com.machinera.mhera.content.ChemicalReactionRecipes;
import com.machinera.mhera.content.ProcessingMachine;
import com.machinera.mhera.industrial.WorkshopRecipeRegistry;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Objects;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import org.slf4j.LoggerFactory;

/** Runtime-only test mod with no Chemiera classes or data pack on the class path. */
final class HostControl {
    private HostControl() {}

    private static void require(boolean ok, String why) {
        if (!ok) throw new IllegalStateException(why);
    }

    private static void craft(GameTestHelper test, String expected, int quantity, String... input) {
        ItemStack[] grid = new ItemStack[input.length];
        for (int i = 0; i < input.length; i++) {
            grid[i] = input[i].isBlank() ? ItemStack.EMPTY : Registry.stack(input[i]);
        }
        var made = Recipes.grid(test.getLevel(), grid);
        require(made.getCount() == quantity && made.getItem() == Registry.stack(expected).getItem(),
                "Original crafting result missing " + expected + " got " + made);
    }

    static void run(GameTestHelper test) {
        boolean eco = Boolean.getBoolean("host.control.eco");
        require(Registry.loaded("mhera") && !Registry.loaded("chera"), "Bad control mod set");
        require(Registry.loaded("ecera") == eco, "Ecolera mismatch");
        var want = new HashSet<String>();
        try (var in = new BufferedReader(new InputStreamReader(Objects.requireNonNull(
                HostControl.class.getResourceAsStream(eco ? "/expected-eco.tsv" : "/expected-solo.tsv")),
                StandardCharsets.UTF_8))) {
            for (String line; (line = in.readLine()) != null; ) {
                var cells = line.split("\t", 2);
                String id = cells[0];
                require(want.add(id), "Duplicate packaged id " + id);
                var expected = ChemicalReactionRecipes.parseJson(id, cells[1]);
                var actual = ChemicalReactionRecipes.byId(id);
                require(expected.equals(actual), "Original pool recipe differs " + id
                        + " expected=" + expected + " actual=" + actual);
            }
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
        var active = ChemicalReactionRecipes.all();
        for (var recipe : active) {
            require(want.remove(recipe.id()), "Unexpected pool recipe " + recipe.id());
        }
        require(want.isEmpty(), "Absent pool recipes " + want);
        var furnace = WorkshopRecipeRegistry.recipesFor("blast_furnace");
        long steel = furnace.stream().filter(row -> row.outputs().get(0).id().equals("mhera:steel_ingot")).count();
        require(steel == (eco ? 14 : 8), "Original furnace count " + steel);
        var centrifuge = WorkshopRecipeRegistry.recipesFor("centrifuge");
        for (String path : new String[]{"quartz_to_small_lithium", "slag_to_small_gold"}) {
            require(centrifuge.stream().anyMatch(row -> row.id().contains(path)), "Missing " + path);
        }
        require(ProcessingMachine.recipe("extractor", "minecraft:gunpowder") != null, "Missing original extractor");
        String coal = "mhera:coal_dust", scrap = "mhera:scrap";
        craft(test, "mhera:carbon_fibre", 1, coal, coal, "", coal, coal);
        craft(test, "mhera:fertilizer", 2, scrap, "minecraft:bone_meal");
        craft(test, "mhera:fertilizer", 2, scrap, scrap, "mhera:fertilizer");
        craft(test, "mhera:single_use_battery", 5, "mhera:insulated_copper_cable", "", "",
                "minecraft:redstone", "", "", coal);
        craft(test, "mhera:single_use_battery", 5, "mhera:insulated_copper_cable", "", "",
                coal, "", "", "minecraft:redstone");
        LoggerFactory.getLogger("HostControl").info(
                "HOST-CONTROL PASS chera=false eco={} pool={} steel={} centrifuge=2 extractor=1 crafts=5",
                eco, active.size(), steel);
        test.succeed();
    }
}
