package dev.cookieduels.command;

import dev.cookieduels.CookieDuelsPlugin;
import dev.cookieduels.arena.Arena;
import dev.cookieduels.kit.Kit;
import dev.cookieduels.party.PartyManager;
import dev.cookieduels.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.*;

public final class PartyCommand extends BaseCommand {
    public PartyCommand(CookieDuelsPlugin pl) { super(pl); }

    @Override
    void run(CommandSender sender, String[] args) {
        Player p = player(sender);
        if (p == null) return;
        if (args.length == 0) { help(p); return; }
        PartyManager pm = pl.parties();
        PartyManager.Party party = pm.get(p);
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "create" -> {
                if (party != null) { Text.send(p, "<red>You're already in a party."); return; }
                pm.create(p);
                Text.send(p, "<green>Party created. Invite people with /party invite <player>.");
            }
            case "invite" -> {
                if (args.length < 2) { Text.send(p, "<red>/party invite <player>"); return; }
                Player t = online(p, args[1]);
                if (t == null || t == p) return;
                if (party == null) party = pm.create(p);
                if (!pm.isLeader(p)) { Text.send(p, "<red>Only the leader can invite."); return; }
                if (pm.get(t) != null) { Text.send(p, "<red>" + t.getName() + " is already in a party."); return; }
                pm.invite(party, t);
                party.broadcast("<white>" + t.getName() + "</white> was invited.");
                Text.send(t, "<white>" + p.getName() + "</white> <yellow>invited you to their party. "
                        + "<click:run_command:'/party accept " + p.getName() + "'><green><b>[JOIN]</b></green></click>");
            }
            case "accept", "join" -> {
                if (args.length < 2) { Text.send(p, "<red>/party accept <leader>"); return; }
                if (party != null) { Text.send(p, "<red>Leave your current party first."); return; }
                Player leader = online(p, args[1]);
                if (leader == null) return;
                if (!pm.accept(p, leader)) { Text.send(p, "<red>No valid invite from " + leader.getName() + "."); return; }
                pm.get(p).broadcast("<white>" + p.getName() + "</white> joined the party.");
            }
            case "leave" -> {
                if (party == null) { Text.send(p, "<red>You're not in a party."); return; }
                pm.leave(p);
                Text.send(p, "<gray>You left the party.");
            }
            case "kick" -> {
                if (party == null || !pm.isLeader(p)) { Text.send(p, "<red>Only the party leader can kick."); return; }
                if (args.length < 2) { Text.send(p, "<red>/party kick <player>"); return; }
                OfflinePlayer t = Bukkit.getOfflinePlayer(args[1]);
                if (!party.members().contains(t.getUniqueId()) || t.getUniqueId().equals(p.getUniqueId())) { Text.send(p, "<red>They're not in your party."); return; }
                pm.kick(party, t.getUniqueId());
                party.broadcast("<white>" + args[1] + "</white> was kicked.");
                if (t.getPlayer() != null) Text.send(t.getPlayer(), "<red>You were kicked from the party.");
            }
            case "disband" -> {
                if (party == null || !pm.isLeader(p)) { Text.send(p, "<red>Only the party leader can disband."); return; }
                pm.disband(party);
            }
            case "list" -> {
                if (party == null) { Text.send(p, "<red>You're not in a party."); return; }
                List<String> names = new ArrayList<>();
                for (UUID u : party.members()) {
                    OfflinePlayer op = Bukkit.getOfflinePlayer(u);
                    String n = op.getName() == null ? u.toString() : op.getName();
                    names.add((u.equals(party.leader()) ? "<gold>★ " : "<white>") + n);
                }
                Text.send(p, "<light_purple>Party (" + names.size() + "): " + String.join("<gray>, ", names));
            }
            case "chat", "c" -> {
                if (party == null) { Text.send(p, "<red>You're not in a party."); return; }
                if (args.length < 2) return;
                party.broadcast("<white>" + p.getName() + "<gray>: " + Text.esc(join(args, 1)));
            }
            case "ffa", "split" -> {
                if (party == null || !pm.isLeader(p)) { Text.send(p, "<red>Only the party leader can start party games."); return; }
                if (args.length < 2) { Text.send(p, "<red>/party " + args[0] + " <kit> [first-to]"); return; }
                Kit kit = kit(p, args[1]);
                if (kit == null) return;
                int firstTo = 1;
                if (args.length >= 3) {
                    try { firstTo = Math.max(1, Math.min(10, Integer.parseInt(args[2]))); } catch (NumberFormatException ignored) {}
                }
                List<Player> members = new ArrayList<>(party.online());
                if (members.size() < 2) { Text.send(p, "<red>You need at least 2 online party members."); return; }
                List<List<Player>> teams = new ArrayList<>();
                if (args[0].equalsIgnoreCase("ffa")) {
                    for (Player m : members) teams.add(new ArrayList<>(List.of(m)));
                } else {
                    Collections.shuffle(members);
                    teams.add(new ArrayList<>(members.subList(0, members.size() / 2)));
                    teams.add(new ArrayList<>(members.subList(members.size() / 2, members.size())));
                }
                Arena arena = pl.arenas().randomFree(kit);
                pl.matches().start(kit, arena, teams, firstTo, 0);
            }
            default -> help(p);
        }
    }

    private void help(Player p) {
        Text.send(p, "<light_purple>Party commands:\n<gray>/party create|leave|disband|list\n<gray>/party invite|accept|kick <player>\n"
                + "<gray>/party chat <message>\n<gray>/party ffa <kit> [first-to] <dark_gray>- everyone vs everyone\n"
                + "<gray>/party split <kit> [first-to] <dark_gray>- two random teams\n<gray>/duel <leader> <dark_gray>- party vs party");
    }

    @Override
    List<String> complete(CommandSender sender, String[] args) {
        if (args.length == 1) return List.of("create", "invite", "accept", "leave", "kick", "disband", "list", "chat", "ffa", "split");
        if (args.length == 2) {
            String s = args[0].toLowerCase(Locale.ROOT);
            if (s.equals("ffa") || s.equals("split")) return kitNames();
            if (s.equals("invite") || s.equals("accept") || s.equals("join") || s.equals("kick")) return players();
        }
        return List.of();
    }
}
