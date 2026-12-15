package dev.cookieduels.kit;

import org.bukkit.Material;

/** Per-kit toggles, editable from /kit settings. */
public enum Rule {
    BUILD("Building", Material.BRICKS, "Place blocks, and break blocks placed this match", false),
    BREAK_ARENA("Break arena blocks", Material.DIAMOND_PICKAXE, "Break the arena's own blocks (restored after)", false),
    EXPLOSIONS("Explosion block damage", Material.TNT, "Crystals/anchors/carts/TNT destroy blocks", false),
    NATURAL_REGEN("Natural regeneration", Material.GLISTERING_MELON_SLICE, "Regen health from a full hunger bar", true),
    HUNGER("Hunger", Material.COOKED_BEEF, "Hunger bar drains", true),
    FALL_DAMAGE("Fall damage", Material.FEATHER, "Take fall damage", true),
    ITEM_DROPS("Item dropping", Material.DROPPER, "Players may drop items", false),
    BOW_BOOST("Bow boosting", Material.BOW, "Reliable self-hit bow boosting", true),
    SHIELD_STUN("Shield stuns", Material.SHIELD, "Hit within 2 ticks of breaking a shield pops them up", true);

    public final String label;
    public final Material icon;
    public final String description;
    public final boolean def;

    Rule(String label, Material icon, String description, boolean def) {
        this.label = label;
        this.icon = icon;
        this.description = description;
        this.def = def;
    }
}
