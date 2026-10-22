package com.naturaldisasters.client.sound;

import com.naturaldisasters.client.ClientWeatherState;
import com.naturaldisasters.registry.ModRegistry;
import net.minecraft.sounds.SoundSource;

/** Howling hurricane wind around the player; muffled indoors. */
public class HurricaneSound extends LoopingSound {
    public HurricaneSound() {
        super(ModRegistry.HURRICANE_WIND.get(), SoundSource.WEATHER);
        this.relative = true;
        this.x = this.y = this.z = 0;
        update();
    }

    @Override
    protected void update() {
        float wind = ClientWeatherState.hurricaneWind;
        if (wind <= 0.01f && age() > 20) {
            finish();
            return;
        }
        volume = Math.max(0.001f, wind * 1.1f);
        pitch = 0.6f + wind * 0.4f;
    }
}
