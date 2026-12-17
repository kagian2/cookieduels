package dev.cookieduels;

import dev.cookieduels.arena.ArenaListener;
import dev.cookieduels.arena.ArenaManager;
import dev.cookieduels.command.*;
import dev.cookieduels.duel.DuelRequestManager;
import dev.cookieduels.gui.MenuListener;
import dev.cookieduels.kit.EditSessionManager;
import dev.cookieduels.kit.KitManager;
import dev.cookieduels.kit.LayoutManager;
import dev.cookieduels.match.MatchListener;
import dev.cookieduels.match.MatchManager;
import dev.cookieduels.match.SummaryManager;
import dev.cookieduels.combat.CombatManager;
import dev.cookieduels.hud.ScoreboardManager;
import dev.cookieduels.mechanics.BowBoostListener;
import dev.cookieduels.mechanics.ShieldStunListener;
import dev.cookieduels.party.PartyManager;
import dev.cookieduels.queue.QueueManager;
import dev.cookieduels.rank.EloManager;
import dev.cookieduels.spectate.SpectateManager;
import dev.cookieduels.stats.StatsManager;
import dev.cookieduels.storage.Database;
import dev.cookieduels.storage.RestoreManager;
import dev.cookieduels.tournament.TournamentManager;
import dev.cookieduels.util.Ser;
import dev.cookieduels.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class CookieDuelsPlugin extends JavaPlugin {
    private Database db;
    private RestoreManager restore;
    private KitManager kits;
    private LayoutManager layouts;
    private EditSessionManager edits;
    private ArenaManager arenas;
    private MatchManager matches;
    private SummaryManager summaries;
    private StatsManager stats;
    private PartyManager parties;
    private DuelRequestManager requests;
    private SpectateManager spectate;
    private EloManager elo;
    private QueueManager queue;
    private TournamentManager tournaments;
    private CombatManager combat;
    private ScoreboardManager scoreboard;

    @Override
    public void onEnable() {
        migrateOldDataFolder();
        saveDefaultConfig();
        Text.setPrefix(getConfig().getString("prefix", ""));
        Text.setName(getConfig().getString("name", "CookieDuels"));
        getDataFolder().mkdirs();

        db = new Database(getLogger());
        db.init(new java.io.File(getDataFolder(), "duels.db"));
        restore = new RestoreManager(this);
        layouts = new LayoutManager(this);
        kits = new KitManager(this);
        arenas = new ArenaManager(this);
        kits.load();
        arenas.load();
        edits = new EditSessionManager(this);
        matches = new MatchManager(this);
        summaries = new SummaryManager(this);
        stats = new StatsManager(this);
        elo = new EloManager(this);
        parties = new PartyManager(this);
        requests = new DuelRequestManager(this);
        spectate = new SpectateManager(this);
        tournaments = new TournamentManager(this);
        queue = new QueueManager(this);
        combat = new CombatManager(this);
        scoreboard = new ScoreboardManager(this);
        scoreboard.start();

        var pm = Bukkit.getPluginManager();
        pm.registerEvents(new MenuListener(), this);
        pm.registerEvents(new MatchListener(this), this);
        pm.registerEvents(new ArenaListener(this), this);
        pm.registerEvents(new BowBoostListener(this), this);
        pm.registerEvents(new ShieldStunListener(this), this);
        pm.registerEvents(combat, this);

        register("duel", new DuelCommand(this));
        register("forfeit", new ForfeitCommand(this));
        register("kit", new KitCommand(this));
        register("layout", new LayoutCommand(this));
        register("arena", new ArenaCommand(this));
        register("party", new PartyCommand(this));
        register("spectate", new SpectateCommand(this));
        register("stats", new StatsCommand(this));
        register("duels", new DuelsCommand(this));
        register("queue", new QueueCommand(this));
        register("tournament", new TournamentCommand(this));
        register("leaderboard", new LeaderboardCommand(this));

        // /reload or late enable: pick up players already online.
        for (Player p : Bukkit.getOnlinePlayers()) {
            layouts.load(p.getUniqueId());
            restore.restorePending(p);
        }
        getLogger().info("Loaded " + kits.all().size() + " kits and " + arenas.all().size() + " arenas.");
    }

    /** v1.0.0 was called "Duels": carry its kits, stats and arenas over to plugins/CookieDuels. */
    private void migrateOldDataFolder() {
        java.io.File old = new java.io.File(getDataFolder().getParentFile(), "Duels");
        if (getDataFolder().exists() || !new java.io.File(old, "duels.db").exists()) return;
        if (old.renameTo(getDataFolder())) getLogger().info("Migrated data from plugins/Duels to plugins/" + getDataFolder().getName());
        else getLogger().warning("Found plugins/Duels but could not move it - copy it to plugins/" + getDataFolder().getName() + " manually.");
    }

    private void register(String name, TabExecutor exec) {
        PluginCommand cmd = getCommand(name);
        if (cmd == null) throw new IllegalStateException("Command missing from plugin.yml: " + name);
        cmd.setExecutor(exec);
        cmd.setTabCompleter(exec);
    }

    @Override
    public void onDisable() {
        if (scoreboard != null) scoreboard.shutdown();
        if (matches != null) matches.shutdown();
        if (spectate != null) spectate.shutdown();
        if (edits != null) edits.shutdown();
        if (combat != null) combat.clear();
        if (db != null) db.close();
    }

    public void reload() {
        reloadConfig();
        Text.setPrefix(getConfig().getString("prefix", ""));
        Text.setName(getConfig().getString("name", "CookieDuels"));
    }

    /** In a match, editing a kit/layout, or spectating. */
    public boolean isBusy(Player p) {
        return matches.get(p) != null || edits.inSession(p) || spectate.isSpectating(p);
    }

    public Location lobby() { return Ser.loc(getConfig().getString("lobby", "")); }

    public void setLobby(Location l) {
        getConfig().set("lobby", Ser.loc(l));
        saveConfig();
    }

    public Database db() { return db; }
    public RestoreManager restore() { return restore; }
    public KitManager kits() { return kits; }
    public LayoutManager layouts() { return layouts; }
    public EditSessionManager edits() { return edits; }
    public ArenaManager arenas() { return arenas; }
    public MatchManager matches() { return matches; }
    public SummaryManager summaries() { return summaries; }
    public StatsManager stats() { return stats; }
    public PartyManager parties() { return parties; }
    public DuelRequestManager requests() { return requests; }
    public SpectateManager spectate() { return spectate; }
    public EloManager elo() { return elo; }
    public QueueManager queue() { return queue; }
    public TournamentManager tournaments() { return tournaments; }
    public CombatManager combat() { return combat; }
    public ScoreboardManager scoreboard() { return scoreboard; }
}
