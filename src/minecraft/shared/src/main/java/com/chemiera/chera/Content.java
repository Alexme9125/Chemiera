package com.chemiera.chera;

import com.chemiera.chera.data.Catalog.Entry;
import com.chemiera.chera.gear.Gear;
import com.chemiera.chera.machine.ProcessBlock;
import com.chemiera.chera.vehicle.Fleet;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** Shared object factories. Registry keys are assigned by the platform first. */
final class Content {
    static boolean block(Entry e) {
        return switch (e.kind()) {
            case "ore", "block", "machine" -> true;
            default -> false;
        };
    }

    static Block make(Entry e, BlockBehaviour.Properties p) {
        return switch (e.kind()) {
            case "ore" ->
                    new Block(
                            p.strength(e.id().equals("mirabilite") ? 1.4f : 3f, 5f)
                                    .sound(SoundType.STONE)
                                    .requiresCorrectToolForDrops());
            case "machine" ->
                    new ProcessBlock(
                            e.id(),
                            (e.id().equals("pumpjack") ? p.noOcclusion() : p)
                                    .strength(3.6f, 7f)
                                    .sound(SoundType.METAL)
                                    .requiresCorrectToolForDrops());
            default ->
                    new Block(
                            p.strength(2.8f, 6f)
                                    .sound(
                                            e.id().equals("asphalt")
                                                    ? SoundType.STONE
                                                    : SoundType.METAL)
                                    .requiresCorrectToolForDrops());
        };
    }

    static Item make(Entry e, Item.Properties p) {
        if (e.id().startsWith("legacy_") && e.id().endsWith("_battery"))
            return new LegacyBattery(e.id(), p);
        if (e.id().equals("drive_battery")) return Gear.make(e.id(), p);
        return switch (e.kind()) {
            case "vehicle" -> Fleet.item(e.id(), p.stacksTo(1));
            case "tool", "armor" -> Gear.make(e.id(), p.stacksTo(1));
            case "catalyst", "spent" -> new Item(p.stacksTo(1));
            default -> new Item(p);
        };
    }

    static int color(String name) {
        return switch (name) {
            case "crude_oil", "coal_tar", "heavy_oil" -> 0xff403334;
            case "diesel", "vegetable_oil" -> 0xffefbc43;
            case "premium_fuel", "biodiesel" -> 0xffcf962f;
            case "nitrogen", "liquid_air" -> 0xff93d8ec;
            case "carbon_dioxide", "ammonia" -> 0xffe8edf4;
            case "nitric_acid" -> 0xfff6eb97;
            default -> 0xff505050 | ((name.hashCode() * 0x45d9f3b) & 0x00afafaf);
        };
    }
}
