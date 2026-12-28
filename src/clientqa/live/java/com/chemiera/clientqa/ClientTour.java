package com.chemiera.clientqa;

import com.chemiera.chera.api.ChemieraApi;
import com.chemiera.chera.api.Gameplay;
import com.chemiera.chera.data.Catalog;
import com.chemiera.chera.data.Catalog.Process;
import com.chemiera.chera.machine.ProcessMenu;
import com.wikiera.core.model.WikiBlock;
import com.wikiera.mc.WikiClientRuntime;
import java.lang.reflect.Field;
import java.nio.file.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.slf4j.LoggerFactory;

/**
 * Native client-server QA only. Inspect our own screen state and use native server button packets.
 */
final class ClientTour {
    private static final org.slf4j.Logger LOG = LoggerFactory.getLogger("ChemieraLive");
    private static final String MILL = "charcoal_milling",
            STONE = "stoneworks:milling/stone",
            ASSAY = "fieldwork:assay_sand";
    private static final String MILL_PAGE = "process_charcoal_milling",
            MINERAL_PAGE = "processes_mineral",
            ASSAY_PAGE = "process_fieldwork/assay_sand";
    private static final Path DIR = Path.of(System.getProperty("chera.live.dir"));
    private static final String MODE = System.getProperty("chera.live.viewer", "none");
    private static final String PREFIX = "c" + Long.toUnsignedString(System.nanoTime(), 36) + "_";
    private static final List<String> steps = new ArrayList<>();
    private static int index = -1, ticks, stable;
    private static String pending, previous = "";
    private static boolean enabled, override;
    private static int oldButton = -1;

    static int expectedTicks(boolean packs) {
        return packs ? 60 : override ? 47 : 80;
    }

    private static Screen held;
    private static List<Process> before;
    private static final boolean REJOIN = Boolean.getBoolean("chera.live.rejoin");
    private static boolean done;
    private static long began;

    private ClientTour() {}

    static void finish(Minecraft game) {
        try {
            if (!Files.isRegularFile(DIR.resolve("server.ready")))
                throw new IllegalStateException("No test server");
            enabled = true;
            Collections.addAll(
                    steps,
                    "login",
                    "remove",
                    "open",
                    "mill",
                    "install",
                    "mill",
                    "reload",
                    "mill",
                    "remove",
                    "mill",
                    "close",
                    "wiki",
                    "book",
                    "install",
                    "book",
                    "reload",
                    "book",
                    "remove",
                    "book",
                    "install",
                    "assay",
                    "remove",
                    "removed",
                    "close_wiki");
            if (!MODE.equals("none"))
                Collections.addAll(
                        steps,
                        "viewer",
                        "install",
                        "visible",
                        "reload",
                        "visible",
                        "remove",
                        "visible",
                        "override",
                        "visible",
                        "withdraw",
                        "visible",
                        "dismiss",
                        "install",
                        "open_assay",
                        "view_assay",
                        "remove",
                        "no_assay",
                        "dismiss");
            Collections.addAll(steps, "install", "disconnect", "local");
            if (REJOIN)
                Collections.addAll(
                        steps, "reconnect", "login", "viewer", "dismiss", "disconnect", "local");
            advanceStep();
            LiveAccess.connect(game, Integer.parseInt(System.getProperty("chera.live.port")));
        } catch (Exception error) {
            fail(game, error);
        }
    }

    static boolean advance(Minecraft game) {
        if (index < 0) return false;
        if (done) return true;
        try {
            ++ticks;
            String action = steps.get(index);
            Screen screen = LiveAccess.screen(game);
            String where = screen == null ? "world" : screen.getClass().getSimpleName();
            if (!previous.equals(where) || ticks == 1 || ticks % 100 == 0) {
                LOG.info(
                        "CHERA-LIVE STEP {} {} screen={} rows={} charcoal={} ticks={}",
                        index,
                        action,
                        where,
                        Catalog.processes().size(),
                        Catalog.process(MILL).ticks(),
                        ticks);
                previous = where;
            }
            if ((System.nanoTime() - began) > 55_000_000_000L)
                throw new IllegalStateException("Timed out at " + action + " (" + where + ")");
            if (!action.equals("login")
                    && !action.equals("reconnect")
                    && !action.equals("local")
                    && (game.player == null || game.getConnection() == null))
                throw new IllegalStateException("Disconnected unexpectedly " + where);
            boolean ok =
                    switch (action) {
                        case "reconnect" -> {
                            if (ticks < 20 || Files.exists(DIR.resolve("server.player")))
                                yield false;
                            enabled = true;
                            LiveAccess.connect(
                                    game, Integer.parseInt(System.getProperty("chera.live.port")));
                            yield true;
                        }
                        case "login" ->
                                game.player != null
                                        && game.getConnection() != null
                                        && screen == null
                                        && game.getSingleplayerServer() == null
                                        && !game.getConnection()
                                                .getConnection()
                                                .isMemoryConnection()
                                        && Files.isRegularFile(DIR.resolve("server.player"))
                                        && catalog()
                                        && viewerReady();
                        case "install", "reload", "remove", "override", "withdraw" ->
                                command(action) && catalog() && before != Catalog.processes();
                        case "open" ->
                                command(action)
                                        && where.equals("ProcessScreen")
                                        && remember(screen);
                        case "wiki" -> openWiki(screen, MILL_PAGE);
                        case "close" -> command(action) && screen == null;
                        case "mill" -> mill(game, screen);
                        case "book" -> book(screen, MILL_PAGE);
                        case "assay" ->
                                openWiki(screen, MINERAL_PAGE) && book(screen, MINERAL_PAGE);
                        case "removed" -> book(screen, MINERAL_PAGE);
                        case "viewer" ->
                                viewerReady()
                                        && (!MODE.equals("jei")
                                                ? EmiCheck.open(enabled)
                                                : JeiCheck.open(enabled));
                        case "visible" -> viewerReady() && visible();
                        case "open_assay" ->
                                viewerReady()
                                        && (!MODE.equals("jei")
                                                ? EmiCheck.openAssay()
                                                : JeiCheck.openAssay());
                        case "view_assay" ->
                                !MODE.equals("jei")
                                        ? EmiCheck.assayVisible()
                                        : JeiCheck.assayVisible();
                        case "no_assay" ->
                                viewerReady()
                                        && (!MODE.equals("jei")
                                                ? EmiCheck.assayGone()
                                                : JeiCheck.assayGone());
                        case "close_wiki", "dismiss" -> {
                            if (ticks == 1) LiveAccess.show(game, null);
                            yield screen == null;
                        }
                        case "disconnect" -> {
                            game.getConnection()
                                    .getConnection()
                                    .disconnect(Component.literal("Chemiera QA complete"));
                            enabled = false;
                            yield true;
                        }
                        case "local" ->
                                game.getConnection() == null
                                        && catalog()
                                        && Gameplay.current().definitions().isEmpty();
                        default -> throw new IllegalStateException(action);
                    };
            if (action.equals("viewer") && ok) {
                steps.add(index + 1, "visible");
            }
            if (!ok) {
                stable = 0;
                return true;
            }
            int hold =
                    switch (action) {
                        case "login" -> 8;
                        case "mill",
                                "book",
                                "assay",
                                "removed",
                                "visible",
                                "view_assay",
                                "no_assay" ->
                                9;
                        case "local" -> 5;
                        default -> 1;
                    };
            // Allow the resource overlay to finish and the new page to be drawn before capture.
            if (hold == 9 && screen != null && !ScreenAccess.ready(game)) {
                stable = 0;
                return true;
            }
            if (++stable < hold) return true;
            if (MODE.equals("both") && (action.equals("visible") || action.equals("login")))
                LOG.info(
                        "CHERA-LIVE combined JEI runtime={} EMI index verified",
                        com.chemiera.chera.compat.JeiLive.runtime() != null);
            if (hold == 9)
                LiveAccess.capture(
                        game,
                        String.format(
                                Locale.ROOT, "%02d-%s-%s", index, action, enabled ? "on" : "off"));
            LOG.info(
                    "CHERA-LIVE OK {} {} enabled={} screen={} charcoal={} stone={} assay={} rows={}",
                    index,
                    action,
                    enabled,
                    where,
                    Catalog.process(MILL).ticks(),
                    Catalog.process(STONE) != null,
                    Catalog.process(ASSAY) != null,
                    Catalog.processes().size());
            if (index == steps.size() - 1) {
                LOG.info(
                        "CHERA-LIVE PASS client {} {} steps={}",
                        System.getProperty("chera.live.version"),
                        MODE,
                        steps.size());
                done = true;
                game.stop();
            } else advanceStep();
        } catch (Exception | LinkageError error) {
            fail(game, error);
        }
        return true;
    }

    private static void fail(Minecraft game, Throwable error) {
        LOG.error("CHERA-LIVE FAIL step {} mode {}", index, MODE, error);
        done = true;
        game.stop();
    }

    private static void advanceStep() {
        ++index;
        ticks = 0;
        stable = 0;
        pending = null;
        before = Catalog.processes();
        began = System.nanoTime();
    }

    private static boolean command(String action) throws Exception {
        if (pending == null) {
            pending = PREFIX + index;
            var temp = Files.createTempFile(DIR, ".cmd-", ".txt");
            Files.writeString(temp, pending + " " + action + "\n");
            Files.move(temp, DIR.resolve("server.command"), StandardCopyOption.ATOMIC_MOVE);
        }
        Path result = DIR.resolve("server." + pending + ".done");
        if (!Files.isRegularFile(result)) return false;
        var line = Files.readString(result).trim();
        if (!line.startsWith("OK " + action + " ")) throw new IllegalStateException(line);
        if (action.equals("install")) enabled = true;
        if (action.equals("remove")) enabled = false;
        if (action.equals("override")) override = true;
        if (action.equals("withdraw")) override = false;
        return true;
    }

    private static boolean catalog() {
        return Catalog.process(MILL).ticks() == expectedTicks(enabled)
                && (Catalog.process(STONE) != null) == enabled
                && (Catalog.process(ASSAY) != null) == enabled
                && Gameplay.current().machines().containsKey("fieldwork:assay_station") == enabled
                && Catalog.processes().stream()
                                .filter(r -> r.id().startsWith("fieldwork:tumble_stone"))
                                .count()
                        == (enabled ? 2 : 0);
    }

    private static boolean remember(Screen screen) {
        held = screen;
        return true;
    }

    private static boolean viewerReady() {
        return switch (MODE) {
            case "emi" -> EmiCheck.matches(enabled);
            case "jei" -> JeiCheck.matches(enabled);
            case "both" ->
                    EmiCheck.matches(enabled)
                            && (com.chemiera.chera.compat.JeiLive.runtime() == null
                                    || JeiCheck.matches(enabled));
            default -> true;
        };
    }

    private static boolean visible() {
        return !MODE.equals("jei") ? EmiCheck.visible(enabled) : JeiCheck.visible(enabled);
    }

    private static Object field(Object target, String name) throws Exception {
        Field value = target.getClass().getDeclaredField(name);
        value.setAccessible(true);
        return value.get(target);
    }

    @SuppressWarnings("unchecked")
    private static boolean mill(Minecraft game, Screen screen) throws Exception {
        if (screen != held || !(game.player.containerMenu instanceof ProcessMenu menu))
            throw new IllegalStateException("Open mill closed during resource reload");
        var rows = (List<Process>) field(menu, "recipes");
        var page = menu.getClass().getDeclaredMethod("page");
        page.setAccessible(true);
        if (index == 3 && ticks == 1) {
            game.gameMode.handleInventoryButtonClick(menu.containerId, 9);
            var button = menu.getClass().getDeclaredMethod("rowButton", int.class);
            button.setAccessible(true);
            oldButton = (int) button.invoke(menu, 0);
        }
        if (index == 5 && ticks == 1) {
            // A delayed packet from the previous page must not select a different recipe.
            game.gameMode.handleInventoryButtonClick(menu.containerId, oldButton);
            game.gameMode.handleInventoryButtonClick(menu.containerId, 10);
        }
        int pageId = (int) page.invoke(menu);
        if (enabled) {
            int pos = rows.indexOf(Catalog.process(STONE));
            if (pos < 0 || pageId != 1 + pos / 8) return false;
        }
        return pageId >= 1
                && pageId <= (rows.size() + 7) / 8
                && rows.equals(ChemieraApi.forMachine("slow_mill"))
                && rows.stream()
                                .filter(
                                        row ->
                                                row.id().equals(MILL)
                                                        && row.ticks() == expectedTicks(enabled))
                                .count()
                        == 1
                && rows.stream().anyMatch(row -> row.id().equals(STONE)) == enabled;
    }

    private static boolean atPage(String page) {
        return WikiClientRuntime.get()
                .history()
                .current()
                .map(entry -> entry.anchor().toAnchorString().equals("chera:" + page + "#overview"))
                .orElse(false);
    }

    private static boolean openWiki(Screen screen, String page) {
        if (ticks == 1) {
            WikiClientRuntime.get().openWiki("chera:" + page + "#overview");
            held = null;
            return false;
        }
        if (screen == null
                || !screen.getClass().getSimpleName().startsWith("WikiScreen")
                || !atPage(page)) return false;
        if (held == null) held = screen;
        return true;
    }

    // Keep the same screen and anchor across each reload, including withdrawal of a pack.
    // Verify what Wikiera actually publishes, independently of the synchronized process catalog.
    private static boolean book(Screen screen, String page) {
        if (screen == null || screen != held || !atPage(page))
            throw new IllegalStateException("Wikiera left " + page + " during reload");
        var repository = WikiClientRuntime.get().repository();
        if (index == 12 && stable == 0) {
            var blast = repository.getEntry("mhera", "blast_furnace").orElseThrow();
            var battery = repository.getMachineRecipesForOutput("mhera:advanced_re_battery");
            var iron = repository.getMachineRecipesForOutput("chera:reduced_iron");
            var steel =
                    repository.getMachineRecipesForOutput("mhera:steel_ingot").stream()
                            .filter(r -> r.machine().equals("mhera:blast_furnace"))
                            .toList();
            boolean overlay = blast.sections().toString().contains("chera:machinera_changes");
            boolean pools =
                    repository.getEntry("chera", "ambient_reactions").isPresent()
                            && repository.getEntry("chera", "heated_reactions").isPresent();
            LOG.info(
                    "Wiki linkage overlay={} pools={} batteries={} iron={} steel={}",
                    overlay,
                    pools,
                    battery.size(),
                    iron.size(),
                    steel.size());
            if (!overlay
                    || !pools
                    || steel.isEmpty()
                    || battery.stream().noneMatch(r -> r.consumes("chera:dry_battery_pack"))
                    || iron.stream().noneMatch(r -> r.fluidInput().contains("hydrogen"))
                    || steel.stream()
                            .anyMatch(
                                    r ->
                                            r.inputs().stream()
                                                    .noneMatch(
                                                            item ->
                                                                    item.item()
                                                                            .startsWith(
                                                                                    "chera:carbon_"))))
                throw new IllegalStateException(
                        "Wikiera industrial recipes do not match the host: "
                                + blast.summary()
                                + " / "
                                + battery
                                + " / "
                                + iron
                                + " / "
                                + steel);
        }
        var overview =
                repository.getEntry("chera", page).flatMap(entry -> entry.findSection("overview"));
        if (overview.isEmpty()) return false;
        var blocks = overview.get().blocks();
        if (page.equals(MILL_PAGE)) {
            int duration = expectedTicks(enabled);
            String power = "16 FE/t × " + duration + " ";
            return blocks.stream()
                    .filter(WikiBlock.Table.class::isInstance)
                    .map(WikiBlock.Table.class::cast)
                    .flatMap(table -> table.rows().stream())
                    .flatMap(List::stream)
                    .anyMatch(
                            cell ->
                                    cell.startsWith(power)
                                            && cell.endsWith(" = " + 16 * duration + " FE"));
        }
        boolean linked =
                blocks.stream()
                        .filter(WikiBlock.Bullets.class::isInstance)
                        .map(WikiBlock.Bullets.class::cast)
                        .flatMap(bullets -> bullets.items().stream())
                        .anyMatch(item -> item.contains("chera:" + ASSAY_PAGE + "#overview;"));
        return linked == enabled
                && repository.getEntry("chera", ASSAY_PAGE).isPresent() == enabled
                && repository.getEntry("chera", "by_machine_fieldwork/assay_station").isPresent()
                        == enabled;
    }
}
