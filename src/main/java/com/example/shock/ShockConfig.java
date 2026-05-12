package com.example.shock;

import net.minecraftforge.common.ForgeConfigSpec;

public final class ShockConfig {
    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.DoubleValue NO_BOOST_MAX_SPEED;
    public static final ForgeConfigSpec.DoubleValue FIREWORK_SPEED;
    public static final ForgeConfigSpec.DoubleValue FIREWORK_EXPLOSION_POWER;
    public static final ForgeConfigSpec.DoubleValue RIPTIDE_SPEED;
    public static final ForgeConfigSpec.DoubleValue RIPTIDE_EXPLOSION_POWER;
    public static final ForgeConfigSpec.DoubleValue MAX_EXPLOSION_POWER;
    public static final ForgeConfigSpec.IntValue COOLDOWN_TICKS;
    public static final ForgeConfigSpec.BooleanValue BREAK_BLOCKS;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();

        builder.push("elytra_impact");
        NO_BOOST_MAX_SPEED = builder
                .comment("Speeds at or below this value do not trigger impact explosions. Set above normal elytra gliding speed.")
                .defineInRange("noBoostMaxSpeed", 1.10D, 0.0D, 20.0D);
        FIREWORK_SPEED = builder
                .comment("Calibration speed for a typical firework-boosted elytra impact.")
                .defineInRange("fireworkSpeed", 1.75D, 0.0D, 20.0D);
        FIREWORK_EXPLOSION_POWER = builder
                .comment("Explosion power at fireworkSpeed. The default is tuned to break roughly a 5-block radius through stone.")
                .defineInRange("fireworkExplosionPower", 40.0D, 0.0D, 500.0D);
        RIPTIDE_SPEED = builder
                .comment("Calibration speed for a fast riptide-plus-elytra impact.")
                .defineInRange("riptideSpeed", 3.20D, 0.0D, 20.0D);
        RIPTIDE_EXPLOSION_POWER = builder
                .comment("Explosion power at riptideSpeed. The default is tuned to break roughly a 20-block radius through stone.")
                .defineInRange("riptideExplosionPower", 160.0D, 0.0D, 500.0D);
        MAX_EXPLOSION_POWER = builder
                .comment("Maximum explosion power after speed scaling.")
                .defineInRange("maxExplosionPower", 180.0D, 0.0D, 500.0D);
        COOLDOWN_TICKS = builder
                .comment("Per-player cooldown between impact explosions.")
                .defineInRange("cooldownTicks", 20, 0, 20 * 60);
        BREAK_BLOCKS = builder
                .comment("Whether impact explosions break blocks. Disable for damage-only shockwaves.")
                .define("breakBlocks", true);
        builder.pop();

        SPEC = builder.build();
    }

    private ShockConfig() {
    }
}
