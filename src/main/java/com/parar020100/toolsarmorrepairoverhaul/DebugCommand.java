package com.parar020100.toolsarmorrepairoverhaul;

import net.kyori.adventure.text.Component;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.util.StringUtil;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Plugin utilities:
 * <ul>
 *   <li>{@code /tools_armor_repair_overhaul reload} — re-read config.yml and re-stamp online items;</li>
 *   <li>{@code /tools_armor_repair_overhaul debug_break} — damage every damageable hotbar item down to
 *       exactly 1 durability. The max durability is read per item at run time (component-aware),
 *       so the tool overhaul's custom maxima are respected.</li>
 * </ul>
 */
public final class DebugCommand implements CommandExecutor, TabCompleter {

    private static final List<String> SUBCOMMANDS = List.of("reload", "debug_break");

    private final ToolsArmorRepairOverhaulPlugin plugin;

    public DebugCommand(ToolsArmorRepairOverhaulPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return StringUtil.copyPartialMatches(args[0], SUBCOMMANDS, new ArrayList<>());
        }
        return Collections.emptyList();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
            plugin.load();
            sender.sendMessage(Component.text("ToolsArmorRepairOverhaul: config reloaded."));
            return true;
        }
        if (args.length == 1 && args[0].equalsIgnoreCase("debug_break")) {
            return debugBreak(sender);
        }
        sender.sendMessage(Component.text("Usage: /" + label + " <reload|debug_break>"));
        return true;
    }

    private boolean debugBreak(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text("Only a player can run this command."));
            return true;
        }
        PlayerInventory inv = player.getInventory();
        int affected = 0;
        for (int slot = 0; slot <= 8; slot++) { // hotbar slots
            ItemStack item = inv.getItem(slot);
            if (item == null || item.getType().isAir()) {
                continue;
            }
            ItemMeta meta = item.getItemMeta();
            if (!(meta instanceof Damageable dmg)) {
                continue;
            }
            int max = dmg.hasMaxDamage() ? dmg.getMaxDamage() : item.getType().getMaxDurability();
            if (max <= 1) {
                continue; // no room to leave 1 durability
            }
            dmg.setDamage(max - 1); // exactly 1 durability point remaining
            item.setItemMeta(meta);
            inv.setItem(slot, item);
            affected++;
        }
        player.updateInventory();
        sender.sendMessage(Component.text("debug_break: set " + affected + " hotbar item(s) to 1 durability."));
        return true;
    }
}
