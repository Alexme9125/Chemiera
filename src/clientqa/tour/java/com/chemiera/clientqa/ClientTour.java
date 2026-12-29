package com.chemiera.clientqa;

import com.chemiera.chera.Chemiera;
import com.chemiera.chera.data.Catalog;
import com.chemiera.chera.machine.ProcessNode;
import com.wikiera.core.model.WikiAnchor;
import com.wikiera.mc.WikiClientRuntime;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.slf4j.LoggerFactory;

/** 1.21.1 only. A unique disposable game directory is assigned in client.gradle. */
final class ClientTour {
    private static int step;
    private static int frame;
    private static final org.slf4j.Logger LOG = LoggerFactory.getLogger("ChemieraTour");

    private ClientTour() {}

    static void finish(Minecraft game) {
        LOG.info("CHERA-TOUR starting");
        step = 1;
    }

    private static boolean click(Minecraft game, String id) {
        String title = Component.translatable(id).getString();
        if (game.screen == null) return false;
        for (var w : game.screen.children())
            if (w instanceof Button b
                    && b.active
                    && b.visible
                    && b.getMessage().getString().equals(title)) {
                LOG.info("CHERA-TOUR {} {}", game.screen.getClass().getSimpleName(), title);
                b.onPress();
                return true;
            }
        return false;
    }

    private static void capture(Minecraft mc, String name) {
        Screenshot.grab(
                mc.gameDirectory,
                name + ".png",
                mc.getMainRenderTarget(),
                message -> LOG.info("CHERA-TOUR {}", message.getString()));
    }

    private static void run(Minecraft mc, Consumer<ServerPlayer> task) {
        var server = mc.getSingleplayerServer();
        if (server == null || mc.player == null)
            throw new IllegalStateException("Missing test player");
        var id = mc.player.getUUID();
        server.execute(() -> task.accept(server.getPlayerList().getPlayer(id)));
    }

    private static void ores(ServerPlayer p) {
        var level = p.serverLevel();
        p.setGameMode(GameType.SURVIVAL);
        level.setDayTime(6000);
        for (int x = 90; x <= 110; x++)
            for (int z = 98; z <= 108; z++)
                level.setBlock(new BlockPos(x, 202, z), Blocks.SMOOTH_STONE.defaultBlockState(), 3);
        var deep =
                Catalog.entries().stream()
                        .map(Catalog.Entry::id)
                        .filter(id -> id.startsWith("deepslate_"))
                        .toList();
        if (deep.size() != 12) throw new AssertionError("Expected 12 deep ores");
        for (int row = 0; row < 6; row++) {
            boolean dark = row >= 3;
            for (int col = -1; col <= 12; col++) {
                var block = dark ? Blocks.DEEPSLATE : Blocks.STONE;
                if (col >= 0 && col < 12 && (row == 1 || row == 4)) {
                    var id = deep.get(col);
                    block = Chemiera.block(dark ? id : id.substring("deepslate_".length()));
                }
                level.setBlock(
                        new BlockPos(106 - col, 208 - row, 107), block.defaultBlockState(), 3);
            }
        }
        p.connection.teleport(101, 203, 100, 0, -10);
    }

    private static void placeDemo(ServerPlayer p) {
        var level = p.serverLevel();
        var center = new BlockPos(100, 202, 100);
        p.setGameMode(GameType.CREATIVE);
        p.teleportTo(100.5, 203, 100.5);
        level.setDayTime(1500);
        for (int x = -17; x <= 17; x++)
            for (int z = -3; z <= 24; z++) {
                var floor = center.offset(x, 0, z);
                level.setBlock(
                        floor,
                        (z == 5 || z == 13 || x % 6 == 3 || x % 6 == -3
                                        ? Blocks.YELLOW_CONCRETE
                                        : Blocks.SMOOTH_STONE)
                                .defaultBlockState(),
                        3);
            }
        for (int i = 0; i < 4; i++) {
            var id = new String[] {"tunnel_borer", "excavator", "bulldozer", "road_roller"}[i];
            var tile = center.offset(-9 + 6 * i, 0, 10);
            p.setItemInHand(InteractionHand.MAIN_HAND, Chemiera.stack(id, 1));
            p.setYRot(180);
            var hit = new BlockHitResult(Vec3.atCenterOf(tile), Direction.UP, tile, false);
            var hand = p.getMainHandItem();
            hand.getItem().useOn(new UseOnContext(p, InteractionHand.MAIN_HAND, hit));
        }
        int col = -6;
        for (var e : com.chemiera.chera.data.Catalog.entries())
            if (e.kind().equals("machine")) {
                level.setBlock(
                        center.offset(col++, 1, 4), Chemiera.block(e.id()).defaultBlockState(), 3);
            }
        p.connection.teleport(101.5, 203, 100.5, 1, 9);
        p.setItemInHand(InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
    }

    private static void pool(ServerPlayer p) {
        p.closeContainer();
        var level = p.serverLevel();
        var loc = new BlockPos(100, 203, 102);
        level.setBlock(loc, Chemiera.block("catalytic_pool").defaultBlockState(), 3);
        var n = (ProcessNode) level.getBlockEntity(loc);
        n.receive(1600000);
        n.setItem(12, Chemiera.stack("iron_catalyst", 1));
        n.setItem(13, Chemiera.stack("mhera:fluid_tank_expansion_upgrade", 1));
        var cap =
                level.getCapability(
                        net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK,
                        loc,
                        Direction.UP);
        for (var f : new String[] {"chera:nitrogen", "mhera:hydrogen"})
            cap.fill(
                    new net.neoforged.neoforge.fluids.FluidStack(
                            Chemiera.fluid(f), f.endsWith("nitrogen") ? 2400 : 7200),
                    net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
        n.open(p);
    }

    private static final String[][] WIKI_PAGES = {
        {"chera:getting_started", "handbook"},
        {"chera:machinera_changes#electronics", "electronics"},
        {"mhera:advanced_circuit", "advanced-circuit"},
        {"mhera:mfsu", "mfsu"},
        {"mhera:replicator", "replicator"},
        {"mhera:quantum_helmet", "helmet"},
        {"chera:electronics#prototypes", "prototype-table"},
        {"chera:processes_electronics", "electronics-index"},
        {"chera:electronic_workbench", "workbench"},
        {"chera:cleanroom_controller", "cleanroom"},
        {"chera:process_dice_power", "dice-power"},
        {"chera:workshop_controller", "workshop"},
        {"chera:smart_miner", "mining"},
        {"chera:plant_blueprint", "blueprint"},
        {"chera:process_ammonia_synthesis", "reaction"},
        {"chera:process_ammonia_synthesis#theory", "theory"},
        {"chera:route_steel", "routes"},
        {"chera:machinera_changes", "linkage"},
        {"chera:ambient_reactions", "ambient"},
        {"chera:heated_reactions", "heated"},
        {"mhera:blast_furnace", "blast-furnace"},
        {"mhera:advanced_re_battery", "battery"},
        {"mhera:heated_chemical_reaction_pool", "heated-pool"}
    };
    private static int wikiIndex;

    private static void checkBook() {
        var runtime = WikiClientRuntime.get();
        var repo = runtime.repository();
        if (Chemiera.item("process_guide") != net.minecraft.world.item.Items.AIR
                || repo.getEntry("chera", "process_guide").isPresent())
            throw new IllegalStateException("Retired handbook still present");
        for (var target : WIKI_PAGES) {
            var anchor = WikiAnchor.parse(target[0]);
            var entry =
                    repo.getEntry(anchor)
                            .orElseThrow(() -> new IllegalStateException("Missing " + anchor));
            if (anchor.hasSection() && entry.findSection(anchor.sectionId()).isEmpty())
                throw new IllegalStateException("Missing section " + anchor);
            if (anchor.namespace().equals("mhera")
                    && !entry.sections().toString().contains("chera:machinera_changes"))
                throw new IllegalStateException("Original article still active " + anchor);
        }
        if (Boolean.getBoolean("chera.test.survival")) {
            for (var id :
                    new String[] {
                        "bank_blank",
                        "mint_case",
                        "cooperation_hub",
                        "primitive_mint_machine",
                        "mint_machine"
                    })
                if (repo.getEntry("mnera", id).isEmpty())
                    throw new IllegalStateException("Missing market article " + id);
            if (!Chemiera.eco()
                    || Chemiera.item("cvera:bottle/wine/aromatic_beer/reserve")
                            == net.minecraft.world.item.Items.AIR)
                throw new IllegalStateException("Missing survival integration");
            LOG.info(
                    "CHERA-TOUR full pack includes village contracts, mint orders and graded beer");
        }
        int count = 0;
        for (var row : Catalog.processes()) {
            var page = repo.getEntry("chera", "process_" + row.id().replace(':', '/'));
            boolean shown = !row.eco() || Chemiera.eco();
            if (shown != page.isPresent())
                throw new IllegalStateException("Wrong process visibility " + row.id());
            if (shown) count++;
        }
        if (repo.getMachineRecipesForOutput("mhera:advanced_circuit").stream()
                        .noneMatch(r -> r.consumes("chera:pending_board"))
                || repo.getMachineRecipesForInput("chera:power_die").stream()
                        .noneMatch(r -> r.produces("chera:power_chip"))
                || repo.getMachineRecipesForOutput("chera:mobile_phone").stream()
                        .noneMatch(r -> r.consumes("chera:integrated_board")))
            throw new IllegalStateException("Missing electronics index");
        var steel =
                repo.getMachineRecipesForOutput("mhera:steel_ingot").stream()
                        .filter(r -> r.machine().equals("mhera:blast_furnace"))
                        .toList();
        if (steel.isEmpty()
                || steel.stream()
                        .anyMatch(
                                r ->
                                        r.fluidInput().contains("hydrogen")
                                                || r.inputs().stream()
                                                        .noneMatch(
                                                                stack ->
                                                                        stack.item()
                                                                                .startsWith(
                                                                                        "chera:carbon_"))))
            throw new IllegalStateException("Stale steel recipes " + steel);
        if (repo.getMachineRecipesForOutput("chera:reduced_iron").stream()
                        .noneMatch(r -> r.fluidInput().contains("hydrogen"))
                || repo.getMachineRecipesForOutput("mhera:advanced_re_battery").stream()
                        .noneMatch(r -> r.consumes("chera:dry_battery_pack"))
                || repo.getMachineRecipesForInput("chera:copper_clad_board").stream()
                        .noneMatch(r -> r.produces("chera:etched_board"))
                || repo.getMachineRecipesForInput("mhera:slag").stream()
                        .anyMatch(r -> r.produces("mhera:small_gold_dust")))
            throw new IllegalStateException("Missing or stale industrial recipes");
        LOG.info(
                "CHERA-TOUR verified {} process pages, {} active steel recipes and both reaction pools",
                count,
                steel.size());
    }

    private static final String[] MACHINES = {
        "electronic_workbench",
        "wafer_processor",
        "workshop_controller",
        "smart_miner",
        "power_cabinet",
        "service_station"
    };
    private static int sample;

    private static void inspect(ServerPlayer p) {
        p.closeContainer();
        BlockPos loc = new BlockPos(100, 203, 102);
        var level = p.serverLevel();
        if (level.getBlockEntity(loc) instanceof ProcessNode prev) prev.clearContent();
        String name = MACHINES[sample];
        level.setBlock(loc, Chemiera.block(name).defaultBlockState(), 3);
        var device = (ProcessNode) level.getBlockEntity(loc);
        device.receive(64000);
        if (name.equals("electronic_workbench")) {
            String id = "electronic_workbench_redstone";
            device.selectProcess(id);
            int n = 0;
            for (var part : Catalog.process(id).itemsIn())
                device.setItem(n++, Chemiera.stack(part.id(), part.amount()));
        }
        if (name.equals("wafer_processor")) device.selectProcess("dice_power");
        device.open(p);
    }

    static boolean advance(Minecraft game) {
        if (step == 0) return false;
        if (++frame % 25 != 0) return true;
        var screen = game.screen;
        String name = screen == null ? "world" : screen.getClass().getSimpleName();
        LOG.info("CHERA-TOUR step={} screen={} frame={}", step, name, frame);
        if (frame > 3600) {
            game.stop();
            return true;
        }
        if (game.getOverlay() != null) return true;
        if (name.equals("PauseScreen")) {
            game.setScreen(null);
            return true;
        }
        switch (step) {
            case 1 -> {
                if (click(game, "menu.singleplayer")) step++;
            }
            case 2 -> {
                if (name.equals("CreateWorldScreen")) {
                    if (click(game, "selectWorld.create")) step++;
                } else click(game, "selectWorld.create");
            }
            case 3 -> {
                if (game.player != null && screen == null && game.player.tickCount > 40) {
                    run(game, ClientTour::ores);
                    game.options.hideGui = true;
                    step = 30;
                }
            }
            case 30 -> {
                if (game.player.getY() > 202
                        && game.level
                                .getBlockState(new BlockPos(107, 204, 107))
                                .is(Blocks.DEEPSLATE)) step++;
            }
            case 31 -> {
                capture(game, "ores");
                game.options.hideGui = false;
                run(game, ClientTour::placeDemo);
                step = 4;
            }
            case 4 -> {
                checkBook();
                WikiClientRuntime.get().openWiki(WIKI_PAGES[0][0]);
                step++;
            }
            case 5 -> {
                var target = WIKI_PAGES[wikiIndex];
                if (!name.startsWith("WikiScreen")
                        || !WikiClientRuntime.get()
                                .history()
                                .current()
                                .orElseThrow()
                                .anchor()
                                .toAnchorString()
                                .equals(target[0]))
                    throw new IllegalStateException("Failed to navigate to " + target[0]);
                capture(game, target[1]);
                step++;
            }
            case 6 -> {
                if (++wikiIndex < WIKI_PAGES.length) {
                    WikiClientRuntime.get().openWiki(WIKI_PAGES[wikiIndex][0]);
                    step = 5;
                } else {
                    game.setScreen(null);
                    run(game, ClientTour::pool);
                    step = 7;
                }
            }
            case 7 -> {
                if (name.equals("ProcessScreen")) {
                    capture(game, "synthesis");
                    screen.mouseClicked(screen.width / 2.0, screen.height / 2.0 + 5, 0);
                    step = 70;
                }
            }
            case 70 -> {
                capture(game, "recipes");
                step = 71;
            }
            case 71 -> {
                run(game, ClientTour::inspect);
                step = 72;
            }
            case 72 -> {
                if (name.equals("ProcessScreen")) {
                    capture(game, "gui-" + MACHINES[sample]);
                    step = ++sample < MACHINES.length ? 71 : 8;
                }
            }
            case 8 -> {
                run(
                        game,
                        p -> {
                            p.closeContainer();
                            var pos = new BlockPos(100, 203, 102);
                            ((ProcessNode) p.serverLevel().getBlockEntity(pos)).clearContent();
                            p.serverLevel().removeBlock(pos, false);
                            p.setItemInHand(
                                    InteractionHand.MAIN_HAND,
                                    net.minecraft.world.item.ItemStack.EMPTY);
                            p.getAbilities().flying = true;
                            p.onUpdateAbilities();
                            p.connection.teleport(100.5, 206.1, 98.0, 0, 17);
                        });
                game.options.hideGui = true;
                step++;
            }
            case 9 -> {
                if (screen == null) {
                    capture(game, "fleet");
                    step++;
                }
            }
            case 10 -> {
                LOG.info("CHERA-TOUR PASS");
                game.stop();
                step++;
            }
            default -> {}
        }
        return true;
    }
}
