package dev.cookieduels.kit;

import dev.cookieduels.util.Ser;
import dev.cookieduels.util.Text;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionEffect;

import java.util.*;

public final class Kit {
    /** Inventory content slots: 0-35 storage (0-8 hotbar), 36 boots, 37 leggings, 38 chestplate, 39 helmet, 40 offhand. */
    public static final int SIZE = 41;
    public static final int OFFHAND = 40;

    private String name;
    private String display;
    private ItemStack icon;
    private ItemStack[] contents = new ItemStack[SIZE];
    private List<PotionEffect> effects = new ArrayList<>();
    private final EnumMap<Rule, Boolean> rules = new EnumMap<>(Rule.class);
    private ItemStack counter;
    private boolean enabled = true;
    private int sort;

    public Kit(String name) {
        this.name = name;
        this.display = "<yellow>" + name;
        this.icon = new ItemStack(Material.IRON_SWORD);
        for (Rule r : Rule.values()) rules.put(r, r.def);
    }

    public String name() { return name; }
    public void setName(String name) { this.name = name; }
    public String display() { return display; }
    public void setDisplay(String display) { this.display = display; }
    public ItemStack icon() { return icon.clone(); }
    public void setIcon(ItemStack icon) { this.icon = icon.clone(); this.icon.setAmount(1); }
    public ItemStack[] contents() { return Ser.cloneAll(contents); }

    public void setContents(ItemStack[] c) {
        ItemStack[] out = new ItemStack[SIZE];
        for (int i = 0; i < Math.min(SIZE, c.length); i++) out[i] = Ser.empty(c[i]) ? null : c[i].clone();
        this.contents = out;
    }

    public List<PotionEffect> effects() { return new ArrayList<>(effects); }
    public void setEffects(Collection<PotionEffect> e) { this.effects = new ArrayList<>(e); }
    public boolean rule(Rule r) { return rules.getOrDefault(r, r.def); }
    public void setRule(Rule r, boolean v) { rules.put(r, v); }
    public ItemStack counter() { return counter == null ? null : counter.clone(); }

    public void setCounter(ItemStack c) {
        if (Ser.empty(c)) { counter = null; return; }
        counter = c.clone();
        counter.setAmount(1);
    }

    public boolean enabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public int sort() { return sort; }
    public void setSort(int sort) { this.sort = sort; }

    public String plainName() { return Text.plainMm(display); }

    /** Short label for the counter item in match summaries, e.g. "Pots", "Totems". */
    public String counterLabel() {
        if (counter == null) return null;
        Material m = counter.getType();
        if (m == Material.SPLASH_POTION || m == Material.LINGERING_POTION) return "Pots";
        if (m == Material.POTION) return "Potions";
        if (m == Material.TOTEM_OF_UNDYING) return "Totems";
        if (m == Material.GOLDEN_APPLE) return "Gapples";
        if (m == Material.ENCHANTED_GOLDEN_APPLE) return "God Apples";
        if (counter.getItemMeta() instanceof PotionMeta) return "Potions";
        if (counter.hasItemMeta() && counter.getItemMeta().hasDisplayName()) {
            return Text.plain(Objects.requireNonNull(counter.getItemMeta().displayName()));
        }
        return Text.pretty(m) + "s";
    }

    public String rulesString() {
        StringBuilder sb = new StringBuilder();
        for (var e : rules.entrySet()) {
            if (sb.length() > 0) sb.append(';');
            sb.append(e.getKey().name()).append('=').append(e.getValue());
        }
        return sb.toString();
    }

    public void parseRules(String s) {
        for (Rule r : Rule.values()) rules.put(r, r.def);
        if (s == null) return;
        for (String part : s.split(";")) {
            String[] kv = part.split("=", 2);
            if (kv.length != 2) continue;
            try {
                rules.put(Rule.valueOf(kv[0]), Boolean.parseBoolean(kv[1]));
            } catch (IllegalArgumentException ignored) {
            }
        }
    }
}
