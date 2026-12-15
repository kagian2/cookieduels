package dev.cookieduels.party;

import dev.cookieduels.CookieDuelsPlugin;
import dev.cookieduels.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.*;

public final class PartyManager {
    public static final class Party {
        private UUID leader;
        private final LinkedHashSet<UUID> members = new LinkedHashSet<>();
        private final Map<UUID, Long> invites = new HashMap<>();

        Party(UUID leader) {
            this.leader = leader;
            members.add(leader);
        }

        public UUID leader() { return leader; }
        public Set<UUID> members() { return Collections.unmodifiableSet(members); }

        public List<Player> online() {
            List<Player> out = new ArrayList<>();
            for (UUID u : members) {
                Player p = Bukkit.getPlayer(u);
                if (p != null) out.add(p);
            }
            return out;
        }

        public void broadcast(String mm) { for (Player p : online()) Text.send(p, "<light_purple>[Party]</light_purple> " + mm); }
    }

    private final CookieDuelsPlugin pl;
    private final Map<UUID, Party> byPlayer = new HashMap<>();

    public PartyManager(CookieDuelsPlugin pl) { this.pl = pl; }

    public Party get(Player p) { return byPlayer.get(p.getUniqueId()); }

    public boolean isLeader(Player p) {
        Party party = get(p);
        return party != null && party.leader.equals(p.getUniqueId());
    }

    public Party create(Player p) {
        Party party = new Party(p.getUniqueId());
        byPlayer.put(p.getUniqueId(), party);
        return party;
    }

    public void invite(Party party, Player target) {
        party.invites.put(target.getUniqueId(), System.currentTimeMillis() + 60_000);
    }

    /** Joins the party led by {@code leader} if invited. */
    public boolean accept(Player p, Player leader) {
        Party party = get(leader);
        if (party == null || !party.leader.equals(leader.getUniqueId())) return false;
        Long exp = party.invites.remove(p.getUniqueId());
        if (exp == null || exp < System.currentTimeMillis()) return false;
        party.members.add(p.getUniqueId());
        byPlayer.put(p.getUniqueId(), party);
        return true;
    }

    public void leave(Player p) {
        Party party = byPlayer.remove(p.getUniqueId());
        if (party == null) return;
        party.members.remove(p.getUniqueId());
        party.broadcast("<white>" + p.getName() + "</white> left the party.");
        if (party.members.isEmpty()) return;
        if (party.leader.equals(p.getUniqueId())) {
            party.leader = party.members.iterator().next();
            Player nl = Bukkit.getPlayer(party.leader);
            party.broadcast("<white>" + (nl == null ? "?" : nl.getName()) + "</white> is now the party leader.");
        }
    }

    public void kick(Party party, UUID target) {
        if (!party.members.remove(target)) return;
        byPlayer.remove(target);
    }

    public void disband(Party party) {
        party.broadcast("<red>The party was disbanded.");
        for (UUID u : party.members) byPlayer.remove(u);
        party.members.clear();
    }

    public void handleQuit(Player p) {
        if (get(p) != null) leave(p);
    }
}
