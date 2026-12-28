package com.chemiera.qa;

import com.computera.cpera.device.ContainerDevice;
import com.computera.cpera.script.Device;
import com.computera.cpera.script.ScriptCompiler;
import com.computera.cpera.script.ScriptHost;
import com.computera.cpera.script.ScriptVM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.neoforged.neoforge.capabilities.Capabilities;
import org.slf4j.LoggerFactory;

/** Use a real, transaction-backed barrel and the script shown in the player's guide. */
final class MineSignal {
    private MineSignal() {}

    static void select(ServerLevel level, BlockPos position, Container barrel) {
        var items = level.getCapability(Capabilities.Item.BLOCK, position, Direction.UP);
        if (items == null) throw new IllegalStateException("Barrel capability absent");
        var device = new ContainerDevice(items);
        try {
            var program = ScriptCompiler.compile("devices.barrel_1.move(3, 0, 1)\n", "select_mine");
            var vm =
                    new ScriptVM(
                            program,
                            new ScriptHost() {
                                @Override
                                public void print(String message) {}

                                @Override
                                public void error(String message) {
                                    throw new IllegalStateException(message);
                                }

                                @Override
                                public Device device(String name) {
                                    return name.equals("barrel_1") ? device : null;
                                }

                                @Override
                                public long currentTimeMillis() {
                                    return level.getGameTime() * 50;
                                }
                            });
            vm.step(4096);
            if (!vm.isFinished()
                    || barrel.getItem(0).getCount() != 1
                    || !barrel.getItem(3).isEmpty())
                throw new IllegalStateException("Card wasn't moved");
        } catch (Exception failure) {
            throw new IllegalStateException(
                    "Computera script failed: " + failure.getMessage(), failure);
        }
        LoggerFactory.getLogger("ChemieraQA")
                .info(
                        "CHERA-QA PASS computer_script moved the dispatch card from standby to sample one");
    }
}
