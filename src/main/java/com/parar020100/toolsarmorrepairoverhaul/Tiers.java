package com.parar020100.toolsarmorrepairoverhaul;

import org.bukkit.Material;

/**
 * Small helpers that classify a vanilla item by its material tier and tool class
 * from the {@link Material} name (e.g. {@code STONE_PICKAXE} -> tier "stone",
 * class "pickaxe"). Config keys under {@code tools.*} use these tier strings.
 */
final class Tiers {

    private Tiers() {
    }

    /** All tool/armor tiers used as keys under {@code tools.durability} / {@code mining-speed}. */
    static final String[] ALL = {"wood", "stone", "copper", "gold", "iron", "diamond", "netherite"};

    /** Vanilla mining-speed multiplier per tier, used when the config leaves speed at -1. */
    static float vanillaMiningSpeed(String tier) {
        return switch (tier) {
            case "wood" -> 2.0f;
            case "stone" -> 4.0f;
            case "copper" -> 5.0f;
            case "gold" -> 12.0f;
            case "iron" -> 6.0f;
            case "diamond" -> 8.0f;
            case "netherite" -> 9.0f;
            default -> 1.0f;
        };
    }

    /** Vanilla tag name fragment for {@code incorrect_for_<x>_tool}. */
    static String incorrectToolName(String tier) {
        return tier.equals("wood") ? "wooden" : tier;
    }

    /** Tier of a tool/armor material, or {@code null} if not a known tier item. */
    static String tier(Material m) {
        String n = m.name();
        if (n.startsWith("WOODEN_")) return "wood";
        if (n.startsWith("STONE_")) return "stone";
        if (n.startsWith("COPPER_")) return "copper";
        if (n.startsWith("GOLDEN_")) return "gold";
        if (n.startsWith("IRON_")) return "iron";
        if (n.startsWith("DIAMOND_")) return "diamond";
        if (n.startsWith("NETHERITE_")) return "netherite";
        return null;
    }

    /** Tool class (pickaxe/axe/shovel/hoe/sword), or {@code null} if not a tool/weapon. */
    static String toolClass(Material m) {
        String n = m.name();
        if (n.endsWith("_PICKAXE")) return "pickaxe";
        if (n.endsWith("_AXE")) return "axe";
        if (n.endsWith("_SHOVEL")) return "shovel";
        if (n.endsWith("_HOE")) return "hoe";
        if (n.endsWith("_SWORD")) return "sword";
        return null;
    }

    /** Mining tools carry a {@code minecraft:mineable/<class>} profile; swords do not. */
    static boolean isMiningTool(String toolClass) {
        return toolClass != null && !toolClass.equals("sword");
    }
}
