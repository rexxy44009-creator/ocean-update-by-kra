package com.marianadepths.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/**
 * The "Deep Sea Pressure" status effect. The level (I to X) shows how deep you are. The damage
 * itself is dealt once a second by {@link com.marianadepths.PressureHandler}, so it stays exact
 * and does not depend on effect-duration quirks.
 */
public class PressureEffect extends MobEffect {
    public PressureEffect() {
        super(MobEffectCategory.HARMFUL, 0x0B2A4A);
    }
}
