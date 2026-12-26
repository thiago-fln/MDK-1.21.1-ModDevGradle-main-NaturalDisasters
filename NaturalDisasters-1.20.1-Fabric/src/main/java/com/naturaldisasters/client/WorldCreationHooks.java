package com.naturaldisasters.client;

import com.naturaldisasters.ClientConfig;
import com.naturaldisasters.Config;
import com.naturaldisasters.NaturalDisasters;
import com.naturaldisasters.weather.HemisphereSetting;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.network.chat.Component;

/** Adds a "Hemisphere: North/South" toggle to the Create World screen (bottom-right corner). */
public final class WorldCreationHooks {
    private static Screen current;
    private static boolean south;

    private WorldCreationHooks() {}

    public static void register() {
        net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> onScreenInit(screen));
    }

    static void onScreenInit(Screen s) {
        if (!(s instanceof CreateWorldScreen screen)) return;
        if (current != screen) { // a fresh Create World screen starts from the configured default
            current = screen;
            south = Config.DEFAULT_HEMISPHERE.get() == Config.Hemisphere.SOUTH;
        }
        HemisphereSetting.setPending(south);
        // bottom-right corner, just above the Create/Cancel footer, so it never covers the tabs or tab content
        Component label = Component.translatable("hemisphere.naturaldisasters.label");
        int textWidth = 0;
        for (String key : new String[]{"hemisphere.naturaldisasters.north", "hemisphere.naturaldisasters.south"}) {
            textWidth = Math.max(textWidth, net.minecraft.client.Minecraft.getInstance().font.width(
                    Component.translatable("options.generic_value", label, Component.translatable(key))));
        }
        int width = Math.max(90, textWidth + 16);
        CycleButton<Boolean> button = CycleButton.<Boolean>builder(v -> Component.translatable(
                        v ? "hemisphere.naturaldisasters.south" : "hemisphere.naturaldisasters.north"))
                .withValues(false, true)
                .withInitialValue(south)
                .withTooltip(v -> Tooltip.create(Component.translatable("hemisphere.naturaldisasters.tooltip")))
                .create(screen.width - width - 6, screen.height - 33 - 24, width, 20, label,
                        (b, value) -> {
                            south = value;
                            HemisphereSetting.setPending(value);
                        });
        net.fabricmc.fabric.api.client.screen.v1.Screens.getButtons(screen).add(button);

        boolean volcanoes = ClientConfig.LAST_VOLCANOES.get();
        HemisphereSetting.setPendingVolcanoes(volcanoes);
        CycleButton<Boolean> volcanoButton = CycleButton.onOffBuilder(volcanoes)
                .withTooltip(v -> Tooltip.create(Component.translatable("volcano.naturaldisasters.world_option.tooltip")))
                .create(screen.width - width - 6, screen.height - 33 - 48, width, 20,
                        Component.translatable("volcano.naturaldisasters.world_option"), (b, value) -> {
                            HemisphereSetting.setPendingVolcanoes(value);
                            ClientConfig.LAST_VOLCANOES.set(value);
                            ClientConfig.SPEC.save();
                        });
        net.fabricmc.fabric.api.client.screen.v1.Screens.getButtons(screen).add(volcanoButton);
    }
}
