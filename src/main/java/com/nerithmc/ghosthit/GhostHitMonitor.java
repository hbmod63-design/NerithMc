package com.nerithmc.ghosthit;

import org.bukkit.Bukkit;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.ProjectileHitEvent;

import java.util.HashMap;
import java.util.Map;

/**
 * Monitors every damage the server registers normally between players
 * and every arrow impact. Used by the handler to decide whether a hit was ghosted.
 */
public final class GhostHitMonitor implements Listener {

    private static final int RETENTION_TICKS = 200;

    private final NerithMcGhostHitSystem plugin;
    private final Map<String, Integer> confirmedHits = new HashMap<>();

    private GhostHitHandler handler;
    private boolean internalDamage = false;
    private int totalGhostHits = 0;

    public GhostHitMonitor(NerithMcGhostHitSystem plugin) {
        this.plugin = plugin;
    }

    public void setHandler(GhostHitHandler handler) {
        this.handler = handler;
    }

    public void startCleanupTask() {
        plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
            int now = Bukkit.getCurrentTick();
            confirmedHits.values().removeIf(tick -> now - tick > RETENTION_TICKS);
        }, RETENTION_TICKS, RETENTION_TICKS);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDamageConfirmed(EntityDamageByEntityEvent event) {
        if (internalDamage) return;
        if (!(event.getEntity() instanceof Player victim)) return;

        Player attacker = resolveAttacker(event.getDamager());
        if (attacker == null || attacker.equals(victim)) return;

        confirmedHits.put(key(attacker, victim), Bukkit.getCurrentTick());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onArrowImpact(ProjectileHitEvent event) {
        if (!(event.getEntity() instanceof AbstractArrow arrow)) return;
        if (!(arrow.getShooter() instanceof Player attacker)) return;
        if (!(event.getHitEntity() instanceof Player victim)) return;
        if (attacker.equals(victim) || handler == null) return;

        handler.submit(attacker, victim, "Bow");
    }

    public boolean wasConfirmed(Player attacker, Player victim, int sinceTick) {
        Integer tick = confirmedHits.get(key(attacker, victim));
        return tick != null && tick >= sinceTick;
    }

    public void runInternalDamage(Runnable action) {
        internalDamage = true;
        try {
            action.run();
        } finally {
            internalDamage = false;
        }
    }

    public void recordGhostHit() {
        totalGhostHits++;
    }

    public int getTotalGhostHits() {
        return totalGhostHits;
    }

    private static Player resolveAttacker(Entity damager) {
        if (damager instanceof Player p) return p;
        if (damager instanceof Projectile proj && proj.getShooter() instanceof Player p) return p;
        return null;
    }

    private static String key(Player attacker, Player victim) {
        return attacker.getUniqueId() + ">" + victim.getUniqueId();
    }
}
