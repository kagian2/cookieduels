package dev.cookieduels.duel;

import dev.cookieduels.CookieDuelsPlugin;
import dev.cookieduels.arena.Arena;
import dev.cookieduels.kit.Kit;
import dev.cookieduels.party.PartyManager;
import dev.cookieduels.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.*;

public final class DuelRequestManager {
    /** What the challenger picked in the duel GUI. */
    public static final class Setup {
        public final UUID sender, target;
        public final boolean party;
        public String kit;
        public int firstTo = 1;
        public String arena; // null = random
        public int timeLimit; // seconds, 0 = none

        public Setup(UUID sender, UUID target, boolean party) {
            this.sender = sender;
            this.target = target;
            this.party = party;
        }
    }

    private record Request(Setup setup, long expires) {}

    private final CookieDuelsPlugin pl;
    /** target -> (sender -> request) */
    private final Map<UUID, Map<UUID, Request>> requests = new HashMap<>();

    public DuelRequestManager(CookieDuelsPlugin pl) { this.pl = pl; }

    public void send(Player sender, Setup s) {
        Player target = Bukkit.getPlayer(s.target);
        Kit kit = pl.kits().get(s.kit);
        if (target == null) { Text.send(sender, "<red>That player went offline."); return; }
        if (kit == null) { Text.send(sender, "<red>Pick a kit first."); return; }
        long ttl = pl.getConfig().getInt("request-expire-seconds", 60) * 1000L;
        requests.computeIfAbsent(s.target, k -> new HashMap<>()).put(s.sender, new Request(s, System.currentTimeMillis() + ttl));

        String rounds = s.firstTo == 1 ? "Best of 1" : "First to " + s.firstTo + " (Bo" + (s.firstTo * 2 - 1) + ")";
        String details = "<gray>Kit: " + kit.display() + "\n<gray>Rounds: <white>" + rounds
                + "\n<gray>Arena: <white>" + (s.arena == null ? "Random" : Text.esc(s.arena))
                + "\n<gray>Time limit: <white>" + (s.timeLimit == 0 ? "None" : Text.time(s.timeLimit) + " per round");
        String what = s.party ? "a <light_purple>party duel</light_purple>" : "a duel";
        Text.send(target, "<white>" + sender.getName() + "</white> <yellow>challenged you to " + what + "! "
                + "<hover:show_text:\"" + details + "\"><gray>[" + Text.plainMm(kit.display()) + ", " + rounds + "]</gray></hover>");
        Text.raw(target, "  <click:run_command:'/duel accept " + sender.getName() + "'><hover:show_text:'<green>Accept'><green><b>[ACCEPT]</b></green></hover></click>"
                + "  <click:run_command:'/duel deny " + sender.getName() + "'><hover:show_text:'<red>Deny'><red><b>[DENY]</b></red></hover></click>");
        Text.send(sender, "<green>Duel request sent to <white>" + target.getName() + "</white>. <gray>(" + Text.plainMm(kit.display()) + ", " + rounds + ")");
    }

    public void accept(Player target, Player sender) {
        Map<UUID, Request> mine = requests.get(target.getUniqueId());
        Request r = mine == null ? null : mine.remove(sender.getUniqueId());
        if (r == null || r.expires < System.currentTimeMillis()) {
            Text.send(target, "<red>You don't have a duel request from " + sender.getName() + " (it may have expired).");
            return;
        }
        Setup s = r.setup;
        Kit kit = pl.kits().get(s.kit);
        if (kit == null) { Text.send(target, "<red>That kit no longer exists."); return; }

        List<List<Player>> teams = new ArrayList<>();
        if (s.party) {
            PartyManager.Party a = pl.parties().get(sender), b = pl.parties().get(target);
            if (a == null || b == null || !pl.parties().isLeader(sender) || !pl.parties().isLeader(target)) {
                Text.send(target, "<red>Party duels need both party leaders.");
                return;
            }
            teams.add(new ArrayList<>(a.online()));
            teams.add(new ArrayList<>(b.online()));
        } else {
            teams.add(new ArrayList<>(List.of(sender)));
            teams.add(new ArrayList<>(List.of(target)));
        }

        Arena arena = s.arena == null ? null : pl.arenas().get(s.arena);
        if (arena == null || arena.busy() || !arena.ready() || !arena.enabled() || !arena.allows(kit.name())) {
            if (s.arena != null) Text.send(target, "<yellow>The chosen arena is unavailable - picking a random one.");
            arena = pl.arenas().randomFree(kit);
        }
        pl.matches().start(kit, arena, teams, s.firstTo, s.timeLimit);
    }

    public void deny(Player target, Player sender) {
        Map<UUID, Request> mine = requests.get(target.getUniqueId());
        if (mine == null || mine.remove(sender.getUniqueId()) == null) {
            Text.send(target, "<red>No request from " + sender.getName() + ".");
            return;
        }
        Text.send(target, "<gray>Denied " + sender.getName() + "'s duel request.");
        Text.send(sender, "<red>" + target.getName() + " denied your duel request.");
    }

    public void clearFor(Collection<Player> players) {
        for (Player p : players) {
            requests.remove(p.getUniqueId());
            for (Map<UUID, Request> m : requests.values()) m.remove(p.getUniqueId());
        }
    }

    public void handleQuit(Player p) { clearFor(List.of(p)); }
}
