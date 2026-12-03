package com.nerithmc.ghosthit;

import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerAnimationType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

/**
 * Handles left clicks (arm swings). Locks the target at the moment of the click
 * using the attacker's aim, so the hit still lands even if the target moves afterwards.
 */
public final class LeftClickListener implements Listener {

    private static final float MIN_ATTACK_COOLDOWN = 0.9f;

    private final NerithMcGhostHitSystem plugin;
    private final GhostHitHandler handler;

    public LeftClickListener(NerithMcGhostHitSystem plugin, GhostHitHandler handler) {
        this.plugin = plugin;
        this.handler = handler;
    }

    @EventHandler
    public void onLeftClick(PlayerAnimationEvent event) {
        if (!plugin.isSystemEnabled()) return;
        if (event.getAnimationType() != PlayerAnimationType.ARM_SWING) return;

        Player attacker = event.getPlayer();
        if (attacker.getGameMode() == GameMode.SPECTATOR) return;

        // Only full-charge attacks count
        if (attacker.getAttackCooldown() < MIN_ATTACK_COOLDOWN) return;

        RayTraceResult hit = traceTarget(attacker, plugin.getMeleeReach());
        if (hit == null || !(hit.getHitEntity() instanceof Player victim)) return;
        if (victim.getGameMode() == GameMode.SPECTATOR) return;

        handler.submit(attacker, victim, "Melee");
    }

    private RayTraceResult traceTarget(Player attacker, double range) {
        Location eye = attacker.getEyeLocation();
        Vector direction = eye.getDirection();

        RayTraceResult entityHit = attacker.getWorld().rayTraceEntities(
                eye, direction, range, 0.35,
                entity -> entity instanceof Player && !entity.equals(attacker)
        );
        if (entityHit == null) return null;

        // A solid block between the two players blocks the hit
        RayTraceResult blockHit = attacker.getWorld().rayTraceBlocks(
                eye, direction, range, FluidCollisionMode.NEVER, true
        );
        if (blockHit != null) {
            double blockDistance = blockHit.getHitPosition().distanceSquared(eye.toVector());
            double entityDistance = entityHit.getHitPosition().distanceSquared(eye.toVector());
            if (blockDistance < entityDistance) return null;
        }

        return entityHit;
    }
}
