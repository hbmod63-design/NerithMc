package com.nerithmc.ghosthit;

import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerAnimationType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class NerithMcGhostHitSystem extends JavaPlugin implements Listener, CommandExecutor, TabCompleter {

    private static final String PREFIX = "§8[§bNerithMcGhostHitSystem§8] §r";

    private boolean enabled;
    private double damage;
    private double meleeReach;

    // key = attacker>victim, value = tick of the last registered damage event
    private final Map<String, Integer> lastDamageTick = new HashMap<>();
    private boolean applyingGhostHit = false;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        loadSettings();

        getServer().getPluginManager().registerEvents(this, this);

        if (getCommand("ghosthit") != null) {
            getCommand("ghosthit").setExecutor(this);
            getCommand("ghosthit").setTabCompleter(this);
        }

        // Clean up old entries every 10 seconds
        getServer().getScheduler().runTaskTimer(this, () -> {
            int now = Bukkit.getCurrentTick();
            lastDamageTick.values().removeIf(tick -> now - tick > 200);
        }, 200L, 200L);

        getLogger().info("NerithMcGhostHitSystem enabled.");
    }

    private void loadSettings() {
        reloadConfig();
        enabled = getConfig().getBoolean("enabled", true);
        damage = clamp(getConfig().getDouble("damage", 2.0), 0.0, 1000.0);
        meleeReach = clamp(getConfig().getDouble("melee-reach", 4.0), 1.0, 16.0);
    }

    private void saveSettings() {
        getConfig().set("enabled", enabled);
        getConfig().set("damage", damage);
        saveConfig();
    }

    // ---------------- Commands ----------------

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            sendUsage(sender);
            return true;
        }

        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "on" -> {
                enabled = true;
                saveSettings();
                sender.sendMessage(PREFIX + "§aتم تشغيل النظام.");
            }
            case "off" -> {
                enabled = false;
                saveSettings();
                sender.sendMessage(PREFIX + "§cتم إيقاف النظام.");
            }
            case "damage" -> handleDamage(sender, args);
            case "status" -> sender.sendMessage(PREFIX + "§7الحالة: "
                    + (enabled ? "§aمفعل" : "§cمعطل")
                    + " §7| الدمج: §e" + format(damage) + " HP");
            default -> sendUsage(sender);
        }
        return true;
    }

    private void handleDamage(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(PREFIX + "§7الدمج الحالي: §e" + format(damage) + " HP §7(القلب = 2)");
            return;
        }

        double value;
        try {
            value = Double.parseDouble(args[1]);
        } catch (NumberFormatException e) {
            sender.sendMessage(PREFIX + "§cأدخل رقماً صحيحاً.");
            return;
        }

        if (!Double.isFinite(value) || value < 0 || value > 1000) {
            sender.sendMessage(PREFIX + "§cالقيمة يجب أن تكون بين 0 و 1000.");
            return;
        }

        damage = value;
        saveSettings();
        sender.sendMessage(PREFIX + "§aتم تعيين الدمج إلى §e" + format(damage) + " HP");
    }

    private void sendUsage(CommandSender sender) {
        sender.sendMessage(PREFIX + "§7الأوامر:");
        sender.sendMessage("§e/ghosthit on §7- تشغيل النظام");
        sender.sendMessage("§e/ghosthit off §7- إيقاف النظام");
        sender.sendMessage("§e/ghosthit damage <رقم> §7- تعيين الدمج (2 = قلب)");
        sender.sendMessage("§e/ghosthit status §7- عرض الحالة");
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return filter(List.of("on", "off", "damage", "status"), args[0]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("damage")) {
            return List.of("1", "2", "4", "6", "10");
        }
        return List.of();
    }

    private List<String> filter(List<String> options, String input) {
        String lower = input.toLowerCase(Locale.ROOT);
        return options.stream().filter(o -> o.startsWith(lower)).toList();
    }

    // ---------------- Hit tracking ----------------

    // Records every damage the server registers normally, so we never double-apply damage
    @EventHandler(priority = EventPriority.MONITOR)
    public void onDamageRecorded(EntityDamageByEntityEvent event) {
        if (applyingGhostHit) return;
        if (!(event.getEntity() instanceof Player victim)) return;

        Player attacker = resolveAttacker(event.getDamager());
        if (attacker == null) return;

        lastDamageTick.put(key(attacker, victim), Bukkit.getCurrentTick());
    }

    // Melee: left click / swing, locks the target at click time
    @EventHandler
    public void onArmSwing(PlayerAnimationEvent event) {
        if (!enabled) return;
        if (event.getAnimationType() != PlayerAnimationType.ARM_SWING) return;

        Player attacker = event.getPlayer();
        if (attacker.getGameMode() == GameMode.SPECTATOR) return;

        // Only count swings that are a real full-charge attack
        if (attacker.getAttackCooldown() < 0.9f) return;

        RayTraceResult hit = traceEntity(attacker, meleeReach);
        if (hit == null || !(hit.getHitEntity() instanceof Player victim)) return;
        if (victim.getGameMode() == GameMode.SPECTATOR) return;

        scheduleGhostCheck(attacker, victim, Bukkit.getCurrentTick(), "سيف");
    }

    // Bow / crossbow arrows
    @EventHandler
    public void onArrowHit(ProjectileHitEvent event) {
        if (!enabled) return;
        if (!(event.getEntity() instanceof AbstractArrow)) return;
        if (!(event.getHitEntity() instanceof Player victim)) return;

        AbstractArrow arrow = (AbstractArrow) event.getEntity();
        if (!(arrow.getShooter() instanceof Player attacker)) return;
        if (attacker.equals(victim)) return;

        scheduleGhostCheck(attacker, victim, Bukkit.getCurrentTick(), "قوس");
    }

    // ---------------- Core logic ----------------

    private void scheduleGhostCheck(Player attacker, Player victim, int startTick, String source) {
        // Wait 2 ticks so the normal damage event has a chance to fire first
        getServer().getScheduler().runTaskLater(this, () -> {
            if (!enabled) return;
            if (!attacker.isOnline() || !victim.isOnline() || victim.isDead()) return;

            Integer last = lastDamageTick.get(key(attacker, victim));
            if (last != null && last >= startTick - 1) return; // normal damage already registered

            applyGhostHit(attacker, victim, source);
        }, 2L);
    }

    private void applyGhostHit(Player attacker, Player victim, String source) {
        applyingGhostHit = true;
        try {
            victim.setNoDamageTicks(0); // bypass invulnerability frames
            victim.damage(damage, attacker);
        } finally {
            applyingGhostHit = false;
        }

        String msg = PREFIX + "§6[GhostHit] §fتم معالجة ضربة " + source + ": §a"
                + attacker.getName() + " §f← §c" + victim.getName()
                + " §7(" + format(damage) + " HP)";

        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.isOp()) {
                p.sendMessage(msg);
            }
        }
    }

    private RayTraceResult traceEntity(Player p, double range) {
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection();

        RayTraceResult entityHit = p.getWorld().rayTraceEntities(
                eye, dir, range, 0.35,
                e -> e instanceof Player && !e.equals(p)
        );
        if (entityHit == null) return null;

        // Block the hit if a solid block is between the attacker and the target
        RayTraceResult blockHit = p.getWorld().rayTraceBlocks(
                eye, dir, range, FluidCollisionMode.NEVER, true
        );
        if (blockHit != null) {
            double blockDist = blockHit.getHitPosition().distanceSquared(eye.toVector());
            double entityDist = entityHit.getHitPosition().distanceSquared(eye.toVector());
            if (blockDist < entityDist) return null;
        }

        return entityHit;
    }

    private Player resolveAttacker(org.bukkit.entity.Entity damager) {
        if (damager instanceof Player p) return p;
        if (damager instanceof Projectile proj && proj.getShooter() instanceof Player p) return p;
        return null;
    }

    private static String key(Player attacker, Player victim) {
        return attacker.getUniqueId() + ">" + victim.getUniqueId();
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private static String format(double value) {
        return String.format(Locale.US, "%.1f", value);
    }
}
