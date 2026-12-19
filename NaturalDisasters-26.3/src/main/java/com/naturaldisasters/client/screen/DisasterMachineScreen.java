package com.naturaldisasters.client.screen;

import com.naturaldisasters.machine.DisasterMachine;
import com.naturaldisasters.machine.DisasterMachine.Kind;
import com.naturaldisasters.network.MachineInvokePayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.List;

/**
 * Disaster machine screen: the disasters on the left; on the right the chosen one's description, its type,
 * intensity and distance (when it has them) and the button that summons it. The choices are remembered.
 */
public class DisasterMachineScreen extends Screen {
    private static final int W = 340, H = 226, LIST_W = 112, ROW = 22;
    private static Kind selected = Kind.TORNADO;
    private static final int[] VARIANT = new int[Kind.values().length];
    private static final int[] INTENSITY = new int[Kind.values().length];
    private static final int[] DISTANCE = new int[Kind.values().length];

    static {
        for (Kind k : Kind.values()) {
            INTENSITY[k.ordinal()] = k.defIntensity;
            DISTANCE[k.ordinal()] = k.defDistance;
        }
    }

    private final BlockPos pos;
    private int left, top;

    public DisasterMachineScreen(BlockPos pos) {
        super(Component.translatable("block.naturaldisasters.disasters_machine"));
        this.pos = pos;
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
        Kind[] kinds = Kind.values();
        for (int i = 0; i < kinds.length; i++) {
            Kind k = kinds[i];
            Button b = Button.builder(Component.translatable(k.key()), btn -> {
                selected = k;
                rebuildWidgets();
            }).bounds(left + 8, top + 24 + i * 21, LIST_W - 8, 19).build();
            b.active = k != selected;
            addRenderableWidget(b);
        }

        int x = left + LIST_W + 10, w = W - LIST_W - 18;
        int y = top + 92;
        int i = selected.ordinal();
        if (!selected.variants.isEmpty()) {
            addRenderableWidget(Button.builder(variantLabel(), btn -> {
                int n = selected.variants.size();
                VARIANT[i] = (VARIANT[i] + 1) % n;
                btn.setMessage(variantLabel());
            }).bounds(x, y, w, 20).build());
            y += ROW;
        }
        if (selected.hasIntensity()) {
            Kind k = selected;
            addRenderableWidget(new SettingSlider(x, y, w, Component.translatable("machine.naturaldisasters.intensity." + k.id),
                    k.minIntensity, k.maxIntensity, k.intensityStep, INTENSITY[i], v -> k.intensityText((int) v).getString(),
                    v -> INTENSITY[i] = (int) v, null));
            y += ROW;
        }
        if (selected.hasDistance()) {
            Kind k = selected;
            addRenderableWidget(new SettingSlider(x, y, w, Component.translatable(k == Kind.FLOOD
                    ? "machine.naturaldisasters.limit" : "machine.naturaldisasters.distance"),
                    k.minDistance, k.maxDistance, k.distanceStep, DISTANCE[i],
                    v -> Component.translatable("machine.naturaldisasters.value.blocks", (int) v).getString(),
                    v -> DISTANCE[i] = (int) v, null));
        }

        addRenderableWidget(Button.builder(Component.translatable("machine.naturaldisasters.invoke").withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
                btn -> invoke()).bounds(x, top + H - 30, w, 22).build());
    }

    private Component variantLabel() {
        return Component.translatable("machine.naturaldisasters.type", selected.variantName(VARIANT[selected.ordinal()]));
    }

    private void invoke() {
        int i = selected.ordinal();
        ClientPacketDistributor.sendToServer(new MachineInvokePayload(pos, i, VARIANT[i], INTENSITY[i], DISTANCE[i]));
        onClose();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        g.fill(left, top, left + W, top + H, 0xE0101418);
        g.outline(left, top, W, H, 0xFF5A6470);
        g.fill(left + LIST_W + 2, top + 22, left + LIST_W + 3, top + H - 8, 0xFF3A424C);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        g.centeredText(font, title, left + W / 2, top + 8, 0xFFE8C860);
        int x = left + LIST_W + 10, w = W - LIST_W - 18;
        g.text(font, Component.translatable(selected.key()).withStyle(ChatFormatting.BOLD), x, top + 26, 0xFFFFFFFF);
        int y = top + 40;
        List<FormattedCharSequence> lines = font.split(Component.translatable("machine.naturaldisasters.info." + selected.id), w);
        for (int n = 0; n < Math.min(5, lines.size()); n++) {
            g.text(font, lines.get(n), x, y, 0xFFB8C0C8, false);
            y += 10;
        }
        Component need = switch (selected) {
            case VOLCANO -> Component.translatable("machine.naturaldisasters.needs_volcano", DisasterMachine.VOLCANO_RANGE);
            case HURRICANE -> Component.translatable("machine.naturaldisasters.needs_ocean", DisasterMachine.HURRICANE_RANGE);
            case TSUNAMI -> Component.translatable("machine.naturaldisasters.needs_sea");
            default -> null;
        };
        if (need != null) {
            int ny = top + H - 54;
            for (FormattedCharSequence line : font.split(need.copy().withStyle(ChatFormatting.GOLD), w)) {
                g.text(font, line, x, ny, 0xFFFFFFFF, false);
                ny += 10;
            }
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
