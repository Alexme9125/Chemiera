package com.chemiera.chera.vehicle;

import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

/**
 * The client submits driver intent only. All costs, positions and edits are computed by the server.
 */
final class RigControls {
    private final KeyMapping work, assist, raise, lower, aux, cargo;
    private int sent = -1, last = -1, generation;

    interface Keys {
        KeyMapping bind(String label, int key);
    }

    RigControls(Keys factory, Consumer<KeyMapping> register) {
        work = factory.bind("key.chera.vehicle.work", GLFW.GLFW_KEY_V);
        assist = factory.bind("key.chera.vehicle.assist", GLFW.GLFW_KEY_B);
        raise = factory.bind("key.chera.vehicle.raise", GLFW.GLFW_KEY_UP);
        lower = factory.bind("key.chera.vehicle.lower", GLFW.GLFW_KEY_DOWN);
        aux = factory.bind("key.chera.vehicle.mode", GLFW.GLFW_KEY_N);
        cargo = factory.bind("key.chera.vehicle.hold", GLFW.GLFW_KEY_O);
        for (var key : new KeyMapping[] {work, assist, raise, lower, aux, cargo})
            register.accept(key);
    }

    private int press(KeyMapping button, int bit) {
        boolean hit = false;
        while (button.consumeClick()) hit = true;
        return hit ? bit : 0;
    }

    void update(boolean open, BiConsumer<Integer, Integer> uplink) {
        var mc = Minecraft.getInstance();
        int once =
                press(assist, Driver.ASSIST)
                        | press(aux, Driver.AUX)
                        | press(raise, Driver.RAISE)
                        | press(lower, Driver.LOWER)
                        | press(cargo, Driver.HOLD);
        press(work, 0);
        if (mc.player == null || !(mc.player.getVehicle() instanceof RigBase rig)) {
            last = -1;
            return;
        }
        int held = 0;
        if (open || !mc.isWindowActive()) once = 0;
        else {
            if (mc.options.keyUp.isDown()) held |= Driver.FORWARD;
            if (mc.options.keyDown.isDown()) held |= Driver.BACK;
            if (mc.options.keyLeft.isDown()) held |= Driver.LEFT;
            if (mc.options.keyRight.isDown()) held |= Driver.RIGHT;
            if (work.isDown()) held |= Driver.WORK;
        }
        if (last != rig.getId() || held != sent || once != 0 || ++generation >= 3) {
            last = rig.getId();
            sent = held;
            generation = 0;
            uplink.accept(last, held | once);
        }
    }
}
