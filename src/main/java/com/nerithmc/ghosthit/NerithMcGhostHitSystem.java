package com.nerithmc.ghosthit;

import org.bukkit.plugin.java.JavaPlugin;

public final class NerithMcGhostHitSystem extends JavaPlugin {

    public static final String PREFIX = "§8[§bGhostHit§8] §r";

    private GhostHitMonitor monitor;
    private GhostHitHandler handler;

    private boolean systemEnabled;
    private double damage;
    private double meleeReach;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        loadSettings();

        monitor = new GhostHitMonitor(this);
        handler = new GhostHitHandler(this, monitor);
        monitor.setHandler(handler);

        getServer().getPluginManager().registerEvents(monitor, this);
        getServer().getPluginManager().registerEvents(new LeftClickListener(this, handler), this);

        GhostHitCommand command = new GhostHitCommand(this, monitor);
        getCommand("ghosthit").setExecutor(command);
        getCommand("ghosthit").setTabCompleter(command);

        monitor.startCleanupTask();
        getLogger().info("NerithMcGhostHitSystem enabled.");
    }

    private void loadSettings() {
        reloadConfig();
        systemEnabled = getConfig().getBoolean("enabled", true);
        damage = clamp(getConfig().getDouble("damage", 2.0), 0.0, 1000.0);
        meleeReach = clamp(getConfig().getDouble("melee-reach", 4.0), 1.0, 16.0);
    }

    private void saveSettings() {
        getConfig().set("enabled", systemEnabled);
        getConfig().set("damage", damage);
        saveConfig();
    }

    public boolean isSystemEnabled() {
        return systemEnabled;
    }

    public void setSystemEnabled(boolean value) {
        systemEnabled = value;
        saveSettings();
    }

    public double getDamage() {
        return damage;
    }

    public void setDamage(double value) {
        damage = value;
        saveSettings();
    }

    public double getMeleeReach() {
        return meleeReach;
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
