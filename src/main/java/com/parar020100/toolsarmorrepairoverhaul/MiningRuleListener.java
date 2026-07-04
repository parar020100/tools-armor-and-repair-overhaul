package com.parar020100.toolsarmorrepairoverhaul;

import org.bukkit.Material;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.inventory.ItemStack;

/**
 * Server-side safety net for the {@code disable-drops} mining rules.
 *
 * <p>The drop restriction is normally delivered by the item's {@link org.bukkit.inventory.meta.components.ToolComponent}
 * ({@code correct_for_drops = false}), which also gives the client honest mining
 * feedback. This listener additionally enforces it at break time, so items that
 * somehow lack the component (creative {@code /give}, other plugins, pre-existing
 * items) still cannot harvest restricted blocks with an under-tier tool.</p>
 */
public final class MiningRuleListener implements Listener {

    private final ToolsArmorRepairOverhaulPlugin plugin;

    public MiningRuleListener(ToolsArmorRepairOverhaulPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        ItemStack held = event.getPlayer().getInventory().getItemInMainHand();
        String tier = Tiers.tier(held.getType());
        if (tier == null || Tiers.toolClass(held.getType()) == null) {
            return; // not mining with a managed tool
        }
        Material block = event.getBlock().getType();
        for (PluginConfig.MiningRule rule : plugin.config().miningRules()) {
            if (rule.disableDrops() && rule.tiers().contains(tier) && rule.blocks().contains(block)) {
                event.setDropItems(false);
                return;
            }
        }
    }
}
