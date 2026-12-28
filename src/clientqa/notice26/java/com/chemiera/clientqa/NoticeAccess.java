package com.chemiera.clientqa;

/** Continue only non-fatal loader notices which explicitly offer the main menu. */
final class NoticeAccess {
    private NoticeAccess() {}

    static void proceed(net.minecraft.client.gui.screens.Screen screen) {
        var buttons =
                screen.children().stream()
                        .filter(net.minecraft.client.gui.components.Button.class::isInstance)
                        .map(net.minecraft.client.gui.components.Button.class::cast)
                        .toList();
        for (var b : buttons) {
            var label = b.getMessage().getString();
            org.slf4j.LoggerFactory.getLogger("chera_qa").info("Loading notice button {}", label);
            if (b.active
                    && b.visible
                    && (label.equals("前往主菜单")
                            || label.equals("进入主菜单")
                            || label.equals("继续进入主菜单")
                            || label.equalsIgnoreCase("Proceed to main menu"))) {
                b.mouseClicked(
                        new net.minecraft.client.input.MouseButtonEvent(
                                b.getX() + 2,
                                b.getY() + 2,
                                new net.minecraft.client.input.MouseButtonInfo(0, 0)),
                        false);
                return;
            }
        }
    }
}
