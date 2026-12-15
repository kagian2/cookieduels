package dev.cookieduels.util;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionType;

import java.util.ArrayList;
import java.util.List;

public final class ItemBuilder {
    private final ItemStack item;
    private final ItemMeta meta;

    public ItemBuilder(Material material) { this(new ItemStack(material)); }

    public ItemBuilder(ItemStack base) {
        this.item = base.clone();
        this.meta = item.getItemMeta();
    }

    public static ItemStack of(Material m) { return new ItemStack(m); }

    public static ItemStack of(Material m, int amount) { return new ItemStack(m, amount); }

    public ItemBuilder amount(int amount) { item.setAmount(amount); return this; }

    public ItemBuilder name(String mm) { meta.displayName(Text.item(mm)); return this; }

    public ItemBuilder lore(String... lines) { return lore(List.of(lines)); }

    public ItemBuilder lore(List<String> lines) {
        List<Component> out = new ArrayList<>();
        for (String l : lines) out.add(Text.item(l));
        meta.lore(out);
        return this;
    }

    public ItemBuilder enchant(Enchantment e, int level) { meta.addEnchant(e, level, true); return this; }

    public ItemBuilder glow(boolean glow) { meta.setEnchantmentGlintOverride(glow ? Boolean.TRUE : null); return this; }

    public ItemBuilder potion(PotionType type) {
        if (meta instanceof PotionMeta pm) pm.setBasePotionType(type);
        return this;
    }

    public ItemBuilder maxStack(int size) { meta.setMaxStackSize(size); return this; }

    public ItemBuilder unbreakable() { meta.setUnbreakable(true); return this; }

    public ItemBuilder hideExtras() {
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ADDITIONAL_TOOLTIP, ItemFlag.HIDE_ENCHANTS);
        return this;
    }

    public ItemStack build() {
        item.setItemMeta(meta);
        return item;
    }
}
