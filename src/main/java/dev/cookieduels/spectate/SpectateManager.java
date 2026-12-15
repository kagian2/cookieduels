package dev.cookieduels.spectate;

import dev.cookieduels.CookieDuelsPlugin;
import dev.cookieduels.match.Match;
import dev.cookieduels.storage.PlayerState;
import dev.cookieduels.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class SpectateManager {
    private record Spec(Match match, PlayerState state) {}

    private final CookieDuelsPlugin pl;
    private final Map<UUID, Spec> specs = new HashMap<>();
    private final Set<UUID> noSpectators = new HashSet<>();

    public SpectateManager(CookieDuelsPlugin pl) { this.pl = pl; }

    public boolean isSpectating(Player p) { return specs.containsKey(p.getUniqueId()); }

    /** Toggles whether others may spectate this player's matches. Returns the new "allowed" value. */
    public boolean toggleAllow(Player p) {
        if (!noSpectators.remove(p.getUniqueId())) {
            noSpectators.add(p.getUniqueId());
            return false;
        }
        return true;
    }

    private boolean locked(Match m) {
        for (UUID u : m.participants()) if (noSpectators.contains(u)) return true;
        return false;
    }

    public void start(Player viewer, Player target) {
        Match m = pl.matches().get(target);
        if (m == null) { Text.send(viewer, "<red>" + target.getName() + " is not in a match."); return; }
        if (pl.isBusy(viewer)) { Text.send(viewer, "<red>You can't spectate right now."); return; }
        if (locked(m) && !viewer.hasPermission("duels.admin")) { Text.send(viewer, "<red>That match doesn't allow spectators."); return; }
        PlayerState st = PlayerState.capture(viewer);
        pl.restore().save(viewer.getUniqueId(), st);
        specs.put(viewer.getUniqueId(), new Spec(m, st));
        m.spectators().add(viewer.getUniqueId());
        viewer.setGameMode(GameMode.SPECTATOR);
        viewer.teleport(target.getLocation());
        m.broadcast("<gray>" + viewer.getName() + " is now spectating.");
        Text.send(viewer, "<yellow>Spectating " + target.getName() + ". <click:run_command:'/spectate leave'><red><u>/spectate leave</u></red></click> to stop.");
    }

    public void stop(Player viewer) {
        Spec s = specs.remove(viewer.getUniqueId());
        if (s == null) return;
        s.match().spectators().remove(viewer.getUniqueId());
        s.state().apply(viewer, null, true);
        pl.restore().delete(viewer.getUniqueId());
    }

    public void stopAll(Match m) {
        for (UUID u : m.spectators().toArray(UUID[]::new)) {
            Player p = Bukkit.getPlayer(u);
            if (p != null) stop(p);
        }
        m.spectators().clear();
    }

    public void handleQuit(Player p) {
        Spec s = specs.remove(p.getUniqueId());
        if (s != null) s.match().spectators().remove(p.getUniqueId());
    }

    public void shutdown() {
        for (UUID u : specs.keySet().toArray(UUID[]::new)) {
            Player p = Bukkit.getPlayer(u);
            if (p != null) stop(p);
        }
    }
}
