package com.parar020100.bettermaterialrepair;

import org.bukkit.plugin.java.JavaPlugin;

public final class BetterMaterialRepairPlugin extends JavaPlugin {

    @Override
    public void onEnable() {
        getServer().getPluginManager().registerEvents(new AnvilRepairListener(this), this);
        var cmd = getCommand("better_material_repair");
        if (cmd != null) {
            cmd.setExecutor(new DebugCommand());
        }
        getLogger().info("BetterMaterialRepair enabled: material repair costs (1 + enchant count), rename costs 1, no work penalty.");
    }
}
