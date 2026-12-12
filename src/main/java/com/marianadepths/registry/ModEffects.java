package com.marianadepths.registry;

import com.marianadepths.MarianaDepths;
import com.marianadepths.effect.PressureEffect;
import net.minecraft.world.effect.MobEffect;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModEffects {
    public static final DeferredRegister<MobEffect> EFFECTS =
        DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, MarianaDepths.MOD_ID);

    public static final RegistryObject<MobEffect> PRESSURE = EFFECTS.register("pressure", PressureEffect::new);

    private ModEffects() {
    }
}
