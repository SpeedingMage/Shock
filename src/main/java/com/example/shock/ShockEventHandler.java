package com.example.shock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class ShockEventHandler {
    private static final Set<Block> IMMUNE_BLOCKS = Set.of(
            Blocks.BEDROCK, Blocks.BARRIER,
            Blocks.END_PORTAL, Blocks.END_PORTAL_FRAME,
            Blocks.COMMAND_BLOCK, Blocks.CHAIN_COMMAND_BLOCK,
            Blocks.REPEATING_COMMAND_BLOCK, Blocks.STRUCTURE_BLOCK,
            Blocks.JIGSAW, Blocks.LIGHT, Blocks.MOVING_PISTON
    );

    private final Map<UUID, Vec3> previousFlightVelocity = new HashMap<>();
    private final Map<UUID, Vec3> previousFlightPosition = new HashMap<>();
    private final Map<UUID, int[]> impactCooldowns = new HashMap<>();

    public void onServerTick(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!(((Entity) player).level() instanceof ServerLevel level)) {
                continue;
            }
            handlePlayerTick(player, level);
        }
    }

    private void handlePlayerTick(ServerPlayer player, ServerLevel level) {
        UUID playerId = player.getUUID();
        tickCooldown(playerId);

        boolean isFlying = player.isFallFlying();
        Vec3 currentVelocity = player.getDeltaMovement();
        Vec3 currentPosition = player.position();

        // Retrieve stored values from the *previous* tick
        Vec3 storedVelocity = previousFlightVelocity.get(playerId);
        Vec3 storedPosition = previousFlightPosition.get(playerId);

        if (!isFlying) {
            // Player just stopped flying — check if it was due to a collision
            if (storedVelocity != null) {
                double speed = storedVelocity.length();
                if (speed > ShockConfig.noBoostMaxSpeed() && !impactCooldowns.containsKey(playerId)) {
                    boolean collided = player.horizontalCollision
                            || player.verticalCollision
                            || player.onGround()
                            || isPositionInsideBlock(level, player);
                    if (collided) {
                        Vec3 explosionPos = findBlockHitPosition(level, player, storedPosition, currentPosition, storedVelocity);
                        explode(level, player, explosionPos, speed);
                        impactCooldowns.put(playerId, new int[]{ShockConfig.cooldownTicks()});
                    }
                }
            }
            previousFlightVelocity.remove(playerId);
            previousFlightPosition.remove(playerId);
            return;
        }

        // Player is flying
        if (storedVelocity == null) {
            // First tick of flight — just initialise
            previousFlightVelocity.put(playerId, currentVelocity);
            previousFlightPosition.put(playerId, currentPosition);
            return;
        }

        // Detect collision while flying — fast-path: only collision flags
        boolean collided = player.horizontalCollision
                || player.verticalCollision
                || player.onGround();

        Entity hitEntity = findHitEntity(level, player, currentVelocity);

        if (collided || hitEntity != null) {
            // Use the *previous* tick's velocity (pre-collision) for explosion power
            double speed = storedVelocity.length();
            if (speed > ShockConfig.noBoostMaxSpeed() && !impactCooldowns.containsKey(playerId)) {
                Vec3 explosionPos;
                if (hitEntity != null) {
                    explosionPos = hitEntity.position();
                } else {
                    explosionPos = findBlockHitPosition(level, player, storedPosition, currentPosition, storedVelocity);
                }
                explode(level, player, explosionPos, speed);
                impactCooldowns.put(playerId, new int[]{ShockConfig.cooldownTicks()});
            }
        }

        // Always update stored velocity and position for the next tick
        previousFlightVelocity.put(playerId, currentVelocity);
        previousFlightPosition.put(playerId, currentPosition);
    }

    private void tickCooldown(UUID playerId) {
        int[] holder = impactCooldowns.get(playerId);
        if (holder == null) {
            return;
        }
        if (holder[0] <= 1) {
            impactCooldowns.remove(playerId);
        } else {
            holder[0]--;
        }
    }

    /**
     * Check whether the player's bounding box overlaps any solid block.
     * Called only on flight→not-flight transition (not every tick).
     */
    private boolean isPositionInsideBlock(ServerLevel level, ServerPlayer player) {
        AABB box = player.getBoundingBox().deflate(0.01);
        int minX = (int) Math.floor(box.minX);
        int maxX = (int) Math.ceil(box.maxX);
        int minY = (int) Math.floor(box.minY);
        int maxY = (int) Math.ceil(box.maxY);
        int minZ = (int) Math.floor(box.minZ);
        int maxZ = (int) Math.ceil(box.maxZ);

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = minX; x < maxX; x++) {
            for (int y = minY; y < maxY; y++) {
                for (int z = minZ; z < maxZ; z++) {
                    pos.set(x, y, z);
                    BlockState state = level.getBlockState(pos);
                    if (!state.isSolid()) continue;
                    VoxelShape shape = state.getCollisionShape(level, pos);
                    if (shape.isEmpty()) continue;
                    for (AABB aabb : shape.toAabbs()) {
                        if (aabb.move(pos).intersects(box)) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    /**
     * Find the closest block the player likely hit, using a raycast along the
     * flight direction from the previous position.
     */
    private Vec3 findBlockHitPosition(ServerLevel level, ServerPlayer player,
                                       Vec3 previousPosition, Vec3 currentPosition, Vec3 velocity) {
        // Raycast from the player's midpoint along the velocity direction
        Vec3 direction = velocity.normalize();
        Vec3 eyeHeight = new Vec3(0.0, player.getBbHeight() * 0.5, 0.0);

        // Start slightly behind the previous position, end slightly ahead of current
        Vec3 start = (previousPosition != null ? previousPosition : currentPosition)
                .add(eyeHeight)
                .subtract(direction.scale(0.3));
        Vec3 end = currentPosition.add(eyeHeight).add(direction.scale(1.2));

        BlockHitResult result = level.clip(new ClipContext(
                start, end,
                ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,
                player));

        if (result.getType() == HitResult.Type.BLOCK) {
            return result.getLocation();
        }

        // Fallback: player's current position
        return currentPosition;
    }

    private Entity findHitEntity(ServerLevel level, ServerPlayer player, Vec3 impactVelocity) {
        AABB sweptBounds = player.getBoundingBox()
                .expandTowards(impactVelocity.normalize().scale(1.25))
                .inflate(0.45);
        List<Entity> hits = level.getEntities(player, sweptBounds, Entity::isAlive);
        return hits.isEmpty() ? null : hits.get(0);
    }

    // ============================================================
    //  Custom missile-style spherical explosion
    // ============================================================

    private void explode(ServerLevel level, ServerPlayer player, Vec3 position, double speed) {
        float power = (float) Math.min(calculateExplosionPower(speed), ShockConfig.maxExplosionPower());
        double radius = (power / 8.0) * ShockConfig.explosionRadiusMultiplier();

        // 1. Block destruction — round sphere, not blocky rays
        if (ShockConfig.breakBlocks()) {
            destroyBlocksInSphere(level, position, radius);
        }

        // 2. Entity damage and knockback
        damageEntities(level, player, position, radius, power);

        // 3. Particles — flash + shockwave rings + smoke column
        spawnExplosionParticles(level, position, radius);

        // 4. Sound
        level.playSound(null, position.x, position.y, position.z,
                SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS,
                4.0F, (1.0F + (level.random.nextFloat() - level.random.nextFloat()) * 0.2F));
    }

    /**
     * Destroy every solid block inside a sphere. Uses cylinder-bounded iteration
     * so only positions actually inside the sphere are visited (no cube waste).
     * Inner 75 % always destroyed; outer 25 % uses linear-falloff probability.
     */
    private void destroyBlocksInSphere(ServerLevel level, Vec3 center, double radius) {
        double radiusSq = radius * radius;
        double innerRadiusSq = (radius * 0.75) * (radius * 0.75);
        int intRadius = (int) Math.ceil(radius);
        BlockPos centerPos = BlockPos.containing(center);
        BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos();

        int destroyed = 0;
        int maxBlocks = 50000;

        for (int dx = -intRadius; dx <= intRadius && destroyed < maxBlocks; dx++) {
            double dxSq = (double) dx * dx;
            int maxDy = (int) Math.sqrt(radiusSq - dxSq);
            for (int dy = -maxDy; dy <= maxDy && destroyed < maxBlocks; dy++) {
                double dySq = (double) dy * dy;
                double dxdySq = dxSq + dySq;
                int maxDz = (int) Math.sqrt(radiusSq - dxdySq);
                for (int dz = -maxDz; dz <= maxDz && destroyed < maxBlocks; dz++) {
                    double distSq = dxdySq + (double) dz * dz;
                    if (distSq < 0.25) continue; // skip centre voxel

                    boolean destroy;
                    if (distSq <= innerRadiusSq) {
                        destroy = true;
                    } else {
                        double dist = Math.sqrt(distSq);
                        double chance = 1.0 - (dist - radius * 0.75) / (radius * 0.25);
                        destroy = level.random.nextDouble() < chance;
                    }

                    if (!destroy) continue;

                    mpos.set(centerPos.getX() + dx, centerPos.getY() + dy, centerPos.getZ() + dz);
                    BlockState state = level.getBlockState(mpos);
                    if (state.isAir() || IMMUNE_BLOCKS.contains(state.getBlock())) {
                        continue;
                    }

                    if (distSq <= innerRadiusSq) {
                        level.removeBlock(mpos, false);
                    } else {
                        level.destroyBlock(mpos, true);
                    }
                    destroyed++;
                }
            }
        }
    }

    /**
     * Damage and knock back every living entity inside the blast radius.
     * Damage and knockback fall off linearly with distance and are scaled by
     * exposure (how much of the entity is blocked by terrain).
     */
    private void damageEntities(ServerLevel level, ServerPlayer player, Vec3 center,
                                 double radius, float power) {
        double damageRadius = radius * 1.2;
        AABB area = new AABB(
                center.x - damageRadius, center.y - damageRadius, center.z - damageRadius,
                center.x + damageRadius, center.y + damageRadius, center.z + damageRadius);

        List<Entity> entities = level.getEntities(player, area,
                e -> e.isAlive() && !e.isSpectator());

        for (Entity entity : entities) {
            double dist = entity.position().distanceTo(center);
            if (dist > damageRadius) continue;

            double exposure = calculateExposure(level, center, entity);
            if (exposure <= 0.0) continue;

            double falloff = 1.0 - (dist / damageRadius);

            // damage
            float damage = (float) (power * exposure * falloff * 0.5);
            if (damage > 0.0F) {
                entity.hurt(level.damageSources().explosion(player, player), damage);
            }

            // knockback — radial push away from explosion centre
            Vec3 knockDir = entity.position().subtract(center).normalize();
            double knockStrength = power * exposure * falloff * 0.08;
            entity.setDeltaMovement(entity.getDeltaMovement().add(knockDir.scale(knockStrength)));
            entity.hurtMarked = true; // force velocity sync to client
        }
    }

    /**
     * Estimate how exposed an entity is to the explosion centre by ray-tracing
     * from the centre to the entity's midpoint. 1.0 = fully exposed, 0.0 = fully
     * blocked.
     */
    private double calculateExposure(ServerLevel level, Vec3 from, Entity to) {
        Vec3 toMid = to.position().add(0.0, to.getBbHeight() * 0.5, 0.0);
        Vec3 dir = toMid.subtract(from);
        double totalDist = dir.length();
        if (totalDist < 0.01) return 1.0;

        ClipContext ctx = new ClipContext(from, toMid,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty());
        BlockHitResult hit = level.clip(ctx);

        if (hit.getType() == HitResult.Type.BLOCK) {
            double hitDist = hit.getLocation().distanceTo(from);
            return Math.max(0.0, 1.0 - (hitDist / totalDist));
        }
        return 1.0;
    }

    /**
     * Spawn a multi-layer particle effect visible to all players within 64 blocks.
     * Uses batched sends with spread to minimise network packets
     * (~7 calls instead of ~2,171 per explosion).
     */
    private void spawnExplosionParticles(ServerLevel level, Vec3 pos, double radius) {
        // ① Explosion emitters (large fireball / flash)
        sendParticleToNearby(level, ParticleTypes.EXPLOSION_EMITTER,
                pos.x, pos.y + 1.0, pos.z,
                8, radius * 0.25, radius * 0.25, radius * 0.25, 0.0);

        // ② Shockwave — 3 batched rings (count + spread = expanding shell approximation)
        sendParticleToNearby(level, ParticleTypes.EXPLOSION,
                pos.x, pos.y, pos.z,
                (int) (radius * 8), radius * 0.25, radius * 0.25, radius * 0.25, 0.05);

        sendParticleToNearby(level, ParticleTypes.EXPLOSION,
                pos.x, pos.y, pos.z,
                (int) (radius * 12), radius * 0.5, radius * 0.5, radius * 0.5, 0.05);

        sendParticleToNearby(level, ParticleTypes.EXPLOSION,
                pos.x, pos.y, pos.z,
                (int) (radius * 15), radius * 0.75, radius * 0.75, radius * 0.75, 0.05);

        // ③ Rising smoke — batched
        sendParticleToNearby(level, ParticleTypes.CAMPFIRE_COSY_SMOKE,
                pos.x, pos.y, pos.z,
                30, radius * 0.5, radius * 0.3, radius * 0.5, 0.03);
    }

    /** Send a particle to every player within 64 blocks of the target position. */
    private void sendParticleToNearby(ServerLevel level, ParticleOptions particle,
                                       double x, double y, double z,
                                       int count, double dx, double dy, double dz, double speed) {
        double rangeSq = 64.0 * 64.0;
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(x, y, z) < rangeSq) {
                level.sendParticles(p, particle, true, true, x, y, z, count, dx, dy, dz, speed);
            }
        }
    }

    private double calculateExplosionPower(double speed) {
        double noBoostSpeed = ShockConfig.noBoostMaxSpeed();
        double fireworkSpeed = Math.max(ShockConfig.fireworkSpeed(), noBoostSpeed + 0.01);
        double riptideSpeed = Math.max(ShockConfig.riptideSpeed(), fireworkSpeed + 0.01);
        double fireworkPower = ShockConfig.fireworkExplosionPower();
        double riptidePower = Math.max(ShockConfig.riptideExplosionPower(), fireworkPower);

        if (speed <= fireworkSpeed) {
            return interpolate(speed, noBoostSpeed, fireworkSpeed, 0.0, fireworkPower);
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
