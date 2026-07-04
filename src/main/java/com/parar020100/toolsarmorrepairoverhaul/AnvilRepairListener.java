package com.parar020100.toolsarmorrepairoverhaul;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.inventory.AnvilInventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.Repairable;
import org.bukkit.inventory.view.AnvilView;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Material repair and renaming in the anvil, per README.md:
 * <ul>
 *   <li>Material repair costs a flat (1 + enchant count) XP levels;</li>
 *   <li>renaming any item costs a flat 1 level;</li>
 *   <li>neither raises the item's prior-work penalty (RepairCost frozen = input),
 *       so enchant costs are never affected;</li>
 *   <li>per-material repair amounts are custom (elytra 50%, tools 50%/75%, armor
 *       40%/60%, shield 25%, mace 40%), computed from the item's runtime max
 *       durability (component-aware) so a durability datapack is respected.</li>
 * </ul>
 * The plugin fully controls the transaction (result, consumption, XP) because the
 * custom repair amounts differ from vanilla's.
 */
public final class AnvilRepairListener implements Listener {

    private final ToolsArmorRepairOverhaulPlugin plugin;
    private final Map<UUID, RepairPlan> plans = new HashMap<>();

    public AnvilRepairListener(ToolsArmorRepairOverhaulPlugin plugin) {
        this.plugin = plugin;
    }

    private record RepairPlan(ItemStack result, int cost, int unitsConsumed, boolean rename) {
    }

    private record RepairSpec(double fraction, Predicate<Material> matcher) {
    }

    // ---- preview ----------------------------------------------------------

    @EventHandler
    public void onPrepare(PrepareAnvilEvent event) {
        AnvilView view = event.getView();
        if (!(view.getPlayer() instanceof Player player)) {
            return;
        }
        UUID id = player.getUniqueId();
        ItemStack left = view.getItem(0);
        ItemStack right = view.getItem(1);
        if (left == null || !(left.getItemMeta() instanceof Damageable)) {
            plans.remove(id);
            return;
        }
        ItemMeta leftMeta = left.getItemMeta();

        // Material repair: right slot is the item's repair material.
        if (right != null && right.getType() != Material.AIR) {
            RepairSpec spec = spec(left);
            if (spec != null && spec.matcher().test(right.getType())) {
                RepairPlan plan = buildRepairPlan(left, leftMeta, right, spec);
                if (plan != null) {
                    plans.put(id, plan);
                    event.setResult(plan.result());
                    view.setRepairCost(plan.cost());
                    resync(player);
                    return;
                }
            }
            plans.remove(id); // right present but not our material -> vanilla
            return;
        }

        // Rename only: right slot empty and the name changed.
        String current = plainName(left);
        String wanted = view.getRenameText() == null ? "" : view.getRenameText();
        if (!wanted.equals(current == null ? "" : current)) {
            RepairPlan plan = buildRenamePlan(left, leftMeta, wanted);
            plans.put(id, plan);
            event.setResult(plan.result());
            view.setRepairCost(plan.cost());
            resync(player);
            return;
        }

        plans.remove(id);
    }

    /**
     * Push the server-side result slot to the client one tick later.
     *
     * <p>Vanilla computes and sends its own anvil result before {@link PrepareAnvilEvent}
     * fires; our {@link PrepareAnvilEvent#setResult overridden result} does not reliably
     * reach the client on its own, so the player keeps seeing vanilla's preview (e.g. a
     * partial repair) while a click actually applies our plan (e.g. a full repair). A
     * next-tick {@link Player#updateInventory()} resends the real result slot so the
     * preview matches what is taken.</p>
     */
    private void resync(Player player) {
        plugin.getServer().getScheduler().runTask(plugin, player::updateInventory);
    }

    // ---- take -------------------------------------------------------------

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (event.getView().getTopInventory().getType() != InventoryType.ANVIL) {
            return;
        }
        if (event.getRawSlot() != 2) {
            return; // only the result slot
        }
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        RepairPlan plan = plans.get(player.getUniqueId());
        if (plan == null) {
            return; // not our operation; let vanilla handle
        }

        event.setCancelled(true);
        ClickType click = event.getClick();
        boolean shift = click.isShiftClick();
        if (!(click == ClickType.LEFT || click == ClickType.RIGHT || shift)) {
            return; // ignore unusual take methods (safe)
        }

        boolean creative = player.getGameMode() == GameMode.CREATIVE;
        if (!creative && player.getLevel() < plan.cost()) {
            return; // cannot afford
        }

        ItemStack result = plan.result().clone();
        if (shift) {
            if (!player.getInventory().addItem(result).isEmpty()) {
                return; // no room, abort without consuming
            }
        } else {
            ItemStack cursor = player.getItemOnCursor();
            if (cursor == null || cursor.getType() == Material.AIR) {
                player.setItemOnCursor(result);
            } else if (cursor.isSimilar(result) && cursor.getAmount() < cursor.getMaxStackSize()) {
                cursor.setAmount(cursor.getAmount() + 1);
                player.setItemOnCursor(cursor);
            } else {
                return; // cannot place onto cursor
            }
        }

        AnvilInventory anvil = (AnvilInventory) event.getView().getTopInventory();
        anvil.setItem(0, null); // input tool consumed
        if (plan.unitsConsumed() > 0) {
            ItemStack right = anvil.getItem(1);
            if (right != null) {
                int remaining = right.getAmount() - plan.unitsConsumed();
                if (remaining <= 0) {
                    anvil.setItem(1, null);
                } else {
                    right.setAmount(remaining);
                    anvil.setItem(1, right);
                }
            }
        }
        anvil.setItem(2, null);
        if (!creative) {
            player.setLevel(player.getLevel() - plan.cost());
        }
        plans.remove(player.getUniqueId());
        player.updateInventory();
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        plans.remove(event.getPlayer().getUniqueId());
    }

    // ---- planning ---------------------------------------------------------

    private RepairPlan buildRepairPlan(ItemStack left, ItemMeta leftMeta, ItemStack right, RepairSpec spec) {
        Damageable dmgMeta = (Damageable) leftMeta;
        int damage = dmgMeta.getDamage();
        if (damage <= 0) {
            return null; // nothing to repair
        }
        int maxDur = dmgMeta.hasMaxDamage() ? dmgMeta.getMaxDamage() : left.getType().getMaxDurability();
        if (maxDur <= 0) {
            return null;
        }
        int perUnit = Math.max(1, (int) Math.round(maxDur * spec.fraction()));
        int unitsNeeded = (int) Math.ceil((double) damage / perUnit);
        int unitsConsumed = Math.min(unitsNeeded, right.getAmount());
        // Clamp to [0, maxDur]: a datapack can lower an item's max durability below its
        // current damage (over-damaged item), and setDamage() rejects damage > maxDamage.
        int newDamage = Math.min(maxDur, Math.max(0, damage - perUnit * unitsConsumed));

        int cost = 1 + leftMeta.getEnchants().size();
        int frozenRepairCost = (leftMeta instanceof Repairable r) ? r.getRepairCost() : 0;

        ItemStack result = left.clone();
        result.setAmount(1);
        ItemMeta rMeta = result.getItemMeta();
        ((Damageable) rMeta).setDamage(newDamage);
        if (rMeta instanceof Repairable rep) {
            rep.setRepairCost(frozenRepairCost);
        }
        result.setItemMeta(rMeta);
        return new RepairPlan(result, cost, unitsConsumed, false);
    }

    private RepairPlan buildRenamePlan(ItemStack left, ItemMeta leftMeta, String wanted) {
        int frozenRepairCost = (leftMeta instanceof Repairable r) ? r.getRepairCost() : 0;
        ItemStack result = left.clone();
        ItemMeta rMeta = result.getItemMeta();
        if (wanted.isEmpty()) {
            rMeta.displayName(null);
        } else {
            rMeta.displayName(Component.text(wanted));
        }
        if (rMeta instanceof Repairable rep) {
            rep.setRepairCost(frozenRepairCost);
        }
        result.setItemMeta(rMeta);
        return new RepairPlan(result, plugin.config().renameCost(), 0, true);
    }

    // ---- classification ---------------------------------------------------

    private RepairSpec spec(ItemStack left) {
        Material t = left.getType();
        if (t == Material.ELYTRA) {
            return fromConfig("elytra", m -> m == Material.PHANTOM_MEMBRANE);
        }
        if (t == Material.SHIELD) {
            return fromConfig("shield", Tag.PLANKS::isTagged);
        }
        if (t == Material.MACE) {
            return fromConfig("mace", m -> m == Material.BREEZE_ROD);
        }
        if (t == Material.TURTLE_HELMET) {
            return fromConfig("turtle_helmet", m -> m == Material.TURTLE_SCUTE);
        }
        String n = t.name();
        if (isTool(n)) {
            String tier = toolTierKey(n);
            return tier == null ? null : fromConfig(tier + "_tools", m -> toolMaterialMatches(n, m));
        }
        if (isArmor(n)) {
            String material = armorMaterialKey(n);
            String piece = armorPieceKey(n);
            if (material == null || piece == null) {
                return null;
            }
            return fromConfig(material + "_" + piece, m -> armorMaterialMatches(n, m));
        }
        return null;
    }

    /** Build a spec from a {@code repair.percent} key, or null if the entry is missing/disabled (-1). */
    private RepairSpec fromConfig(String key, Predicate<Material> matcher) {
        int percent = plugin.config().repairPercent(key);
        return percent < 0 ? null : new RepairSpec(percent / 100.0, matcher);
    }

    private static String toolTierKey(String n) {
        if (n.startsWith("WOODEN_")) return "wooden";
        if (n.startsWith("STONE_")) return "stone";
        if (n.startsWith("COPPER_")) return "copper";
        if (n.startsWith("GOLDEN_")) return "gold";
        if (n.startsWith("IRON_")) return "iron";
        if (n.startsWith("DIAMOND_")) return "diamond";
        if (n.startsWith("NETHERITE_")) return "netherite";
        return null;
    }

    private static String armorMaterialKey(String n) {
        if (n.startsWith("LEATHER_")) return "leather";
        if (n.startsWith("COPPER_")) return "copper";
        if (n.startsWith("GOLDEN_")) return "gold";
        if (n.startsWith("IRON_")) return "iron";
        if (n.startsWith("DIAMOND_")) return "diamond";
        if (n.startsWith("NETHERITE_")) return "netherite";
        return null; // chainmail and others have no repair material
    }

    private static String armorPieceKey(String n) {
        if (n.endsWith("_HELMET")) return "helmets";
        if (n.endsWith("_CHESTPLATE")) return "chestplates";
        if (n.endsWith("_LEGGINGS")) return "leggings";
        if (n.endsWith("_BOOTS")) return "boots";
        return null;
    }

    private static boolean isTool(String n) {
        return n.endsWith("_PICKAXE") || n.endsWith("_AXE") || n.endsWith("_SHOVEL")
                || n.endsWith("_HOE") || n.endsWith("_SWORD");
    }

    private static boolean isArmor(String n) {
        return n.endsWith("_HELMET") || n.endsWith("_CHESTPLATE")
                || n.endsWith("_LEGGINGS") || n.endsWith("_BOOTS");
    }

    private static boolean toolMaterialMatches(String n, Material m) {
        if (n.startsWith("WOODEN_")) return Tag.PLANKS.isTagged(m);
        if (n.startsWith("STONE_")) return m == Material.COBBLESTONE || m == Material.BLACKSTONE || m == Material.COBBLED_DEEPSLATE;
        if (n.startsWith("COPPER_")) return m == Material.COPPER_INGOT;
        if (n.startsWith("GOLDEN_")) return m == Material.GOLD_INGOT;
        if (n.startsWith("IRON_")) return m == Material.IRON_INGOT;
        if (n.startsWith("DIAMOND_")) return m == Material.DIAMOND;
        if (n.startsWith("NETHERITE_")) return m == Material.NETHERITE_INGOT;
        return false;
    }

    private static boolean armorMaterialMatches(String n, Material m) {
        if (n.startsWith("LEATHER_")) return m == Material.LEATHER;
        if (n.startsWith("COPPER_")) return m == Material.COPPER_INGOT;
        if (n.startsWith("GOLDEN_")) return m == Material.GOLD_INGOT;
        if (n.startsWith("IRON_")) return m == Material.IRON_INGOT;
        if (n.startsWith("DIAMOND_")) return m == Material.DIAMOND;
        if (n.startsWith("NETHERITE_")) return m == Material.NETHERITE_INGOT;
        return false; // chainmail etc. have no material repair
    }

    private static String plainName(ItemStack item) {
        ItemMeta m = item.getItemMeta();
        if (m == null || !m.hasDisplayName()) {
            return null;
        }
        Component name = m.displayName();
        return name == null ? null : PlainTextComponentSerializer.plainText().serialize(name);
    }
}
