package com.chemiera.liveqa;

import com.chemiera.chera.Chemiera;
import com.chemiera.chera.MaterialTags;
import com.chemiera.chera.data.Catalog;
import com.chemiera.chera.machine.ProcessMenu;
import com.chemiera.chera.machine.ProcessNode;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** File-driven, loopback-only server fixture. There is no network or in-game command handler. */
final class LiveServer {
    private static final Logger LOG = LoggerFactory.getLogger("ChemieraLive");
    private static final List<String> PACKS = List.of("stoneworks", "fieldwork");
    private static LiveServer active;
    private final MinecraftServer server;
    private final Path control = Path.of(System.getProperty("chera.live.dir"));
    private final Path archives = Path.of(System.getProperty("chera.live.packs"));
    private final String version = System.getProperty("chera.live.version");
    private final List<String> baseline;
    private ServerPlayer lastPlayer;
    private boolean enabled;
    private int ticks;

    private LiveServer(MinecraftServer server) {
        this.server = server;
        this.baseline = List.copyOf(server.getPackRepository().getSelectedIds());
    }

    static void start(MinecraftServer server) {
        if (!server.isDedicatedServer())
            throw new IllegalStateException("Expected a dedicated server");
        active = new LiveServer(server);
        active.verify(false);
        active.write(
                "ready",
                "ready\nversion="
                        + active.version
                        + "\nport="
                        + System.getProperty("chera.live.port"));
        LOG.info("Local test server ready: {}", active.control);
    }

    static void tick() {
        if (active != null && ++active.ticks % 3 == 0) active.poll();
    }

    static void stop() {
        var instance = active;
        active = null;
        if (instance == null) return;
        instance.clear("player");
        instance.clear("ready");
        instance.write("stopped", "stopped");
    }

    private Path file(String suffix) {
        return control.resolve("server." + suffix);
    }

    private void clear(String suffix) {
        try {
            Files.deleteIfExists(file(suffix));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void write(String suffix, String text) {
        try {
            var temp = Files.createTempFile(control, ".server-", ".tmp");
            Files.writeString(temp, text + "\n");
            Files.move(
                    temp,
                    file(suffix),
                    StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void poll() {
        var players = server.getPlayerList().getPlayers();
        var current = players.isEmpty() ? null : players.get(0);
        if (current != lastPlayer) {
            lastPlayer = current;
            if (current == null) clear("player");
            else write("player", current.getName().getString());
        }
        var request = file("command");
        if (!Files.isRegularFile(request)) return;
        String id = "invalid";
        String action = "invalid";
        try {
            var reading = file("reading");
            Files.move(request, reading, StandardCopyOption.REPLACE_EXISTING);
            String command = Files.readString(reading).trim();
            clear("reading");
            String[] args = command.split("\\s+");
            if (!args[0].matches("[a-zA-Z0-9_-]{1,72}"))
                throw new IllegalArgumentException("Bad sequence");
            id = args[0];
            if (args.length != 2)
                throw new IllegalArgumentException("Expected sequence and action");
            action = args[1];
            switch (action) {
                case "state" -> verify(enabled);
                case "open" -> open(requirePlayer());
                case "close" -> requirePlayer().closeContainer();
                case "install" -> reload(true);
                case "remove" -> reload(false);
                case "reload" -> reload(enabled);
                case "override" -> provider(true);
                case "withdraw" -> provider(false);
                case "stop" -> {}
                default -> throw new IllegalArgumentException("Unknown action");
            }
            String result = "OK " + action + " " + state();
            write(id + ".done", result);
            LOG.info("Server fixture {} {}", id, result);
            if ("stop".equals(action)) server.halt(false);
        } catch (IOException | RuntimeException e) {
            LOG.error("Server fixture {} {} failed", id, action, e);
            write(id + ".done", "ERROR " + action + " " + e.toString().replace('\n', ' '));
        }
    }

    private ServerPlayer requirePlayer() {
        if (lastPlayer == null || !server.overworld().players().contains(lastPlayer))
            throw new IllegalStateException("Waiting for a player in the overworld");
        return lastPlayer;
    }

    private void open(ServerPlayer player) {
        var level = server.overworld();
        var pos = player.blockPosition().offset(2, 0, 0);
        var mill = Chemiera.block("slow_mill");
        if (!level.getBlockState(pos).is(mill))
            level.setBlockAndUpdate(pos, mill.defaultBlockState());
        if (!(level.getBlockEntity(pos) instanceof ProcessNode node)
                || !node.machine().equals("slow_mill"))
            throw new IllegalStateException("No slow mill at " + pos);
        player.closeContainer();
        node.open(player);
        if (!(player.containerMenu instanceof ProcessMenu))
            throw new IllegalStateException("Slow mill refused interaction");
    }

    private void reload(boolean desired) throws IOException {
        var repo = server.getPackRepository();
        var target = server.getWorldPath(LevelResource.DATAPACK_DIR);
        var selected = new ArrayList<>(baseline);
        if (desired && !enabled) {
            Files.createDirectories(target);
            for (String name : PACKS) {
                var input = archives.resolve(name + "-" + version + ".zip");
                Files.copy(
                        input, target.resolve(name + ".zip"), StandardCopyOption.REPLACE_EXISTING);
            }
        }
        repo.reload();
        if (desired) {
            for (String name : PACKS) {
                String id =
                        repo.getAvailableIds().stream()
                                .filter(p -> p.endsWith("/" + name + ".zip"))
                                .findFirst()
                                .orElseThrow(
                                        () -> new IllegalStateException("Missing pack " + name));
                selected.add(id);
            }
        }
        server.reloadResources(selected).join();
        enabled = desired;
        if (!desired) {
            for (String name : PACKS) Files.deleteIfExists(target.resolve(name + ".zip"));
            repo.reload();
        }
        verify(desired);
    }

    private void provider(boolean edit) {
        if (enabled) throw new IllegalStateException("Remove server pack first");
        com.chemiera.chera.api.ChemieraApi.configure(
                "live_test",
                recipes -> {
                    if (!edit) return;
                    var p = Catalog.builtin("charcoal_milling");
                    recipes.replace(
                            new Catalog.Process(
                                    p.id(),
                                    p.machine(),
                                    p.itemsIn(),
                                    p.fluidsIn(),
                                    p.itemsOut(),
                                    p.fluidsOut(),
                                    p.catalyst(),
                                    47,
                                    p.fe(),
                                    p.heat(),
                                    p.pressure(),
                                    p.group(),
                                    p.equation(),
                                    "Live Java provider",
                                    p.eco()));
                });
        if (Catalog.process("charcoal_milling").ticks() != (edit ? 47 : 80))
            throw new IllegalStateException("Runtime provider failed");
    }

    private void verify(boolean desired) {
        var process = Catalog.process("stoneworks:milling/stone");
        var items = MaterialTags.items("fieldwork:stone_items");
        var fluids = MaterialTags.fluids("fieldwork:wash_water");
        long choices =
                Catalog.processes().stream()
                        .filter(p -> p.id().startsWith("fieldwork:tumble_stone"))
                        .count();
        if (desired != (process != null)
                || (process != null && process.itemsOut().get(0).bonusChance() != 1250)
                || Catalog.process("charcoal_milling").ticks() != (desired ? 60 : 80)
                || choices != (desired ? 2 : 0)
                || !items.equals(
                        desired ? List.of("minecraft:cobblestone", "minecraft:stone") : List.of())
                || !fluids.equals(desired ? List.of("minecraft:water") : List.of()))
            throw new IllegalStateException(
                    "Unexpected pack state: " + state() + " items=" + items + " fluids=" + fluids);
    }

    private String state() {
        String menu =
                lastPlayer == null
                        ? "disconnected"
                        : lastPlayer.containerMenu instanceof ProcessMenu ? "mill" : "none";
        return "packs="
                + enabled
                + " menu="
                + menu
                + " rows="
                + Catalog.processes().size()
                + " charcoal="
                + Catalog.process("charcoal_milling").ticks()
                + " stone="
                + (Catalog.process("stoneworks:milling/stone") != null)
                + " tags="
                + MaterialTags.items("fieldwork:stone_items").size();
    }
}
