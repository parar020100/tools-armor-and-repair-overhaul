package com.parar020100.toolsarmorrepairoverhaul;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Tag;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.components.ToolComponent;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Applies the configured tool components (durability + mining rules) to vanilla
 * tools, idempotently.
 *
 * <p>Every managed item carries a "stamp" in its {@code minecraft:custom_data}
 * (a {@link PersistentDataContainer} integer keyed by this plugin) equal to
 * {@link PluginConfig#toolHash()}. If the stamp already matches, the item is
 * skipped — so applying on any event is cheap and never overwrites foreign
 * edits twice. When the config changes the hash changes, and every item is
 * re-stamped once on next contact.</p>
 *
 * <p>Durability is written via {@link Damageable#setMaxDamage}. Mining speed and
 * the per-block rules are written as a fully rebuilt {@link ToolComponent}, so
 * the result is deterministic (no rule accumulation across re-stamps). Vanilla
 * tier gating is preserved by re-adding the {@code incorrect_for_<tier>_tool}
 * rule; the profile speed is re-added for the tool's {@code mineable/<class>} tag.
 * Custom mining rules are prepended so they take precedence. Swords get durability
 * only (they carry no mining profile).</p>
 */
final class ToolOverhaul {

    private final PluginConfig config;
    private final NamespacedKey stampKey;
    private final Map<String, Tag<Material>> tagCache = new HashMap<>();

    ToolOverhaul(JavaPlugin plugin, PluginConfig config) {
        this.config = config;
        this.stampKey = new NamespacedKey(plugin, "tool_stamp");
    }

    /** Stamp every item a player carries (main inventory, armor, offhand). */
    void sweep(Player player) {
        PlayerInventory inv = player.getInventory();
        ItemStack[] contents = inv.getContents();
        for (int i = 0; i < contents.length; i++) {
            if (apply(contents[i])) {
                inv.setItem(i, contents[i]);
            }
        }
    }

    /**
     * Apply the configured components to a single item if it is a managed tool and
     * not already stamped with the current hash. Mutates {@code item} in place.
     *
     * @return true if the item was (re)stamped, false if untouched
     */
    boolean apply(ItemStack item) {
        if (item == null || item.getType().isAir()) {
            return false;
        }
        Material mat = item.getType();
        String tier = Tiers.tier(mat);
        String klass = Tiers.toolClass(mat);
        if (tier == null || klass == null) {
            return false; // not a managed tool/weapon
        }
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return false;
        }
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        Integer stamp = pdc.get(stampKey, PersistentDataType.INTEGER);
        if (stamp != null && stamp == config.toolHash()) {
            return false; // already current
        }

        applyDurability(meta, mat, tier, stamp != null);
        applyTool(meta, tier, klass, stamp != null);

        pdc.set(stampKey, PersistentDataType.INTEGER, config.toolHash());
        item.setItemMeta(meta);
        return true;
    }

    private void applyDurability(ItemMeta meta, Material mat, String tier, boolean wasStamped) {
        if (!(meta instanceof Damageable dmg)) {
            return;
        }
        int dur = config.durability(tier);
        if (dur <= 0) {
            if (wasStamped) {
                dmg.setMaxDamage(null); // config no longer overrides -> revert to vanilla
            }
            return;
        }

        // Current max the item's wear is measured against: our previously applied max on a
        // re-stamp, or the vanilla type max on a first stamp.
        int oldMax = dmg.hasMaxDamage() ? dmg.getMaxDamage() : mat.getMaxDurability();
        int oldDamage = dmg.getDamage();
        dmg.setMaxDamage(dur);

        int newDamage;
        if (oldMax > 0 && dur < oldMax) {
            // Max durability decreased: scale wear so the durability percentage is kept
            // (a half-worn tool stays half-worn instead of clamping to fully broken).
            newDamage = (int) Math.round((double) oldDamage * dur / oldMax);
            if (oldDamage < oldMax) {
                newDamage = Math.min(newDamage, dur - 1); // a still-working tool stays working
            }
        } else {
            // Max durability increased (or unchanged): keep the remaining durability
            // (max - damage) numerically, so a tool never gains free durability.
            int remaining = oldMax - oldDamage;
            newDamage = dur - remaining;
        }
        dmg.setDamage(Math.max(0, Math.min(dur, newDamage)));
    }

    private void applyTool(ItemMeta meta, String tier, String klass, boolean wasStamped) {
        List<PluginConfig.MiningRule> applicable = new ArrayList<>();
        for (PluginConfig.MiningRule r : config.miningRules()) {
            if (r.tiers().contains(tier)) {
                applicable.add(r);
            }
        }
        float tierSpeed = config.miningSpeed(tier);
        boolean isMiningTool = Tiers.isMiningTool(klass);
        boolean needTool = isMiningTool && (tierSpeed >= 0 || !applicable.isEmpty());

        if (!needTool) {
            if (wasStamped) {
                meta.setTool(null); // config no longer overrides -> revert to vanilla
            }
            return;
        }

        ToolComponent tool = meta.getTool();
        tool.setDefaultMiningSpeed(1.0f);
        tool.setDamagePerBlock(1);
        tool.setRules(new ArrayList<>());

        // 1) custom rules first (highest priority): speed and/or no-drops on their blocks.
        for (PluginConfig.MiningRule r : applicable) {
            Float speed = r.speed() >= 0 ? r.speed() : null;
            Boolean correctForDrops = r.disableDrops() ? Boolean.FALSE : null;
            tool.addRule(r.blocks(), speed, correctForDrops);
        }
        // 2) vanilla tier gating: blocks above this tier stay non-harvestable.
        Tag<Material> incorrect = tag("incorrect_for_" + Tiers.incorrectToolName(tier) + "_tool");
        if (incorrect != null) {
            tool.addRule(incorrect, null, false);
        }
        // 3) profile speed for this tool class (configured, or vanilla if left at -1).
        Tag<Material> mineable = tag("mineable/" + klass);
        if (mineable != null) {
            float speed = tierSpeed >= 0 ? tierSpeed : Tiers.vanillaMiningSpeed(tier);
            tool.addRule(mineable, speed, true);
        }
        meta.setTool(tool);
    }

    private Tag<Material> tag(String path) {
        return tagCache.computeIfAbsent(path,
                p -> Bukkit.getTag(Tag.REGISTRY_BLOCKS, NamespacedKey.minecraft(p), Material.class));
    }
}
