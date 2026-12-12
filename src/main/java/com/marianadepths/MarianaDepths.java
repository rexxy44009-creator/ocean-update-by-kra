package com.marianadepths;

import com.marianadepths.registry.ModChunkGenerators;
import com.marianadepths.registry.ModEffects;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(MarianaDepths.MOD_ID)
public class MarianaDepths {
    public static final String MOD_ID = "marianadepths";

    public MarianaDepths() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        ModChunkGenerators.CHUNK_GENERATORS.register(modBus);
        ModEffects.EFFECTS.register(modBus);
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, Config.SPEC);
    }
}
