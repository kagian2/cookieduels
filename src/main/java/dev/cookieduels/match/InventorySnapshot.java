package dev.cookieduels.match;

import dev.cookieduels.kit.Kit;
import dev.cookieduels.util.Ser;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.potion.PotionEffect;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** What a player had at the end of the final round, for the post-match inventory viewer. */
public record InventorySnapshot(UUID id, String name, ItemStack[] contents, double health, double maxHealth, int food,
                                float saturation, List<PotionEffect> effects, int counterCount, double armorDurability) {

    public static InventorySnapshot of(Player p, Kit kit) {
        ItemStack[] c = Ser.cloneAll(p.getInventory().getContents());
        var attr = p.getAttribute(Attribute.MAX_HEALTH);
        return new InventorySnapshot(p.getUniqueId(), p.getName(), c, p.getHealth(), attr == null ? 20 : attr.getValue(),
                p.getFoodLevel(), p.getSaturation(), new ArrayList<>(p.getActivePotionEffects()),
                countCounter(c, kit.counter()), armorDurability(c));
    }

    public static int countCounter(ItemStack[] c, ItemStack counter) {
        if (counter == null) return -1;
        int n = 0;
        for (ItemStack it : c) if (!Ser.empty(it) && counter.isSimilar(it)) n += it.getAmount();
        return n;
    }

    /** Average remaining durability (0-100) of equipped armor, or -1 if none has durability. */
    public static double armorDurability(ItemStack[] c) {
        double sum = 0;
        int n = 0;
        for (int i = 36; i <= 39 && i < c.length; i++) {
            ItemStack it = c[i];
            if (Ser.empty(it)) continue;
            int max = it.getType().getMaxDurability();
            if (it.getItemMeta() instanceof Damageable d && d.hasMaxDamage()) max = d.getMaxDamage();
            if (max <= 0) continue;
            int dmg = it.getItemMeta() instanceof Damageable d ? d.getDamage() : 0;
            sum += Math.max(0, (double) (max - dmg) / max);
            n++;
        }
        return n == 0 ? -1 : sum / n * 100.0;
    }
}
