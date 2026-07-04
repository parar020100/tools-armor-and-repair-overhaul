package com.parar020100.toolsarmorrepairoverhaul;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;

/**
 * Event-driven entry points that stamp items as soon as they reach a player, so
 * the {@link ToolOverhaul} components appear instantly rather than only on the
 * periodic sweep. All of these are cheap: {@link ToolOverhaul#apply} returns
 * immediately for anything already stamped.
 */
public final class ToolStampListener implements Listener {

    private final ToolsArmorRepairOverhaulPlugin plugin;

    public ToolStampListener(ToolsArmorRepairOverhaulPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        plugin.overhaul().sweep(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        if (!(event.getEntity() instanceof Player)) {
            return;
        }
        ItemStack stack = event.getItem().getItemStack();
        if (plugin.overhaul().apply(stack)) {
            event.getItem().setItemStack(stack);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCraft(CraftItemEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        // Stamp the crafted result next tick, once it has settled into cursor/inventory.
        plugin.getServer().getScheduler().runTask(plugin, () -> plugin.overhaul().sweep(player));
    }
}
