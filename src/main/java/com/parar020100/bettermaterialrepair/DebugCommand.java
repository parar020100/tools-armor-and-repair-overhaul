package com.parar020100.bettermaterialrepair;

import net.kyori.adventure.text.Component;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;

/**
 * Debug helper: {@code /better_material_repair debug_break} damages every damageable
 * item in the caller's hotbar down to exactly 1 durability point remaining. The max
 * durability is read per item at run time (component-aware), so a datapack changing an
 * item's max durability is respected and different items can have different maxima.
 */
public final class DebugCommand implements CommandExecutor {

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length != 1 || !args[0].equalsIgnoreCase("debug_break")) {
            sender.sendMessage(Component.text("Usage: /" + label + " debug_break"));
            return true;
        }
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
