package dev.cookieduels.queue;

import dev.cookieduels.CookieDuelsPlugin;
import dev.cookieduels.arena.Arena;
import dev.cookieduels.kit.Kit;
import dev.cookieduels.match.Match;
import dev.cookieduels.rank.EloManager;
import dev.cookieduels.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.util.*;

/** Ranked matchmaking queues, one per kit. No lobby: players queue from anywhere and are pulled into a free arena. */
public final class QueueManager {
    private final CookieDuelsPlugin pl;
    private final int firstTo;
    private final int timeLimit;
    /** kit key -> ordered set of queued players. */
    private final Map<String, LinkedHashSet<UUID>> queues = new LinkedHashMap<>();
    private final Map<UUID, Long> since = new HashMap<>();

    public QueueManager(CookieDuelsPlugin pl) {
        this.pl = pl;
        this.firstTo = Math.max(1, pl.getConfig().getInt("queue.first-to", 1));
        this.timeLimit = Math.max(0, pl.getConfig().getInt("queue.time-limit", 0));
        Bukkit.getScheduler().runTaskTimer(pl, this::tick, 20L, 20L);
    }

    public boolean isQueued(Player p) { return since.containsKey(p.getUniqueId()); }

    public String queuedKit(UUID u) {
        for (Map.Entry<String, LinkedHashSet<UUID>> e : queues.entrySet()) if (e.getValue().contains(u)) return e.getKey();
        return null;
    }

    public int queued(String kitKey) {
        LinkedHashSet<UUID> q = queues.get(kitKey.toLowerCase(Locale.ROOT));
        return q == null ? 0 : q.size();
    }

    public void join(Player p, String kitName) {
        Kit kit = pl.kits().get(kitName);
        if (kit == null || !kit.enabled()) { Text.send(p, "<red>That kit isn't available for ranked."); return; }
        if (pl.tournaments().isParticipant(p)) { Text.send(p, "<red>You're in a tournament - leave it first."); return; }
        if (pl.isBusy(p)) { Text.send(p, "<red>Finish your current match first."); return; }
        if (pl.arenas().usable(kit).isEmpty()) { Text.send(p, "<red>No arenas are set up for " + kit.display() + "<red>."); return; }
        String cur = queuedKit(p.getUniqueId());
        if (cur != null && cur.equalsIgnoreCase(kit.name())) { Text.send(p, "<yellow>You're already queued for that kit. <gray>/queue leave to stop."); return; }
        remove(p.getUniqueId());
        queues.computeIfAbsent(kit.name().toLowerCase(Locale.ROOT), k -> new LinkedHashSet<>()).add(p.getUniqueId());
        since.put(p.getUniqueId(), System.currentTimeMillis());
        int elo = pl.elo().cached(p.getUniqueId(), kit.name());
        Text.send(p, "<green>Queued for ranked " + kit.display() + "<green>. <gray>Elo <white>" + elo + "</white> " + EloManager.tier(elo)
                + " <dark_gray>| <gray>" + queued(kit.name()) + " waiting");
        p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 1f, 1.4f);
        tryMatch(kit.name());
    }

    public void leave(Player p) {
        if (!isQueued(p)) { Text.send(p, "<gray>You're not in a queue."); return; }
        remove(p.getUniqueId());
        Text.send(p, "<yellow>Left the ranked queue.");
    }

    public void handleQuit(Player p) { remove(p.getUniqueId()); }

    private void remove(UUID u) {
        since.remove(u);
        for (LinkedHashSet<UUID> q : queues.values()) q.remove(u);
    }

    private void tick() {
        for (Map.Entry<String, LinkedHashSet<UUID>> e : queues.entrySet()) {
            Kit kit = pl.kits().get(e.getKey());
            String label = kit != null ? Text.plainMm(kit.display()) : e.getKey();
            for (UUID u : e.getValue()) {
                Player p = Bukkit.getPlayer(u);
                if (p == null || pl.matches().get(p) != null) continue;
                long secs = (System.currentTimeMillis() - since.getOrDefault(u, System.currentTimeMillis())) / 1000;
                p.sendActionBar(Text.mm("<gold>⚔ Ranked queue <dark_gray>| <white>" + label
                        + " <dark_gray>| <gray>" + e.getValue().size() + " waiting <dark_gray>| <white>" + Text.time((int) secs)));
            }
            tryMatch(e.getKey());
        }
    }

    private void tryMatch(String kitName) {
        String key = kitName.toLowerCase(Locale.ROOT);
        LinkedHashSet<UUID> q = queues.get(key);
        if (q == null || q.size() < 2) return;
        Kit kit = pl.kits().get(key);
        if (kit == null) return;

        List<Player> ready = new ArrayList<>();
        for (UUID u : new ArrayList<>(q)) {
            Player p = Bukkit.getPlayer(u);
            if (p == null) { continue; }
            if (pl.matches().get(p) != null || pl.edits().inSession(p) || pl.spectate().isSpectating(p)) continue;
            ready.add(p);
        }
        ready.sort(Comparator.comparingInt(p -> pl.elo().cached(p.getUniqueId(), kit.name())));

        int i = 0;
        while (ready.size() - i >= 2) {
            Arena arena = pl.arenas().randomFree(kit);
            if (arena == null) return; // wait until an arena frees up
            Player a = ready.get(i), b = ready.get(i + 1);
            i += 2;
            remove(a.getUniqueId());
            remove(b.getUniqueId());
            List<List<Player>> teams = new ArrayList<>();
            teams.add(new ArrayList<>(List.of(a)));
            teams.add(new ArrayList<>(List.of(b)));
            Match m = pl.matches().start(kit, arena, teams, firstTo, timeLimit);
            if (m != null) {
                m.ranked(true);
                int ea = pl.elo().cached(a.getUniqueId(), kit.name()), eb = pl.elo().cached(b.getUniqueId(), kit.name());
                Text.send(a, "<green><b>Ranked match found!</b> <gray>vs <white>" + b.getName() + " <dark_gray>(" + eb + " " + EloManager.tierName(eb) + ")");
                Text.send(b, "<green><b>Ranked match found!</b> <gray>vs <white>" + a.getName() + " <dark_gray>(" + ea + " " + EloManager.tierName(ea) + ")");
                a.playSound(a.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1f, 1.8f);
                b.playSound(b.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1f, 1.8f);
            }
        }
    }
}
