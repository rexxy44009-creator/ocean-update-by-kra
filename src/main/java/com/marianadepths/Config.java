package com.marianadepths;

import net.minecraftforge.common.ForgeConfigSpec;

/** Editable in config/marianadepths-common.toml once the game has run once. */
public final class Config {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue PRESSURE_ENABLED;
    public static final ForgeConfigSpec.IntValue PRESSURE_START_DEPTH;
    public static final ForgeConfigSpec.IntValue BLOCKS_PER_LEVEL;
    public static final ForgeConfigSpec.DoubleValue BASE_DAMAGE;
    public static final ForgeConfigSpec.DoubleValue DAMAGE_PER_LEVEL;
    public static final ForgeConfigSpec.BooleanValue SHOW_DEPTH_READOUT;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        builder.push("pressure");
        PRESSURE_ENABLED = builder
            .comment("Turn deep-sea pressure damage on or off.")
            .define("enabled", true);
        PRESSURE_START_DEPTH = builder
            .comment("Water depth (blocks below sea level) where pressure starts to hurt.")
            .defineInRange("startDepth", 35, 0, 600);
        BLOCKS_PER_LEVEL = builder
            .comment("Every this many blocks deeper adds one pressure level (maximum level is X = 10).")
            .defineInRange("blocksPerLevel", 60, 10, 600);
        BASE_DAMAGE = builder
            .comment("Damage per second at pressure level I, in half-hearts (1.0 = half a heart).")
            .defineInRange("baseDamage", 0.5D, 0.0D, 40.0D);
        DAMAGE_PER_LEVEL = builder
            .comment("Extra damage per second for every pressure level above I.")
            .defineInRange("damagePerLevel", 0.7D, 0.0D, 40.0D);
        SHOW_DEPTH_READOUT = builder
            .comment("Show 'Depth / Pressure' on the action bar while you are under pressure.")
            .define("showDepthReadout", true);
        builder.pop();
        SPEC = builder.build();
    }

    private Config() {
    }
}
