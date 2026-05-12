package com.example.shock;

import com.mojang.logging.LogUtils;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import org.slf4j.Logger;

@Mod(Shock.MOD_ID)
public class Shock {
    public static final String MOD_ID = "shock";
    public static final Logger LOGGER = LogUtils.getLogger();

    public Shock() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, ShockConfig.SPEC);
        MinecraftForge.EVENT_BUS.register(new ShockEventHandler());
    }
}
