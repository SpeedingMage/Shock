package com.example.shock;

import com.mojang.logging.LogUtils;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import org.slf4j.Logger;

public class Shock implements ModInitializer {
    public static final String MOD_ID = "shock";
    public static final Logger LOGGER = LogUtils.getLogger();

    @Override
    public void onInitialize() {
        ShockConfig.load();
        ShockEventHandler handler = new ShockEventHandler();
        ServerTickEvents.END_SERVER_TICK.register(handler::onServerTick);
        LOGGER.info("Shock mod initialized — elytra impacts go boom!");
    }
}
