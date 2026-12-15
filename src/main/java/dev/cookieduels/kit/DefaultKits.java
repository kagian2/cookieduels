package dev.cookieduels.kit;

import dev.cookieduels.util.ItemBuilder;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionType;

import java.util.ArrayList;
import java.util.List;

import static org.bukkit.Material.*;
import static org.bukkit.enchantments.Enchantment.*;

/**
 * The out-of-the-box kits (MCTiers modes plus Cart and Diamond SMP). These are only a starting point:
 * ops edit them in-game with /kit edit and /kit settings.
 */
final class DefaultKits {
    private DefaultKits() {}

    static List<Kit> create() {
        List<Kit> out = new ArrayList<>();
        int sort = 0;
        out.add(sword(++sort));
        out.add(axe(++sort));
        out.add(mace(++sort));
        out.add(pot(++sort));
        out.add(nethPot(++sort));
        out.add(uhc(++sort));
        out.add(smp(++sort));
        out.add(crystal(++sort));
        out.add(cart(++sort));
        out.add(diamondSmp(++sort));
        return out;
    }

    // ---- helpers ----

    private static ItemStack it(Material m) { return new ItemStack(m); }

    private static ItemStack it(Material m, int n) { return new ItemStack(m, n); }

    private static ItemStack ench(Material m, Object... pairs) {
        ItemBuilder b = new ItemBuilder(m);
        for (int i = 0; i + 1 < pairs.length; i += 2) b.enchant((Enchantment) pairs[i], (Integer) pairs[i + 1]);
        return b.build();
    }

    private static ItemStack potion(Material m, PotionType t) { return new ItemBuilder(m).potion(t).build(); }

    private static ItemStack heal() { return potion(SPLASH_POTION, PotionType.STRONG_HEALING); }

    /** Sets boots..helmet (slots 36-39). */
    private static void armor(ItemStack[] c, Material helmet, Material chest, Material legs, Material boots, Object... ench) {
        c[39] = ench(helmet, ench);
        c[38] = ench(chest, ench);
        c[37] = ench(legs, ench);
        c[36] = ench(boots, ench);
    }

    private static void diamondArmor(ItemStack[] c, Object... ench) {
        armor(c, DIAMOND_HELMET, DIAMOND_CHESTPLATE, DIAMOND_LEGGINGS, DIAMOND_BOOTS, ench);
    }

    private static void netheriteArmor(ItemStack[] c, Object... ench) {
        armor(c, NETHERITE_HELMET, NETHERITE_CHESTPLATE, NETHERITE_LEGGINGS, NETHERITE_BOOTS, ench);
    }

    private static void fillEmpty(ItemStack[] c, ItemStack item) {
        for (int i = 0; i < 36; i++) if (c[i] == null) c[i] = item.clone();
    }

    private static Kit kit(String name, String display, ItemStack icon, int sort, ItemStack[] contents) {
        Kit k = new Kit(name);
        k.setDisplay(display);
        k.setIcon(icon);
        k.setContents(contents);
        k.setSort(sort);
        return k;
    }

    private static void rules(Kit k, Rule... on) {
        for (Rule r : Rule.values()) k.setRule(r, false);
        for (Rule r : on) k.setRule(r, true);
        k.setRule(Rule.BOW_BOOST, true);
        k.setRule(Rule.SHIELD_STUN, true);
    }

    // ---- kits ----

    private static Kit sword(int sort) {
        ItemStack[] c = new ItemStack[Kit.SIZE];
        c[0] = it(DIAMOND_SWORD);
        diamondArmor(c);
        Kit k = kit("Sword", "<aqua>Sword", it(DIAMOND_SWORD), sort, c);
        rules(k, Rule.NATURAL_REGEN, Rule.HUNGER, Rule.FALL_DAMAGE);
        return k;
    }

    private static Kit axe(int sort) {
        ItemStack[] c = new ItemStack[Kit.SIZE];
        c[0] = it(DIAMOND_AXE);
        c[1] = it(DIAMOND_SWORD);
        c[2] = it(CROSSBOW);
        c[3] = it(BOW);
        c[9] = it(ARROW, 6);
        c[Kit.OFFHAND] = it(SHIELD);
        diamondArmor(c);
        Kit k = kit("Axe", "<gray>Axe", it(DIAMOND_AXE), sort, c);
        rules(k, Rule.NATURAL_REGEN, Rule.HUNGER, Rule.FALL_DAMAGE);
        return k;
    }

    private static Kit mace(int sort) {
        ItemStack[] c = new ItemStack[Kit.SIZE];
        c[0] = ench(NETHERITE_SWORD, SHARPNESS, 5);
        c[1] = ench(MACE, DENSITY, 5, WIND_BURST, 1);
        c[2] = ench(MACE, BREACH, 4);
        c[3] = ench(NETHERITE_AXE, SHARPNESS, 5);
        c[4] = it(WIND_CHARGE, 64);
        c[5] = it(ENDER_PEARL, 16);
        c[6] = it(GOLDEN_APPLE, 64);
        c[7] = it(SHIELD);
        c[8] = it(TOTEM_OF_UNDYING);
        for (int i = 9; i < 15; i++) c[i] = it(TOTEM_OF_UNDYING);
        c[15] = it(WIND_CHARGE, 64);
        c[Kit.OFFHAND] = it(TOTEM_OF_UNDYING);
        netheriteArmor(c, PROTECTION, 4, UNBREAKING, 3);
        Kit k = kit("Mace", "<dark_gray>Mace", it(MACE), sort, c);
        rules(k, Rule.NATURAL_REGEN, Rule.HUNGER, Rule.FALL_DAMAGE);
        k.setCounter(it(TOTEM_OF_UNDYING));
        return k;
    }

    private static Kit pot(int sort) {
        ItemStack[] c = new ItemStack[Kit.SIZE];
        c[0] = ench(DIAMOND_SWORD, SHARPNESS, 5, FIRE_ASPECT, 2, UNBREAKING, 3);
        c[1] = it(ENDER_PEARL, 16);
        c[2] = potion(POTION, PotionType.STRONG_SWIFTNESS);
        c[3] = potion(POTION, PotionType.LONG_FIRE_RESISTANCE);
        c[8] = it(COOKED_BEEF, 64);
        c[9] = potion(POTION, PotionType.STRONG_SWIFTNESS);
        c[18] = potion(POTION, PotionType.STRONG_SWIFTNESS);
        c[27] = potion(POTION, PotionType.STRONG_SWIFTNESS);
        fillEmpty(c, heal());
        diamondArmor(c, PROTECTION, 4, UNBREAKING, 3);
        Kit k = kit("Pot", "<light_purple>Pot", heal(), sort, c);
        rules(k, Rule.NATURAL_REGEN, Rule.HUNGER, Rule.FALL_DAMAGE);
        k.setCounter(heal());
        return k;
    }

    private static Kit nethPot(int sort) {
        ItemStack[] c = new ItemStack[Kit.SIZE];
        c[0] = ench(NETHERITE_SWORD, SHARPNESS, 5, FIRE_ASPECT, 2, UNBREAKING, 3);
        c[1] = ench(NETHERITE_AXE, SHARPNESS, 5);
        c[2] = it(ENDER_PEARL, 16);
        c[3] = it(GOLDEN_APPLE, 64);
        c[4] = it(EXPERIENCE_BOTTLE, 64);
        c[5] = potion(POTION, PotionType.STRONG_STRENGTH);
        c[6] = potion(POTION, PotionType.STRONG_SWIFTNESS);
        c[7] = potion(POTION, PotionType.LONG_FIRE_RESISTANCE);
        c[8] = it(TOTEM_OF_UNDYING);
        for (int i = 9; i < 13; i++) c[i] = it(TOTEM_OF_UNDYING);
        c[13] = potion(POTION, PotionType.STRONG_STRENGTH);
        c[14] = potion(POTION, PotionType.STRONG_SWIFTNESS);
        c[15] = it(SHIELD);
        fillEmpty(c, heal());
        c[Kit.OFFHAND] = it(TOTEM_OF_UNDYING);
        netheriteArmor(c, PROTECTION, 4, UNBREAKING, 3, MENDING, 1);
        Kit k = kit("NethPot", "<dark_red>NethPot", it(NETHERITE_HELMET), sort, c);
        rules(k, Rule.NATURAL_REGEN, Rule.HUNGER, Rule.FALL_DAMAGE);
        k.setCounter(heal());
        return k;
    }

    private static Kit uhc(int sort) {
        ItemStack[] c = new ItemStack[Kit.SIZE];
        c[0] = ench(DIAMOND_SWORD, SHARPNESS, 4);
        c[1] = ench(DIAMOND_AXE, EFFICIENCY, 3);
        c[2] = ench(BOW, POWER, 3);
        c[3] = ench(CROSSBOW, PIERCING, 1);
        c[4] = it(WATER_BUCKET);
        c[5] = it(LAVA_BUCKET);
        c[6] = it(GOLDEN_APPLE, 13);
        c[7] = it(COBBLESTONE, 64);
        c[8] = it(OAK_PLANKS, 64);
        c[9] = it(ARROW, 16);
        c[10] = it(WATER_BUCKET);
        c[11] = it(LAVA_BUCKET);
        c[12] = it(COBWEB, 8);
        c[13] = ench(DIAMOND_PICKAXE, EFFICIENCY, 3);
        c[14] = it(COBBLESTONE, 64);
        c[15] = it(FISHING_ROD);
        c[Kit.OFFHAND] = it(SHIELD);
        armor(c, DIAMOND_HELMET, DIAMOND_CHESTPLATE, DIAMOND_LEGGINGS, DIAMOND_BOOTS, PROTECTION, 3);
        Kit k = kit("UHC", "<gold>UHC", it(GOLDEN_APPLE), sort, c);
        rules(k, Rule.BUILD, Rule.BREAK_ARENA, Rule.HUNGER, Rule.FALL_DAMAGE);
        k.setCounter(it(GOLDEN_APPLE));
        return k;
    }

    private static Kit smp(int sort) {
        ItemStack[] c = new ItemStack[Kit.SIZE];
        c[0] = ench(NETHERITE_SWORD, SHARPNESS, 5, FIRE_ASPECT, 2);
        c[1] = ench(NETHERITE_AXE, SHARPNESS, 5);
        c[2] = it(ENDER_PEARL, 16);
        c[3] = it(GOLDEN_APPLE, 64);
        c[4] = it(EXPERIENCE_BOTTLE, 64);
        c[5] = it(SHIELD);
        c[6] = potion(POTION, PotionType.STRONG_SWIFTNESS);
        c[7] = potion(POTION, PotionType.STRONG_STRENGTH);
        c[8] = it(TOTEM_OF_UNDYING);
        for (int i = 9; i < 16; i++) c[i] = it(TOTEM_OF_UNDYING);
        c[16] = it(COBWEB, 16);
        c[17] = potion(POTION, PotionType.LONG_FIRE_RESISTANCE);
        c[18] = potion(POTION, PotionType.STRONG_SWIFTNESS);
        c[19] = potion(POTION, PotionType.STRONG_STRENGTH);
        c[Kit.OFFHAND] = it(TOTEM_OF_UNDYING);
        netheriteArmor(c, PROTECTION, 4, UNBREAKING, 3, MENDING, 1);
        Kit k = kit("SMP", "<green>SMP", it(ENDER_PEARL), sort, c);
        rules(k, Rule.BUILD, Rule.NATURAL_REGEN, Rule.HUNGER, Rule.FALL_DAMAGE);
        k.setCounter(it(TOTEM_OF_UNDYING));
        return k;
    }

    private static Kit crystal(int sort) {
        ItemStack[] c = new ItemStack[Kit.SIZE];
        c[0] = ench(NETHERITE_SWORD, SHARPNESS, 5);
        c[1] = it(END_CRYSTAL, 64);
        c[2] = it(OBSIDIAN, 64);
        c[3] = it(RESPAWN_ANCHOR, 64);
        c[4] = it(GLOWSTONE, 64);
        c[5] = it(GOLDEN_APPLE, 64);
        c[6] = it(ENDER_PEARL, 16);
        c[7] = it(EXPERIENCE_BOTTLE, 64);
        c[8] = it(TOTEM_OF_UNDYING);
        c[9] = ench(NETHERITE_PICKAXE, EFFICIENCY, 5);
        c[10] = it(END_CRYSTAL, 64);
        c[11] = it(OBSIDIAN, 64);
        c[12] = it(RESPAWN_ANCHOR, 64);
        c[13] = it(GLOWSTONE, 64);
        c[14] = it(EXPERIENCE_BOTTLE, 64);
        c[15] = it(ENDER_PEARL, 16);
        c[16] = potion(POTION, PotionType.STRONG_SWIFTNESS);
        c[17] = potion(POTION, PotionType.STRONG_STRENGTH);
        for (int i = 18; i < 36; i++) c[i] = it(TOTEM_OF_UNDYING);
        c[Kit.OFFHAND] = it(TOTEM_OF_UNDYING);
        netheriteArmor(c, PROTECTION, 4, UNBREAKING, 3, MENDING, 1);
        c[37] = ench(NETHERITE_LEGGINGS, BLAST_PROTECTION, 4, UNBREAKING, 3, MENDING, 1);
        Kit k = kit("Crystal", "<light_purple>Crystal <gray>(Vanilla)", it(END_CRYSTAL), sort, c);
        rules(k, Rule.BUILD, Rule.BREAK_ARENA, Rule.EXPLOSIONS, Rule.NATURAL_REGEN, Rule.HUNGER, Rule.FALL_DAMAGE);
        k.setCounter(it(TOTEM_OF_UNDYING));
        return k;
    }

    private static Kit cart(int sort) {
        ItemStack[] c = new ItemStack[Kit.SIZE];
        ItemStack carts = new ItemBuilder(TNT_MINECART).maxStack(64).amount(64).build();
        c[0] = ench(NETHERITE_SWORD, SHARPNESS, 5);
        c[1] = carts.clone();
        c[2] = it(RAIL, 64);
        c[3] = ench(BOW, POWER, 5, FLAME, 1, INFINITY, 1);
        c[4] = it(FLINT_AND_STEEL);
        c[5] = it(GOLDEN_APPLE, 64);
        c[6] = it(ENDER_PEARL, 16);
        c[7] = it(EXPERIENCE_BOTTLE, 64);
        c[8] = it(TOTEM_OF_UNDYING);
        c[9] = it(ARROW);
        c[10] = ench(NETHERITE_PICKAXE, EFFICIENCY, 5);
        c[11] = carts.clone();
        c[12] = it(RAIL, 64);
        c[13] = it(OBSIDIAN, 64);
        c[14] = ench(CROSSBOW, QUICK_CHARGE, 3);
        c[15] = it(ARROW, 64);
        for (int i = 18; i < 36; i++) c[i] = it(TOTEM_OF_UNDYING);
        c[Kit.OFFHAND] = it(TOTEM_OF_UNDYING);
        netheriteArmor(c, PROTECTION, 4, UNBREAKING, 3, MENDING, 1);
        c[37] = ench(NETHERITE_LEGGINGS, BLAST_PROTECTION, 4, UNBREAKING, 3, MENDING, 1);
        Kit k = kit("Cart", "<red>Cart", it(TNT_MINECART), sort, c);
        rules(k, Rule.BUILD, Rule.BREAK_ARENA, Rule.EXPLOSIONS, Rule.NATURAL_REGEN, Rule.HUNGER, Rule.FALL_DAMAGE);
        k.setCounter(it(TOTEM_OF_UNDYING));
        return k;
    }

    private static Kit diamondSmp(int sort) {
        ItemStack[] c = new ItemStack[Kit.SIZE];
        c[0] = ench(DIAMOND_SWORD, SHARPNESS, 5);
        c[1] = ench(DIAMOND_AXE, SHARPNESS, 5);
        c[2] = it(ENDER_PEARL, 16);
        c[3] = it(GOLDEN_APPLE, 32);
        c[4] = it(EXPERIENCE_BOTTLE, 64);
        c[5] = it(COBWEB, 16);
        c[6] = potion(SPLASH_POTION, PotionType.STRONG_SWIFTNESS);
        c[7] = potion(SPLASH_POTION, PotionType.STRONG_STRENGTH);
        c[8] = it(COOKED_BEEF, 64);
        c[9] = potion(SPLASH_POTION, PotionType.STRONG_SWIFTNESS);
        c[10] = potion(SPLASH_POTION, PotionType.STRONG_STRENGTH);
        c[11] = potion(POTION, PotionType.LONG_FIRE_RESISTANCE);
        c[Kit.OFFHAND] = it(SHIELD);
        diamondArmor(c, PROTECTION, 4, UNBREAKING, 3, MENDING, 1);
        Kit k = kit("DiamondSMP", "<aqua>Diamond SMP", it(DIAMOND_CHESTPLATE), sort, c);
        rules(k, Rule.BUILD, Rule.NATURAL_REGEN, Rule.HUNGER, Rule.FALL_DAMAGE);
        k.setCounter(it(GOLDEN_APPLE));
        return k;
    }
}
