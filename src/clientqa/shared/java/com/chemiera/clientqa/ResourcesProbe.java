package com.chemiera.clientqa;

import com.chemiera.chera.Chemiera;
import com.chemiera.chera.data.Catalog;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.slf4j.LoggerFactory;

/** Waits for the title screen and completed resource reload before checking the active locale. */
final class ResourcesProbe {
    private int frames;

    void tick() {
        if (!Boolean.getBoolean("chera.test.client")) return;
        var game = Minecraft.getInstance();
        if (ClientTour.advance(game)) return;
        if (!ScreenAccess.ready(game)) {
            frames = 0;
            return;
        }
        if (++frames == 16) ScreenAccess.continueWarning(game);
        if (frames != 36) return;
        if (!ScreenAccess.name(game).equals("TitleScreen"))
            throw new IllegalStateException(
                    "Did not reach the title screen: " + ScreenAccess.name(game));
        int items = 0;
        for (var row : Catalog.entries()) {
            String id = row.id() + (row.kind().equals("fluid") ? "_bucket" : "");
            var item = Chemiera.item(id);
            if (item == net.minecraft.world.item.Items.AIR
                    || Component.translatable("item.chera." + id).getString().contains(".chera."))
                throw new IllegalStateException("Missing item name " + id);
            items++;
        }
        var title = Component.translatable("guide.chera.route.steel").getString();
        if (title.startsWith("guide.")) throw new IllegalStateException(title);
        LoggerFactory.getLogger("chera_qa")
                .info(
                        "CHERA-QA PASS client {} items, {} ({})",
                        items,
                        title,
                        ScreenAccess.name(game));
        ClientTour.finish(game);
    }
}
