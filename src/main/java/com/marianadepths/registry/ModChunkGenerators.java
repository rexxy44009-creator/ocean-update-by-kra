package com.marianadepths.registry;

import com.mojang.serialization.Codec;
import com.marianadepths.MarianaDepths;
import com.marianadepths.world.DeepOceanChunkGenerator;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public final class ModChunkGenerators {
    public static final DeferredRegister<Codec<? extends ChunkGenerator>> CHUNK_GENERATORS =
        DeferredRegister.create(Registries.CHUNK_GENERATOR, MarianaDepths.MOD_ID);

    public static final RegistryObject<Codec<DeepOceanChunkGenerator>> DEEP_OCEAN =
        CHUNK_GENERATORS.register("deep_ocean", () -> DeepOceanChunkGenerator.CODEC);

    private ModChunkGenerators() {
    }
}
