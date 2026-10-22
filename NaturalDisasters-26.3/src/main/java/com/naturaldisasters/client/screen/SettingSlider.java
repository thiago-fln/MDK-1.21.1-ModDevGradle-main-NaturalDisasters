package com.naturaldisasters.client.screen;

import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;

import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;

/**
 * Slider over a numeric range with a step. {@code onChange} runs while dragging (cheap client options);
 * {@code onRelease} runs once when the mouse is released (server options, so dragging doesn't spam packets).
 */
public class SettingSlider extends AbstractSliderButton {
    private final Component label;
    private final double min, max, step;
    private final DoubleFunction<String> format;
    private final DoubleConsumer onChange, onRelease;
    private boolean changed;

    public SettingSlider(int x, int y, int width, Component label, double min, double max, double step, double current,
                         DoubleFunction<String> format, DoubleConsumer onChange, DoubleConsumer onRelease) {
        super(x, y, width, 20, Component.empty(), max > min ? (current - min) / (max - min) : 0);
        this.label = label;
        this.min = min;
        this.max = max;
        this.step = step;
        this.format = format;
        this.onChange = onChange;
        this.onRelease = onRelease;
        updateMessage();
    }

    public double realValue() {
        double v = min + value * (max - min);
        return Math.max(min, Math.min(max, Math.round(v / step) * step));
    }

    @Override
    protected void updateMessage() {
        setMessage(Component.empty().append(label).append(": ").append(format.apply(realValue())));
    }

    @Override
    protected void applyValue() {
        changed = true;
        if (onChange != null) onChange.accept(realValue());
    }

    @Override
    public void onRelease(net.minecraft.client.input.MouseButtonEvent event) {
        super.onRelease(event);
        if (changed && onRelease != null) onRelease.accept(realValue());
        changed = false;
    }
}
