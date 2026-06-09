package com.example.shock;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

public final class ShockConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH = FabricLoader.getInstance().getConfigDir().resolve("shock.json");

    // ---------- config fields ----------
    public double noBoostMaxSpeed = 1.10;
    public double fireworkSpeed = 1.75;
    public double fireworkExplosionPower = 40.0;
    public double riptideSpeed = 3.20;
    public double riptideExplosionPower = 160.0;
    public double maxExplosionPower = 240.0;
    public int cooldownTicks = 20;
    public boolean breakBlocks = true;
    public double explosionRadiusMultiplier = 1.3;

    // ---------- singleton ----------
    private static ShockConfig instance = new ShockConfig();

    public static ShockConfig get() {
        return instance;
    }

    // ---------- load / save ----------
    public static void load() {
        if (Files.exists(CONFIG_PATH)) {
            try (Reader reader = Files.newBufferedReader(CONFIG_PATH)) {
                instance = GSON.fromJson(reader, ShockConfig.class);
                if (instance == null) {
                    instance = new ShockConfig();
                }
                Shock.LOGGER.info("Loaded shock config from {}", CONFIG_PATH);
            } catch (Exception e) {
                Shock.LOGGER.error("Failed to load shock config, using defaults", e);
                instance = new ShockConfig();
            }
        } else {
            instance = new ShockConfig();
            save();
        }
    }

    public static void save() {
        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            try (Writer writer = Files.newBufferedWriter(CONFIG_PATH)) {
                GSON.toJson(instance, writer);
            }
        } catch (Exception e) {
            Shock.LOGGER.error("Failed to save shock config", e);
        }
    }

    // ---------- convenience getters ----------
    public static double noBoostMaxSpeed() {
        return get().noBoostMaxSpeed;
    }

    public static double fireworkSpeed() {
        return get().fireworkSpeed;
    }

    public static double fireworkExplosionPower() {
        return get().fireworkExplosionPower;
    }

    public static double riptideSpeed() {
        return get().riptideSpeed;
    }

    public static double riptideExplosionPower() {
        return get().riptideExplosionPower;
    }

    public static double maxExplosionPower() {
        return get().maxExplosionPower;
    }

    public static int cooldownTicks() {
        return get().cooldownTicks;
    }

    public static boolean breakBlocks() {
        return get().breakBlocks;
    }

    public static double explosionRadiusMultiplier() {
        return get().explosionRadiusMultiplier;
    }

    private ShockConfig() {
    }
}
