package com.naturaldisasters.client;

import com.naturaldisasters.ClientConfig;
import net.minecraft.client.Minecraft;

/**
 * Client performance guard. Keeps a smoothed "quality" factor that drops when the frame rate falls (adaptive
 * mode) and a per-tick budget for tornado particles, so even several big tornadoes can't freeze a weak PC.
 */
public final class Perf {
    private static final int BASE_BUDGET = 260;
    private static float quality = 1f;
    private static int budget = BASE_BUDGET;

    private Perf() {}

    /** Called once per client tick. */
    public static void tick() {
        float target = 1f;
        if (ClientConfig.ADAPTIVE.get()) {
            int fps = Minecraft.getInstance().getFps();
            target = Math.max(0.15f, Math.min(1f, (fps - 15) / 40f)); // full quality from ~55 FPS, minimum below 20
        }
        // drop quickly, recover slowly
        quality += (target - quality) * (target < quality ? 0.3f : 0.03f);
        budget = Math.round(BASE_BUDGET * ClientConfig.PARTICLE_DENSITY.get().floatValue() * quality);
    }

    /** Effect multiplier from the adaptive mode (1 = full quality). */
    public static float quality() {
        return quality;
    }

    /** Takes up to {@code wanted} particles from this tick's budget and returns how many may be spawned. */
    public static int take(int wanted) {
        int n = Math.max(0, Math.min(wanted, budget));
        budget -= n;
        return n;
    }
}
