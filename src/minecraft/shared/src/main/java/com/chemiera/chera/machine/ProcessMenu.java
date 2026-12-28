package com.chemiera.chera.machine;

import com.chemiera.chera.Chemiera;
import com.chemiera.chera.data.Catalog.Process;
import com.machinera.mhera.gui.DeviceAccessMenu;
import com.machinera.mhera.gui.MenuTransfer;
import com.machinera.mhera.power.FeItems;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Native menu with per-viewer port controls and server-authoritative batch controls. */
public final class ProcessMenu extends DeviceAccessMenu {
    static final int WIDTH = 268, HEIGHT = 234, PLAYER_X = 53, PLAYER_Y = 151, HOTBAR_Y = 209;
    static final int IN_X = 63, OUT_X = 223, CENTER_X = (IN_X + OUT_X) / 2;
    private static final int FIELDS = 38;
    private final long version;
    final boolean recovering;
    static final int PAGE_SIZE = 8;
    private final DataSlot browser = DataSlot.standalone();
    private final ProcessNode node;
    private final Container contents;
    private final ContainerData data;
    final String name;
    final MachineLayout layout;
    List<Process> recipes;
    private final DataSlot revision = DataSlot.standalone();

    /** Recreates the layout without consulting client-world block-entity state. */
    public static ProcessMenu fromBuffer(int id, Inventory inventory, FriendlyByteBuf buffer) {
        String name = buffer.readUtf(160);
        var shape = MachineLayout.unpack(buffer.readVarInt());
        return new ProcessMenu(id, inventory, name, null, shape, buffer.readBoolean());
    }

    static void writeOpeningData(FriendlyByteBuf buffer, ProcessNode node) {
        buffer.writeUtf(node.machine());
        buffer.writeVarInt(node.machineLayout().packed());
        buffer.writeBoolean(node.recoveringProfile());
    }

    ProcessMenu(int id, Inventory inventory, String name, ProcessNode server) {
        this(id, inventory, name, server, server.machineLayout(), server.recoveringProfile());
    }

    private ProcessMenu(
            int id,
            Inventory inventory,
            String name,
            ProcessNode server,
            MachineLayout shape,
            boolean parked) {
        super(Machines.menu(), id, inventory, server);
        this.name = name;
        node = server;
        version = node == null ? 0 : node.menuVersion();
        recovering = parked;
        contents = node == null ? new SimpleContainer(ProcessNode.SIZE) : node;
        layout = shape;
        recipes = parked ? List.of() : node == null ? ProcessNode.recipesFor(name) : node.recipes;
        data =
                node == null
                        ? new SimpleContainerData(FIELDS)
                        : new ContainerData() {
                            @Override
                            public int getCount() {
                                return FIELDS;
                            }

                            @Override
                            public int get(int index) {
                                return server.value(index);
                            }

                            @Override
                            public void set(int index, int value) {}
                        };
        for (int i = 0; i < ProcessNode.SIZE; ++i) {
            int slot = i;
            addSlot(
                    new Slot(contents, i, slotX(i), slotY(i)) {
                        @Override
                        public boolean isActive() {
                            return active(slot);
                        }

                        @Override
                        public boolean mayPickup(Player player) {
                            if (!active(slot) || !current()) return false;
                            if (node != null) return !node.locked(slot);
                            if (slot == ProcessNode.TANK_UPGRADE) return (value(17) & 1) == 0;
                            if (slot == ProcessNode.TRAY_UPGRADE) return (value(17) & 2) == 0;
                            return value(34) == 0
                                    || slot >= ProcessNode.OUTPUT && slot != ProcessNode.CATALYST;
                        }

                        @Override
                        public boolean mayPlace(ItemStack stack) {
                            if (!active(slot) || stack.isEmpty() || recovering || !current())
                                return false;
                            if (node != null) return node.canPlaceItem(slot, stack);
                            String path = Chemiera.itemId(stack);
                            if (Mining.NAME.equals(name) && slot < ProcessNode.OUTPUT)
                                return Mining.accepts(slot, path);
                            if (slot == ProcessNode.TANK_UPGRADE)
                                return path.equals(ProcessNode.FLUID_EXPANSION);
                            if (slot == ProcessNode.TRAY_UPGRADE)
                                return path.equals(ProcessNode.TRAY);
                            if (slot == ProcessNode.BATTERY) return FeItems.canDischarge(stack);
                            if (slot == ProcessNode.CATALYST)
                                return recipes.stream().anyMatch(p -> p.catalyst().equals(path));
                            return slot < ProcessNode.OUTPUT;
                        }

                        @Override
                        public int getMaxStackSize() {
                            if (Mining.NAME.equals(name) && slot > 0 && slot < ProcessNode.OUTPUT)
                                return 1;
                            return slot >= ProcessNode.CATALYST ? 1 : super.getMaxStackSize();
                        }

                        @Override
                        public int getMaxStackSize(ItemStack stack) {
                            return Math.min(getMaxStackSize(), stack.getMaxStackSize());
                        }
                    });
        }
        for (int i = 0; i < 27; ++i)
            addSlot(new Slot(inventory, i + 9, PLAYER_X + 18 * (i % 9), PLAYER_Y + 18 * (i / 9)));
        for (int i = 0; i < 9; ++i) addSlot(new Slot(inventory, i, PLAYER_X + 18 * i, HOTBAR_Y));
        addDataSlots(data);
        addDataSlot(browser);
        addDataSlot(revision);
        addAccessData();
    }

    int slotX(int slot) {
        if (slot >= ProcessNode.CATALYST)
            return switch (slot) {
                case ProcessNode.CATALYST -> CENTER_X - 8;
                case ProcessNode.TANK_UPGRADE -> CENTER_X - 38;
                case ProcessNode.TRAY_UPGRADE -> CENTER_X + 22;
                default -> 8;
            };
        int n = slot < 6 ? layout.inputItems() : layout.outputItems();
        int base = slot < 6 ? IN_X : OUT_X;
        if (n > 4) return base - 26 + (slot % 6 < 4 ? slot % 2 : 2) * 18;
        int cols = Math.min(2, n);
        return base - 8 - 9 * (cols - 1) + (slot % 6) % Math.max(1, cols) * 18;
    }

    int slotY(int slot) {
        if (slot >= ProcessNode.CATALYST) return slot == ProcessNode.BATTERY ? 84 : 46;
        int n = slot < 6 ? layout.inputItems() : layout.outputItems();
        // Keep the two tray slots in their own column when the last bay is shuttered.
        int row = slot % 6 < 4 ? slot % 6 / 2 : slot % 2;
        boolean hasTanks = (slot < 6 ? layout.inputFluids() : layout.outputFluids()) > 0;
        return (hasTanks ? 87 : 61) - (n > 2 ? 9 : 0) + row * 18;
    }

    boolean expanded() {
        return contents.getItem(ProcessNode.TANK_UPGRADE)
                .is(Chemiera.item(ProcessNode.FLUID_EXPANSION));
    }

    boolean tray() {
        return contents.getItem(ProcessNode.TRAY_UPGRADE).is(Chemiera.item(ProcessNode.TRAY));
    }

    boolean present(int i) {
        if (i == ProcessNode.BATTERY) return true;
        if (WorkshopControl.device(name)) return false;
        if (page() > 0) return false;
        if (i == ProcessNode.CATALYST) return layout.catalyst();
        if (i == ProcessNode.TRAY_UPGRADE) return layout.trayUpgrade();
        if (i == ProcessNode.TANK_UPGRADE) return layout.tankUpgrade();
        return i < ProcessNode.OUTPUT
                ? i < layout.inputItems()
                : i - ProcessNode.OUTPUT < layout.outputItems();
    }

    boolean active(int i) {
        if (!present(i)) return false;
        if (recovering || i >= ProcessNode.CATALYST || !layout.trayUpgrade() || tray()) return true;
        return i % 6 < 4;
    }

    int value(int index) {
        return data.get(index) & 65535;
    }

    int full(int index) {
        return value(index) | (value(index + 1) << 16);
    }

    Process recipe(int index) {
        int position = value(index) - 1;
        return position < 0 || position >= recipes.size() ? null : recipes.get(position);
    }

    int page() {
        return browser.get();
    }

    int pages() {
        return (recipes.size() + PAGE_SIZE - 1) / PAGE_SIZE;
    }

    int rowIndex(int row) {
        return (page() - 1) * PAGE_SIZE + row;
    }

    // Store paging per viewer. Only choosing a row changes this controller's next batch.
    private boolean browse(int button) {
        if (recipes.isEmpty()) return false;
        if (button == 9) {
            int selected = value(6) == 0 ? value(7) : value(6);
            browser.set(1 + Math.max(0, selected - 1) / PAGE_SIZE);
        } else if (button == 10 || button == 11) {
            browser.set(1 + Math.floorMod(page() - 1 + (button == 10 ? -1 : 1), pages()));
        } else if (button == 12 || button == 13) {
            if (button == 12) node.control(1);
            browser.set(0);
        } else if (button >= rowButton(0)
                && button < rowButton(PAGE_SIZE)
                && node.select(rowIndex(button - rowButton(0)))) {
            browser.set(0);
        } else return false;
        return true;
    }

    /** Translation keys are shared by the controller panel and the encyclopedia. */
    public static Component fluidName(String id) {
        if (id.isEmpty()) return Component.translatable("gui.chera.empty");
        return Component.translatable(
                (id.startsWith("minecraft:") ? "block." : "fluid.") + id.replace(':', '.'));
    }

    @Override
    protected boolean clickDeviceButton(Player player, int button) {
        if (node == null || !current() || !canEdit(player)) return false;
        boolean changed;
        if (WorkshopControl.device(name) && button >= 28 && button <= 39)
            changed = node.dispatch.configure(button);
        else if (page() > 0 || button == 9) changed = browse(button);
        else if (button >= 20 && button < 28) changed = transfer(button - 20, player);
        else changed = node.control(button);
        if (changed) broadcastChanges();
        return changed;
    }

    private boolean transfer(int lane, Player player) {
        if (node.tanks.capacity(lane) == 0) return false;
        ItemStack carried = getCarried();
        if (carried.isEmpty()) return false;
        boolean inlet = lane < FluidBank.OUTPUT;
        ItemStack replacement = inlet ? ContainerFluid.move(node, lane, carried, true) : null;
        if (replacement == null && (!inlet || !node.reserved())) {
            replacement = ContainerFluid.move(node, lane, carried, false);
        }
        if (replacement == null) return false;
        if (carried.getCount() == 1) setCarried(replacement);
        else {
            carried.shrink(1);
            if (!replacement.isEmpty() && !player.getInventory().add(replacement))
                player.drop(replacement, false);
        }
        node.setChanged();
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size() || !current()) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem(), before = stack.copy();
        boolean moved;
        if (index < ProcessNode.SIZE) {
            moved =
                    MenuTransfer.move(
                            stack, slots, ProcessNode.SIZE, slots.size(), true, MachineHost::same);
        } else {
            moved =
                    MenuTransfer.move(
                            stack,
                            slots,
                            ProcessNode.CATALYST,
                            ProcessNode.SIZE,
                            false,
                            MachineHost::same);
            if (!moved)
                moved =
                        MenuTransfer.move(
                                stack, slots, 0, ProcessNode.OUTPUT, false, MachineHost::same);
        }
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.set(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return before;
    }

    // Forge 1.19.2 sends a signed byte. Reserve 40..127 for eleven disjoint row ranges.
    // The server advances the range when the order or meaning of a selection changes, so
    // clicks sent from a pre-reload page cannot select the new occupant of that row.
    int rowButton(int row) {
        return 40 + PAGE_SIZE * revision.get() + row;
    }

    /** Refresh a client-side projection after the entire remote or local catalogue has changed. */
    public void refreshCatalog() {
        if (node != null || recovering) return;
        recipes = ProcessNode.recipesFor(name);
    }

    private boolean current() {
        if (node == null) return true;
        if (version != node.menuVersion()) return false;
        if (!recovering && recipes != node.recipes) {
            var old = recipes;
            recipes = node.recipes;
            if (!old.equals(recipes)) {
                revision.set((revision.get() + 1) % 11);
                if (page() > 0) {
                    int anchor = (page() - 1) * PAGE_SIZE;
                    int next = Math.min(page(), pages());
                    if (anchor >= 0 && anchor < old.size()) {
                        String id = old.get(anchor).id();
                        for (int i = 0; i < recipes.size(); i++)
                            if (id.equals(recipes.get(i).id())) {
                                next = i / PAGE_SIZE + 1;
                                break;
                            }
                    }
                    browser.set(next);
                }
            }
        }
        return true;
    }

    @Override
    public boolean stillValid(Player player) {
        return node == null || current() && node.stillValid(player);
    }
}
