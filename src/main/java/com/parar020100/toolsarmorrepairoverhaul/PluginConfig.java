package com.parar020100.toolsarmorrepairoverhaul;

import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

/**
 * Typed, immutable view over {@code config.yml}. Rebuilt on every reload.
 *
 * <p>Part A (repair) values are read live at anvil time. Part B (tool overhaul)
 * values are hashed once into {@link #toolHash()} so items can be re-stamped
 * automatically whenever any tool-affecting value changes.</p>
 */
final class PluginConfig {

    /** One mining rule: on {@link #blocks} the listed {@link #tiers} get {@link #speed} and, if
     * {@link #disableDrops}, no drops. {@code speed < 0} means "do not override the tier speed". */
    record MiningRule(List<String> tiers, float speed, boolean disableDrops, List<Material> blocks) {
    }

    private final FileConfiguration cfg;
    private final List<MiningRule> miningRules;
    private final int toolHash;

    PluginConfig(FileConfiguration cfg, Logger log) {
        this.cfg = cfg;
        this.miningRules = parseMiningRules(log);
        this.toolHash = computeToolHash();
    }

    // ---- Part A: repair ---------------------------------------------------

    int renameCost() {
        return cfg.getInt("repair.rename-cost", 1);
    }

    /** Repair percent for a {@code repair.percent} key, or -1 if missing/disabled. */
    int repairPercent(String key) {
        return cfg.getInt("repair.percent." + key, -1);
    }

    // ---- Part B: tool overhaul -------------------------------------------

    /** Max durability override for a tier, or -1 to keep vanilla. */
    int durability(String tier) {
        return cfg.getInt("tools.durability." + tier, -1);
    }

    /** Mining-speed override for a tier, or -1 to keep vanilla. */
    float miningSpeed(String tier) {
        return (float) cfg.getDouble("tools.mining-speed." + tier, -1);
    }

    List<MiningRule> miningRules() {
        return miningRules;
    }

    /** Stamp value written into each managed item; changes when any tool value above changes. */
    int toolHash() {
        return toolHash;
    }

    // ---- parsing ----------------------------------------------------------

    private List<MiningRule> parseMiningRules(Logger log) {
        List<MiningRule> out = new ArrayList<>();
        for (Map<?, ?> m : cfg.getMapList("tools.mining-rules")) {
            List<String> tiers = new ArrayList<>();
            if (m.get("tiers") instanceof List<?> tl) {
                for (Object x : tl) {
                    tiers.add(String.valueOf(x));
                }
            }
            float speed = m.get("mining-speed") instanceof Number n ? n.floatValue() : -1f;
            boolean disableDrops = Boolean.TRUE.equals(m.get("disable-drops"));
            List<Material> blocks = new ArrayList<>();
            if (m.get("blocks") instanceof List<?> bl) {
                for (Object x : bl) {
                    Material mat = Material.matchMaterial(String.valueOf(x));
                    if (mat != null) {
                        blocks.add(mat);
                    } else {
                        log.warning("mining-rules: unknown block '" + x + "' ignored");
                    }
                }
            }
            if (!tiers.isEmpty() && !blocks.isEmpty()) {
                out.add(new MiningRule(List.copyOf(tiers), speed, disableDrops, List.copyOf(blocks)));
            }
        }
        return List.copyOf(out);
    }

    private int computeToolHash() {
        StringBuilder sb = new StringBuilder();
        for (String tier : Tiers.ALL) {
            sb.append(tier).append('=').append(durability(tier)).append('/').append(miningSpeed(tier)).append(';');
        }
        for (MiningRule r : miningRules) {
            sb.append('[').append(r.tiers()).append(r.speed()).append(r.disableDrops()).append(r.blocks()).append(']');
        }
        return sb.toString().hashCode();
    }
}
