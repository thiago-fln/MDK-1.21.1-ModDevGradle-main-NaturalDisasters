package com.naturaldisasters.client.screen;

import com.naturaldisasters.ClientConfig;
import com.naturaldisasters.client.ClientWeatherState;
import com.naturaldisasters.network.SettingChangePayload;
import com.naturaldisasters.settings.ServerSettings;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * In-game settings (key N, or Mods → Natural Disasters → Config).
 * <ul>
 *   <li><b>Graphics</b> — per player, saved in the client config: presets plus individual options.</li>
 *   <li><b>Realism</b> — server options (destruction, flying blocks, which disasters happen). Everyone can see
 *       them; only operators or the world owner can change them, and changes reach every player.</li>
 * </ul>
 */
public class SettingsScreen extends Screen {
    private static final int COL = 150, GAP = 10, ROW = 22;
    private static boolean realismTab;

    @Nullable
    private final Screen parent;
    private boolean requested;

    public SettingsScreen(@Nullable Screen parent) {
        super(Component.translatable("settings.naturaldisasters.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int left = width / 2 - COL - GAP / 2, right = width / 2 + GAP / 2;
        addRenderableWidget(Button.builder(Component.translatable("settings.naturaldisasters.tab.graphics"), b -> switchTab(false))
                .bounds(left, 30, COL, 20).build()).active = realismTab;
        addRenderableWidget(Button.builder(Component.translatable("settings.naturaldisasters.tab.realism"), b -> switchTab(true))
                .bounds(right, 30, COL, 20).build()).active = !realismTab;

        if (realismTab) initRealism(left, right);
        else initGraphics(left, right);

        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
                .bounds(width / 2 - 100, height - 28, 200, 20).build());
    }

    private void switchTab(boolean realism) {
        realismTab = realism;
        rebuildWidgets();
    }

    // ------------------------------------------------------------------ graphics (client)

    private void initGraphics(int left, int right) {
        int y = 62;
        int presetW = (COL * 2 + GAP - 3 * 4) / 4;
        ClientConfig.GraphicsPreset[] presets = {ClientConfig.GraphicsPreset.LOW, ClientConfig.GraphicsPreset.MEDIUM,
                ClientConfig.GraphicsPreset.HIGH, ClientConfig.GraphicsPreset.ULTRA};
        for (int i = 0; i < presets.length; i++) {
            ClientConfig.GraphicsPreset p = presets[i];
            Button b = Button.builder(Component.translatable("settings.naturaldisasters.preset." + p.name().toLowerCase()), btn -> {
                p.apply();
                rebuildWidgets();
            }).bounds(left + i * (presetW + 4), y, presetW, 20).build();
            b.active = ClientConfig.GRAPHICS_PRESET.get() != p;
            addRenderableWidget(b);
        }
        y += ROW + 4;

        addRenderableWidget(slider(left, y, "particles", 0, 3, 0.05, ClientConfig.PARTICLE_DENSITY, SettingsScreen::percent));
        addRenderableWidget(slider(right, y, "dust_cloud", 0, 2, 0.05, ClientConfig.DUST_CLOUD_DENSITY, SettingsScreen::percent));
        y += ROW;
        addRenderableWidget(CycleButton.<Integer>builder(v -> Component.translatable("settings.naturaldisasters.detail." + v), ClientConfig.FUNNEL_DETAIL.get())
                .withValues(1, 2, 3, 4)
                .create(left, y, COL, 20, Component.translatable("settings.naturaldisasters.funnel_detail"),
                        (b, v) -> custom(() -> ClientConfig.FUNNEL_DETAIL.set(v))));
        addRenderableWidget(toggle(right, y, "block_debris", ClientConfig.BLOCK_DEBRIS));
        y += ROW;
        addRenderableWidget(toggle(left, y, "ground_particles", ClientConfig.GROUND_PARTICLES));
        addRenderableWidget(new SettingSlider(right, y, COL, Component.translatable("settings.naturaldisasters.cloud_range"),
                128, 2048, 64, ClientConfig.CLOUD_RANGE.get(), v -> (int) v + "",
                v -> custom(() -> ClientConfig.CLOUD_RANGE.set((int) v)), null));
        y += ROW;
        addRenderableWidget(toggle(left, y, "storm_clouds", ClientConfig.STORM_CLOUDS));
        addRenderableWidget(toggle(right, y, "replace_clouds", ClientConfig.REPLACE_VANILLA_CLOUDS));
        y += ROW;
        addRenderableWidget(toggle(left, y, "camera_shake", ClientConfig.CAMERA_SHAKE));
        AbstractWidget adaptive = toggle(right, y, "adaptive", ClientConfig.ADAPTIVE);
        adaptive.setTooltip(Tooltip.create(Component.translatable("settings.naturaldisasters.adaptive.tooltip")));
        addRenderableWidget(adaptive);
    }

    private SettingSlider slider(int x, int y, String key, double min, double max, double step,
                                 ModConfigSpec.DoubleValue value, java.util.function.DoubleFunction<String> fmt) {
        return new SettingSlider(x, y, COL, Component.translatable("settings.naturaldisasters." + key), min, max, step,
                value.get(), fmt, v -> custom(() -> value.set(v)), null);
    }

    private CycleButton<Boolean> toggle(int x, int y, String key, ModConfigSpec.BooleanValue value) {
        return CycleButton.onOffBuilder(value.get()).create(x, y, COL, 20,
                Component.translatable("settings.naturaldisasters." + key), (b, v) -> custom(() -> value.set(v)));
    }

    /** Any hand-made change turns the preset into CUSTOM. */
    private void custom(Runnable change) {
        change.run();
        ClientConfig.GRAPHICS_PRESET.set(ClientConfig.GraphicsPreset.CUSTOM);
    }

    // ------------------------------------------------------------------ realism (server)

    private void initRealism(int left, int right) {
        if (minecraft == null || minecraft.getConnection() == null) return; // shown as a message in render()
        if (!requested) {
            requested = true;
            net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new SettingChangePayload(Map.of())); // ask the server for the current values
        }
        Map<String, Double> values = ClientWeatherState.serverSettings;
        if (values.isEmpty()) return;
        boolean edit = ClientWeatherState.canEditServerSettings;
        int y = 62;
        int presetW = (COL * 2 + GAP - 3 * 4) / 4;
        ServerSettings.Preset[] presets = ServerSettings.Preset.values();
        for (int i = 0; i < presets.length; i++) {
            ServerSettings.Preset p = presets[i];
            Button b = Button.builder(Component.translatable("settings.naturaldisasters.realism." + p.name().toLowerCase()),
                    btn -> send(new HashMap<>(p.values))).bounds(left + i * (presetW + 4), y, presetW, 20).build();
            b.setTooltip(Tooltip.create(Component.translatable("settings.naturaldisasters.realism." + p.name().toLowerCase() + ".tooltip")));
            b.active = edit && !matches(p, values);
            addRenderableWidget(b);
        }
        y += ROW + 4;

        int i = 0;
        for (ServerSettings.Entry entry : ServerSettings.ENTRIES) {
            int x = i % 2 == 0 ? left : right;
            int rowY = y + (i / 2) * ROW;
            double current = values.getOrDefault(entry.key(), entry.min());
            Component label = Component.translatable("settings.naturaldisasters.server." + entry.key());
            AbstractWidget w;
            if (entry.kind() == ServerSettings.Kind.BOOL) {
                w = CycleButton.onOffBuilder(current >= 0.5).create(x, rowY, COL, 20, label,
                        (b, v) -> send(Map.of(entry.key(), v ? 1.0 : 0.0)));
            } else {
                boolean isInt = entry.kind() == ServerSettings.Kind.INT;
                w = new SettingSlider(x, rowY, COL, label, entry.min(), entry.max(), isInt ? 1 : 0.05, current,
                        isInt ? v -> String.valueOf((int) v) : SettingsScreen::percent, null, v -> send(Map.of(entry.key(), v)));
            }
            w.active = edit;
            addRenderableWidget(w);
            i++;
        }
    }

    private static boolean matches(ServerSettings.Preset preset, Map<String, Double> values) {
        for (Map.Entry<String, Double> e : preset.values.entrySet()) {
            Double v = values.get(e.getKey());
            if (v == null || Math.abs(v - e.getValue()) > 1e-3) return false;
        }
        return true;
    }

    private void send(Map<String, Double> changes) {
        net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new SettingChangePayload(changes));
    }

    /** New values arrived from the server: rebuild so every widget shows them. */
    public void onServerSettings() {
        if (realismTab) rebuildWidgets();
    }

    // ------------------------------------------------------------------ misc

    private static String percent(double v) {
        return Math.round(v * 100) + "%";
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        g.centeredText(font, title, width / 2, 12, 0xFFFFFFFF);
        if (!realismTab) {
            Component preset = Component.translatable("settings.naturaldisasters.current_preset",
                    Component.translatable("settings.naturaldisasters.preset." + ClientConfig.GRAPHICS_PRESET.get().name().toLowerCase()));
            g.centeredText(font, preset, width / 2, 54, 0xFFA0A0A0);
            return;
        }
        Component note;
        int color;
        if (minecraft == null || minecraft.getConnection() == null) {
            note = Component.translatable("settings.naturaldisasters.realism.join_world");
            color = 0xFFFFAA55;
        } else if (ClientWeatherState.serverSettings.isEmpty()) {
            note = Component.translatable("settings.naturaldisasters.realism.loading");
            color = 0xFFA0A0A0;
        } else if (!ClientWeatherState.canEditServerSettings) {
            note = Component.translatable("settings.naturaldisasters.realism.ops_only").withStyle(ChatFormatting.RED);
            color = 0xFFFF5555;
        } else {
            note = Component.translatable("settings.naturaldisasters.realism.applies_to_all");
            color = 0xFFA0A0A0;
        }
        g.centeredText(font, note, width / 2, 54, color);
    }

    @Override
    public void onClose() {
        ClientConfig.SPEC.save();
        if (minecraft != null) minecraft.gui.setScreen(parent);
    }
}
