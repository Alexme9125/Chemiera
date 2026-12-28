package com.chemiera.chera.machine;

import com.chemiera.chera.Chemiera;
import com.chemiera.chera.data.Catalog.Process;
import com.chemiera.chera.gear.Gear;
import com.machinera.mhera.access.MachineAccess;
import java.util.List;
import java.util.function.ObjLongConsumer;
import java.util.function.ToLongFunction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;

/** Server-local soldering memories, process validation and per-batch cleanroom reservations. */
final class Electronics {
    static final String BENCH = "electronic_workbench",
            SINGLE = "soldering_machine",
            MULTI = "smart_assembler",
            ROOM = "cleanroom_controller";
    static final int IRON = 14, DRAWING = 15, AIR = 16, FILTERING = 17;
    private static final List<String> TESTS =
            List.of("crystal_slicer", "discrete_fabricator", SINGLE, "filter", "wafer_processor");
    private int library, last = -1, joints, working = -1;
    private int purity, locked, load;
    private long freshUntil = Long.MIN_VALUE;
    private FabRoom.Room room;
    private ProcessNode controller;
    boolean conserve;

    static boolean wafer(String name) {
        return name.equals("lithographer") || name.equals("wafer_processor");
    }

    static boolean assembly(String name) {
        return name.equals(BENCH) || name.equals(SINGLE) || name.equals(MULTI);
    }

    private static int drawing(Process recipe) {
        if (recipe == null || !recipe.id().startsWith(recipe.machine() + "_")) return -1;
        return Fabrication.DRAWINGS.indexOf(recipe.id().substring(recipe.machine().length() + 1));
    }

    private static int part(Process recipe) {
        if (recipe.id().startsWith("prototype_")) {
            int type = Fabrication.CHIPS.indexOf(recipe.id().substring("prototype_".length()));
            if (type >= 0) return Fabrication.DRAWINGS.size() + type;
        }
        return drawing(recipe);
    }

    private boolean knows(int id) {
        return id >= 0 && (library & 1 << id) != 0;
    }

    private static void feedback(ServerPlayer player, String key, Object... args) {
        Gear.say(player, Component.translatable("gui.chera.fab." + key, args), true);
    }

    static boolean use(ProcessNode node, Player player, InteractionHand hand) {
        String machine = node.machine();
        var held = player.getItemInHand(hand);
        if (held.isEmpty()) return false;
        boolean iron = held.is(Chemiera.item("soldering_iron")), paper = held.is(Items.PAPER);
        String id = Chemiera.itemId(held);
        boolean plan = id.startsWith("chera:drawing_"),
                test = id.startsWith("chera:") && id.endsWith("_prototype");
        if (!((iron || paper) && machine.equals(BENCH)) && !(plan && assembly(machine)) && !test)
            return false;
        if (!(player instanceof ServerPlayer p) || !(node.getLevel() instanceof ServerLevel level))
            return true;
        if (!node.stillValid(p)
                || !MachineAccess.mayConfigure(node, p)
                || !p.mayBuild()
                || !level.mayInteract(p, node.getBlockPos())) return true;
        var fab = node.fab;
        if (test) {
            String key = id.substring(6, id.length() - 10);
            int index = Fabrication.CHIPS.indexOf(key);
            if (index < 0) return false;
            String target = TESTS.get(index);
            if (!target.equals(machine) || node.value(8) != ProcessNode.RUNNING) {
                feedback(p, "target", Component.translatable("block.chera." + target));
                return true;
            }
            held.shrink(1);
            p.getInventory().placeItemBackInInventory(Chemiera.stack(key + "_design", 1));
            feedback(p, "validated");
            return true;
        }
        if (node.reserved() || node.recoveringProfile()) {
            feedback(p, "busy");
            return true;
        }
        if (plan) {
            int i = Fabrication.DRAWINGS.indexOf(id.substring("chera:drawing_".length()));
            if (i < 0 || !node.selectProcess(machine + "_" + Fabrication.DRAWINGS.get(i)))
                return true;
            fab.library = (machine.equals(SINGLE) ? 0 : fab.library) | 1 << i;
            fab.last = i;
            fab.joints = 0;
            if (machine.equals(MULTI)) node.selectProcess("");
            feedback(p, "loaded", Integer.bitCount(fab.library));
        } else if (paper) {
            int i = drawing(node.selected());
            if (node.selected() == null) i = fab.last;
            if (!fab.knows(i)) {
                feedback(p, "unsaved");
                return true;
            }
            held.shrink(1);
            p.getInventory()
                    .placeItemBackInInventory(
                            Chemiera.stack("drawing_" + Fabrication.DRAWINGS.get(i), 1));
            feedback(p, "export");
        } else {
            Process order = node.solderCandidate();
            if (order == null || part(order) < 0) {
                feedback(p, "ingredients");
                return true;
            }
            int slot = part(order);
            if (fab.working != slot) {
                fab.working = slot;
                fab.joints = 0;
            }
            int required = fab.knows(slot) ? 1 : order.itemsIn().size();
            fab.joints = Math.min(required, fab.joints + 1);
            feedback(p, "joint", fab.joints, required);
        }
        node.setChanged();
        return true;
    }

    boolean dispatchable(Process recipe) {
        if (recipe.machine().equals(BENCH)) return false;
        return !assembly(recipe.machine()) || knows(drawing(recipe));
    }

    int permit(Process recipe, ServerLevel level) {
        String machine = recipe.machine();
        if (assembly(machine)) {
            int id = part(recipe);
            if (id < 0) return DRAWING;
            if (machine.equals(BENCH)) {
                if (working != id || joints < (knows(id) ? 1 : recipe.itemsIn().size()))
                    return IRON;
            } else if (!knows(id)) return DRAWING;
        } else if (wafer(machine)) {
            int quality = quality(level);
            if (locked > 0
                    ? quality < Fabrication.threshold(locked)
                    : Fabrication.yieldAt(quality, conserve) == 0) return AIR;
        }
        return ProcessNode.RUNNING;
    }

    int quality(ServerLevel level) {
        long now = level.getGameTime();
        return controller == null
                        || controller.isRemoved()
                        || !controller.ranRecently(now)
                        || now > freshUntil
                        || now < freshUntil - 10
                ? 0
                : controller.fab.purity;
    }

    void filter(ProcessNode node, ServerLevel level) {
        long now = level.getGameTime();
        if (room == null && freshUntil > now && freshUntil - now <= 10) {
            node.fabStatus(ProcessNode.INCOMPLETE);
            return;
        }
        if (room == null || now >= freshUntil || now < freshUntil - 10) {
            room = FabRoom.scan(node, level);
            freshUntil = now + 10;
            if (room == null) {
                purity = load = 0;
                node.fabStatus(ProcessNode.INCOMPLETE);
                node.setChanged();
                return;
            }
            load = room.air().demand();
            if (node.feStored() >= load) purity = room.air().refresh(purity);
            for (ProcessNode device : room.tools()) {
                device.fab.controller = node;
                device.fab.freshUntil = now + 10;
            }
        }
        if (node.spend(load)) node.fabStatus(FILTERING);
        else {
            purity = 0;
            node.fabStatus(ProcessNode.NO_ENERGY);
        }
    }

    void start(Process recipe, int count) {
        if (wafer(recipe.machine())) locked = count;
        if (recipe.machine().equals(BENCH)) joints = 0;
    }

    void finish(Process recipe) {
        if (recipe.machine().equals(BENCH)) {
            int id = drawing(recipe);
            if (id >= 0) {
                library |= 1 << id;
                last = id;
            }
        }
    }

    void cancel() {
        locked = 0;
        joints = 0;
        working = -1;
    }

    int count(ServerLevel level) {
        return locked > 0 ? locked : Fabrication.yieldAt(quality(level), conserve);
    }

    ProcessMath.Forecast restore(ProcessMath.Forecast forecast) {
        return Fabrication.forecast(forecast, locked);
    }

    int value(ProcessNode node, int index) {
        String name = node.machine();
        if (index == 35) {
            if (wafer(name) && node.getLevel() instanceof ServerLevel level) return quality(level);
            if (name.equals(ROOM)) return purity;
            return library;
        }
        if (name.equals(ROOM)) return load;
        if (wafer(name) && node.getLevel() instanceof ServerLevel level) return count(level);
        return joints;
    }

    void save(ObjLongConsumer<String> number) {
        if (library != 0) {
            number.accept("Designs", library);
            number.accept("LatestDrawing", last + 1);
        }
        if (joints > 0) {
            number.accept("SolderPads", joints);
            number.accept("SolderOrder", working + 1);
        }
        if (locked > 0) number.accept("ReservedGrade", locked);
        if (purity > 0) number.accept("Purity", purity);
        if (conserve) number.accept("SaveWafers", 1);
    }

    void read(ToLongFunction<String> number) {
        library = (int) number.applyAsLong("Designs") & ((1 << Fabrication.DRAWINGS.size()) - 1);
        last = (int) number.applyAsLong("LatestDrawing") - 1;
        if (last < 0 || last >= Fabrication.DRAWINGS.size()) last = -1;
        joints = (int) Math.max(0, Math.min(6, number.applyAsLong("SolderPads")));
        working = (int) number.applyAsLong("SolderOrder") - 1;
        int n = (int) number.applyAsLong("ReservedGrade");
        locked = n >= 2 && n <= 4 ? n : 0;
        purity = (int) Math.max(0, Math.min(100, number.applyAsLong("Purity")));
        conserve = number.applyAsLong("SaveWafers") == 1;
        controller = null;
        room = null;
        freshUntil = Long.MIN_VALUE;
    }
}
