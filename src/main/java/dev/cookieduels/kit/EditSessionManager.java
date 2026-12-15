package dev.cookieduels.kit;

import dev.cookieduels.CookieDuelsPlugin;
import dev.cookieduels.storage.PlayerState;
import dev.cookieduels.util.Ser;
import dev.cookieduels.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Kit editing (ops) and layout editing (players) both load a kit into the player's own inventory. */
public final class EditSessionManager {
    public enum Type { KIT, LAYOUT }

    public record Session(Type type, String kit, PlayerState state) {}

    private final CookieDuelsPlugin pl;
    private final Map<UUID, Session> sessions = new HashMap<>();

    public EditSessionManager(CookieDuelsPlugin pl) { this.pl = pl; }

    public Session get(Player p) { return sessions.get(p.getUniqueId()); }

    public boolean inSession(Player p) { return sessions.containsKey(p.getUniqueId()); }

    public void start(Player p, Type type, Kit kit) {
        if (pl.isBusy(p)) {
            Text.send(p, "<red>You can't do that right now.");
            return;
        }
        PlayerState state = PlayerState.capture(p);
        pl.restore().save(p.getUniqueId(), state);
        sessions.put(p.getUniqueId(), new Session(type, kit.name(), state));
        p.closeInventory();
        p.getInventory().clear();
        p.setItemOnCursor(null);
        if (type == Type.KIT) {
            p.getInventory().setContents(kit.contents());
            Text.send(p, "<yellow>Editing kit <white>" + Text.esc(kit.name()) + "</white>. Change your inventory (armor + offhand included), then "
                    + "<click:run_command:'/kit save'><green><u>/kit save</u></green></click> or "
                    + "<click:run_command:'/kit cancel'><red><u>/kit cancel</u></red></click>.");
        } else {
            if (p.getGameMode() == GameMode.CREATIVE) p.setGameMode(GameMode.SURVIVAL);
            p.getInventory().setContents(pl.layouts().contentsFor(p.getUniqueId(), kit));
            Text.send(p, "<yellow>Arrange your <white>" + Text.esc(kit.plainName()) + "</white> layout, then "
                    + "<click:run_command:'/layout save'><green><u>/layout save</u></green></click> or "
                    + "<click:run_command:'/layout cancel'><red><u>/layout cancel</u></red></click>.");
        }
        p.updateInventory();
    }

    /** Saves and ends the session. Returns false if the layout was invalid (session stays open). */
    public boolean finish(Player p) {
        Session s = sessions.get(p.getUniqueId());
        if (s == null) return false;
        Kit kit = pl.kits().get(s.kit());
        if (kit == null) {
            cancel(p);
            Text.send(p, "<red>That kit no longer exists.");
            return false;
        }
        ItemStack cursor = p.getItemOnCursor();
        if (!Ser.empty(cursor)) {
            Text.send(p, "<red>Put the item on your cursor down first.");
            return false;
        }
        ItemStack[] contents = Ser.cloneAll(p.getInventory().getContents());
        if (s.type() == Type.KIT) {
            kit.setContents(contents);
            pl.kits().save(kit);
            Text.send(p, "<green>Kit <white>" + Text.esc(kit.name()) + "</white> saved.");
        } else {
            if (!LayoutManager.matches(kit.contents(), contents)) {
                Text.send(p, "<red>Your layout must contain exactly the kit's items (nothing added, removed or moved into armor slots). "
                        + "<gray>Use /layout cancel to discard.");
                return false;
            }
            pl.layouts().save(p.getUniqueId(), kit, contents);
            Text.send(p, "<green>Layout for <white>" + Text.esc(kit.plainName()) + "</white> saved.");
        }
        end(p, s);
        return true;
    }

    public void cancel(Player p) {
        Session s = sessions.get(p.getUniqueId());
        if (s == null) return;
        end(p, s);
        Text.send(p, "<gray>Editing cancelled.");
    }

    private void end(Player p, Session s) {
        sessions.remove(p.getUniqueId());
        s.state().apply(p, null, false);
        pl.restore().delete(p.getUniqueId());
    }

    /** On quit the restore row stays in the DB and is applied when they rejoin. */
    public void handleQuit(Player p) { sessions.remove(p.getUniqueId()); }

    public void shutdown() {
        for (UUID id : sessions.keySet().toArray(UUID[]::new)) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) cancel(p);
        }
        sessions.clear();
    }
}
