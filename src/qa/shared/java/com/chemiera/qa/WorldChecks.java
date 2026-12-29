package com.chemiera.qa;

import com.chemiera.chera.Chemiera;
import com.chemiera.chera.data.Catalog;
import java.util.IdentityHashMap;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Surveys unmodified, naturally decorated chunks of an isolated QA world. */
public final class WorldChecks {
    private static final Logger LOG = LoggerFactory.getLogger("ChemieraQA");

    private WorldChecks() {}

    /**
     * Samples a fixed 8 by 8 square away from the test pad. An empty flat fixture does not
     * establish natural generation and must not be reported as a terrain pass.
     */
    public static void run(ServerLevel level) {
        var ids = new IdentityHashMap<Block, String>();
        var totals = new TreeMap<String, Integer>();
        for (var entry : Catalog.entries()) {
            if (!entry.kind().equals("ore")) continue;
            var block = Chemiera.block(entry.id());
            if (block == null || block == Blocks.AIR) {
                throw new AssertionError("Missing geological block " + entry.id());
            }
            ids.put(block, entry.id());
            if (!entry.id().startsWith("deepslate_")) totals.put(entry.id(), 0);
        }
        if (ids.size() != 26 || totals.size() != 14)
            throw new AssertionError("Geological registry mismatch " + totals);
        var pos = new BlockPos.MutableBlockPos();
        var probe = level.getChunk(6, 6);
        boolean terrain = false;
        for (int x = 96; x < 112; x += 3) {
            for (int y = -55; y < 63; y += 5) {
                var block = probe.getBlockState(pos.set(x, y, 104));
                if (block.is(Blocks.STONE) || block.is(Blocks.DEEPSLATE)) terrain = true;
            }
        }
        if (!terrain) {
            for (ServerLevel other : level.getServer().getAllLevels()) {
                if (other != level && other.dimension().toString().contains("chera_qa:geology")) {
                    LOG.info("CHERA-QA worldgen using the QA overworld noise dimension");
                    run(other);
                    return;
                }
            }
            LOG.info("CHERA-QA SKIP worldgen flat or empty fixture, verify a normal QA world");
            return;
        }
        int shallow = 0;
        var deep = new TreeMap<String, Integer>();
        int river = 0;
        int inland = 0;
        int exposed = 0;
        for (int cx = 6; cx < 14; cx++) {
            for (int cz = 6; cz < 14; cz++) {
                var chunk = level.getChunk(cx, cz);
                for (int dx = 0; dx < 16; dx++) {
                    for (int dz = 0; dz < 16; dz++) {
                        for (int y = -63; y <= 160; y++) {
                            pos.set((cx << 4) + dx, y, (cz << 4) + dz);
                            String id = ids.get(chunk.getBlockState(pos).getBlock());
                            if (id == null) continue;
                            if (id.startsWith("deepslate_")) {
                                id = id.substring("deepslate_".length());
                                deep.merge(id, 1, Integer::sum);
                            } else if (!id.equals("mirabilite") && !id.equals("limestone")) {
                                shallow++;
                            }
                            totals.put(id, totals.get(id) + 1);
                            if (!id.equals("mirabilite")) continue;
                            var biome = level.getBiome(pos);
                            if (biome.is(BiomeTags.IS_OCEAN)) {
                                throw new AssertionError("Ocean mirabilite at " + pos);
                            }
                            if (biome.is(BiomeTags.IS_RIVER)) river++;
                            else inland++;
                            var cover = chunk.getBlockState(pos.above());
                            if (cover.getFluidState().isEmpty() && !cover.is(Blocks.ICE)) exposed++;
                        }
                    }
                }
            }
        }
        LOG.info(
                "CHERA-QA SAMPLE worldgen seed={} chunks=64 xz=96..223 totals={} river={} inland={} exposed={}",
                level.getSeed(),
                totals,
                river,
                inland,
                exposed);
        if (deep.size() != 12 || shallow == 0)
            throw new AssertionError("Incomplete deep ore sample " + deep);
        LOG.info("CHERA-QA PASS ore_hosts stone={} deepslate={}", shallow, deep);
        if (totals.get("limestone") == 0
                || totals.get("bauxite") == 0
                || totals.get("spodumene") == 0
                || totals.get("sphalerite") == 0
                || totals.get("nickel_copper_sulfide") == 0
                || totals.get("pyrolusite") <= totals.get("titanomagnetite")) {
            throw new AssertionError("Unexpected common and rare ore densities " + totals);
        }
        if (totals.containsValue(0) || exposed > 0 || river == 0 || inland == 0) {
            LOG.info("CHERA-QA PARTIAL worldgen sample needs additional terrain coverage");
        } else {
            LOG.info("CHERA-QA PASS worldgen all deposits and both freshwater contexts");
        }
    }
}
