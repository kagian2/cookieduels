package dev.cookieduels.storage;

import dev.cookieduels.CookieDuelsPlugin;
import dev.cookieduels.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Crash-safe player state backups. A row exists while a player's real inventory is "away"
 * (in a match, kit/layout editor, or spectating). It is applied and removed when they come back.
 */
public final class RestoreManager {
    private final CookieDuelsPlugin pl;

    public RestoreManager(CookieDuelsPlugin pl) { this.pl = pl; }

    public void save(UUID id, PlayerState state) {
        byte[] data = state.toBytes();
        pl.db().update(c -> {
            try (PreparedStatement ps = c.prepareStatement("INSERT OR REPLACE INTO restores(uuid, data) VALUES(?, ?)")) {
                ps.setString(1, id.toString());
                ps.setBytes(2, data);
                ps.executeUpdate();
            }
        });
    }

    public void delete(UUID id) {
        pl.db().update(c -> {
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM restores WHERE uuid = ?")) {
                ps.setString(1, id.toString());
                ps.executeUpdate();
            }
        });
    }

    public CompletableFuture<PlayerState> load(UUID id) {
        return pl.db().query(c -> {
            try (PreparedStatement ps = c.prepareStatement("SELECT data FROM restores WHERE uuid = ?")) {
                ps.setString(1, id.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? PlayerState.fromBytes(rs.getBytes(1)) : null;
                }
            }
        });
    }

    /** Called on join/enable: give back anything left over from a crash or disconnect. */
    public void restorePending(Player p) {
        UUID id = p.getUniqueId();
        load(id).thenAccept(state -> {
            if (state == null) return;
            Bukkit.getScheduler().runTask(pl, () -> {
                Player online = Bukkit.getPlayer(id);
                if (online == null || pl.isBusy(online)) return;
                state.apply(online, pl.lobby(), true);
                delete(id);
                Text.send(online, "<gray>Your inventory from before your last match/editor was restored.");
            });
        });
    }
}
