package com.naturaldisasters.registry;

import com.naturaldisasters.NaturalDisasters;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;

public final class ModTags {
    /** Blocks no disaster can destroy, lift or crack (reinforced blocks, storm shelter door and hatch). */
    public static final TagKey<Block> DISASTER_PROOF = TagKey.create(Registries.BLOCK, NaturalDisasters.id("disaster_proof"));
    /** Blocks that hold back water: tsunami waves and hurricane surge can't wash them away (sandbags). */
    public static final TagKey<Block> WAVE_PROOF = TagKey.create(Registries.BLOCK, NaturalDisasters.id("wave_proof"));

    private ModTags() {}
}
