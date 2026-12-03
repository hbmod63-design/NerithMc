package com.nerithmc.ghosthit;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.Locale;

/**
 * Processes ghost hits. Waits briefly so the normal damage event can fire first,
 * then applies the configured damage only if the monitor did not see a confirmed hit.
 */
public final class GhostHitHandler {

    private static final long VERIFY_DELAY_TICKS = 2L;

    private final NerithMcGhostHitSystem plugin;
    private final GhostHitMonitor monitor;

    public GhostHitHandler(NerithMcGhostHitSystem plugin, GhostHitMonitor monitor) {
        this.plugin = plugin;
        this.monitor = monitor;
    }

    public void submit(Player attacker, Player victim, String source) {
        if (!plugin.isSystemEnabled()) return;

        int startTick = Bukkit.getCurrentTick();
        plugin.getServer().getScheduler().runTaskLater(plugin,
                () -> verifyAndApply(attacker, victim, source, startTick),
                VERIFY_DELAY_TICKS);
    }

    private void verifyAndApply(Player attacker, Player victim, String source, int startTick) {
        if (!plugin.isSystemEnabled()) return;
        if (!attacker.isOnline() || !victim.isOnline() || victim.isDead()) return;

        // Normal damage was already registered for this attack, nothing to do
        if (monitor.wasConfirmed(attacker, victim, startTick - 1)) return;

        apply(attacker, victim, source);
    }

    private void apply(Player attacker, Player victim, String source) {
        double amount = plugin.getDamage();

        monitor.runInternalDamage(() -> {
            victim.setNoDamageTicks(0);
            victim.damage(amount, attacker);
        });

        monitor.recordGhostHit();

        String message = NerithMcGhostHitSystem.PREFIX
                + "§6[GhostHit] §fProcessed a " + source.toLowerCase(Locale.ROOT) + " hit: §a"
                + attacker.getName() + " §f-> §c" + victim.getName()
                + " §7(" + String.format(Locale.US, "%.1f", amount) + " HP)";

        for (Player online : Bukkit.getOnlinePlayers()) {
            if (online.isOp()) {
                online.sendMessage(message);
            }
        }
    }
}
