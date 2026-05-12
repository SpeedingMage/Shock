package com.example.shock;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class ShockEventHandler {
    private final Map<UUID, Vec3> previousFlightVelocity = new HashMap<>();
    private final Map<UUID, Vec3> previousFlightPosition = new HashMap<>();
    private final Map<UUID, Integer> impactCooldowns = new HashMap<>();

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.player.level.isClientSide()) {
            return;
        }

        if (!(event.player instanceof ServerPlayer player) || !(player.level instanceof ServerLevel level)) {
            return;
        }

        UUID playerId = player.getUUID();
        tickCooldown(playerId);

        Vec3 currentVelocity = player.getDeltaMovement();
        Vec3 currentPosition = player.position();
        Vec3 impactVelocity = previousFlightVelocity.get(playerId);
        Vec3 previousPosition = previousFlightPosition.get(playerId);
        boolean wasFlying = impactVelocity != null && previousPosition != null;
        boolean isFlying = player.isFallFlying();

        if (!isFlying && !wasFlying) {
            previousFlightVelocity.remove(playerId);
            previousFlightPosition.remove(playerId);
            return;
        }

        if (impactVelocity == null) {
            impactVelocity = currentVelocity;
        }
        if (previousPosition == null) {
            previousPosition = currentPosition.subtract(impactVelocity);
        }

        if (isFlying) {
            previousFlightVelocity.put(playerId, currentVelocity);
            previousFlightPosition.put(playerId, currentPosition);
        } else {
            previousFlightVelocity.remove(playerId);
            previousFlightPosition.remove(playerId);
        }

        double speed = impactVelocity.length();
        if (speed <= ShockConfig.NO_BOOST_MAX_SPEED.get() || impactCooldowns.containsKey(playerId)) {
            return;
        }

        Entity hitEntity = findHitEntity(player, impactVelocity);
        BlockHitResult hitBlock = findHitBlock(level, player, previousPosition, currentPosition, impactVelocity);

        if (hitBlock == null && hitEntity == null) {
            return;
        }

        Vec3 explosionPosition = hitEntity == null ? hitBlock.getLocation() : hitEntity.position();
        explode(level, player, explosionPosition, speed);
        impactCooldowns.put(playerId, ShockConfig.COOLDOWN_TICKS.get());
    }

    private void tickCooldown(UUID playerId) {
        Integer cooldown = impactCooldowns.get(playerId);
        if (cooldown == null) {
            return;
        }

        if (cooldown <= 1) {
            impactCooldowns.remove(playerId);
        } else {
            impactCooldowns.put(playerId, cooldown - 1);
        }
    }

    private Entity findHitEntity(ServerPlayer player, Vec3 impactVelocity) {
        AABB sweptBounds = player.getBoundingBox()
                .expandTowards(impactVelocity.normalize().scale(1.25D))
                .inflate(0.45D);
        List<Entity> hits = player.level.getEntities(player, sweptBounds, entity -> entity.isAlive() && entity.isPickable());
        if (hits.isEmpty()) {
            return null;
        }

        return hits.get(0);
    }

    private BlockHitResult findHitBlock(ServerLevel level, ServerPlayer player, Vec3 previousPosition, Vec3 currentPosition, Vec3 impactVelocity) {
        if (player.horizontalCollision || player.verticalCollision || player.isOnGround()) {
            return BlockHitResult.miss(currentPosition, player.getDirection(), player.blockPosition());
        }

        Vec3 direction = impactVelocity.normalize();
        Vec3 start = previousPosition.add(0.0D, player.getBbHeight() * 0.5D, 0.0D).subtract(direction.scale(0.2D));
        Vec3 end = currentPosition.add(0.0D, player.getBbHeight() * 0.5D, 0.0D).add(direction.scale(0.8D));
        BlockHitResult result = level.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        return result.getType() == HitResult.Type.BLOCK ? result : null;
    }

    private void explode(ServerLevel level, ServerPlayer player, Vec3 position, double speed) {
        float clampedPower = (float) Math.min(calculateExplosionPower(speed), ShockConfig.MAX_EXPLOSION_POWER.get());
        Explosion.BlockInteraction blockInteraction = ShockConfig.BREAK_BLOCKS.get()
                ? Explosion.BlockInteraction.BREAK
                : Explosion.BlockInteraction.NONE;

        level.explode(player, position.x, position.y, position.z, clampedPower, blockInteraction);
    }

    private double calculateExplosionPower(double speed) {
        double noBoostSpeed = ShockConfig.NO_BOOST_MAX_SPEED.get();
        double fireworkSpeed = Math.max(ShockConfig.FIREWORK_SPEED.get(), noBoostSpeed + 0.01D);
        double riptideSpeed = Math.max(ShockConfig.RIPTIDE_SPEED.get(), fireworkSpeed + 0.01D);
        double fireworkPower = ShockConfig.FIREWORK_EXPLOSION_POWER.get();
        double riptidePower = Math.max(ShockConfig.RIPTIDE_EXPLOSION_POWER.get(), fireworkPower);

        if (speed <= fireworkSpeed) {
            return interpolate(speed, noBoostSpeed, fireworkSpeed, 0.0D, fireworkPower);
        }

        if (speed <= riptideSpeed) {
            return interpolate(speed, fireworkSpeed, riptideSpeed, fireworkPower, riptidePower);
        }

        double highSpeedSlope = (riptidePower - fireworkPower) / (riptideSpeed - fireworkSpeed);
        return riptidePower + (speed - riptideSpeed) * highSpeedSlope;
    }

    private double interpolate(double value, double fromValue, double toValue, double fromResult, double toResult) {
        double progress = (value - fromValue) / (toValue - fromValue);
        return fromResult + progress * (toResult - fromResult);
    }
}
