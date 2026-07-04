package com.parar020100.toolsarmorrepairoverhaul;

import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * ToolsArmorRepairOverhaul: cheap sustainable material repair + flat-cost renaming in
 * the anvil (Part A), plus a config-driven Tool Overhaul that rewrites vanilla tool
 * durability, mining speed and mining rules via item components (Part B).
 *
 * <p>All tunables live in {@code config.yml}; {@code /tools_armor_repair_overhaul reload}
 * re-reads them and re-stamps online players' items.</p>
 */
public final class ToolsArmorRepairOverhaulPlugin extends JavaPlugin {

    private PluginConfig config;
    private ToolOverhaul overhaul;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        load();

        var pm = getServer().getPluginManager();
        pm.registerEvents(new AnvilRepairListener(this), this);
        pm.registerEvents(new ToolStampListener(this), this);
        pm.registerEvents(new MiningRuleListener(this), this);

        var cmd = getCommand("tools_armor_repair_overhaul");
        if (cmd != null) {
            var handler = new DebugCommand(this);
            cmd.setExecutor(handler);
            cmd.setTabCompleter(handler);
        }

        // Lightweight catch-all: re-stamp carried items every 3s. Already-stamped
        // items return immediately, so this is far cheaper than the old per-tick datapack.
        getServer().getScheduler().runTaskTimer(this, () -> {
            for (Player p : getServer().getOnlinePlayers()) {
                overhaul.sweep(p);
            }
        }, 100L, 60L);

        getLogger().info("ToolsArmorRepairOverhaul enabled: config-driven material repair, flat renaming, and tool overhaul.");
    }

    /** (Re)load config.yml and re-stamp online players' items immediately. */
    public void load() {
        reloadConfig();
        this.config = new PluginConfig(getConfig(), getLogger());
        this.overhaul = new ToolOverhaul(this, this.config);
        for (Player p : getServer().getOnlinePlayers()) {
            overhaul.sweep(p);
        }
    }

    public PluginConfig config() {
        return config;
    }

    public ToolOverhaul overhaul() {
        return overhaul;
    }
}
