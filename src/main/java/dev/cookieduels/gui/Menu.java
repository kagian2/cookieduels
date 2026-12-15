package dev.cookieduels.gui;

import dev.cookieduels.util.ItemBuilder;
import dev.cookieduels.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

/** Minimal chest GUI: every click is cancelled, slots may have an action. */
public class Menu implements InventoryHolder {
    private final Inventory inv;
    private final Map<Integer, Consumer<InventoryClickEvent>> actions = new HashMap<>();
    private Runnable onClose;

    public Menu(int rows, String title) {
        this.inv = Bukkit.createInventory(this, rows * 9, Text.mm(title));
    }

    public static ItemStack filler() {
        return new ItemBuilder(Material.GRAY_STAINED_GLASS_PANE).name("<gray> ").hideExtras().build();
    }

    public void set(int slot, ItemStack item, Consumer<InventoryClickEvent> action) {
        inv.setItem(slot, item);
        if (action == null) actions.remove(slot); else actions.put(slot, action);
    }

    public void fill(int from, int to) {
        for (int i = from; i <= to; i++) if (inv.getItem(i) == null) inv.setItem(i, filler());
    }

    public void clear() {
        inv.clear();
        actions.clear();
    }

    public void onClose(Runnable r) { this.onClose = r; }

    public void open(Player p) { p.openInventory(inv); }

    public int size() { return inv.getSize(); }

    void click(InventoryClickEvent e) {
        e.setCancelled(true);
        if (e.getClickedInventory() != inv) return;
        Consumer<InventoryClickEvent> a = actions.get(e.getSlot());
        if (a != null) a.accept(e);
    }

    void closed() { if (onClose != null) onClose.run(); }

    @Override
    public @NotNull Inventory getInventory() { return inv; }
}
