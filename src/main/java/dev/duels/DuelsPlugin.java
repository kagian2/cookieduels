package dev.duels;

import dev.duels.arena.ArenaListener;
import dev.duels.arena.ArenaManager;
import dev.duels.command.*;
import dev.duels.duel.DuelRequestManager;
import dev.duels.gui.MenuListener;
import dev.duels.kit.EditSessionManager;
import dev.duels.kit.KitManager;
import dev.duels.kit.LayoutManager;
import dev.duels.match.MatchListener;
import dev.duels.match.MatchManager;
import dev.duels.match.SummaryManager;
import dev.duels.mechanics.BowBoostListener;
import dev.duels.mechanics.ShieldStunListener;
import dev.duels.party.PartyManager;
import dev.duels.spectate.SpectateManager;
import dev.duels.stats.StatsManager;
import dev.duels.storage.Database;
import dev.duels.storage.RestoreManager;
import dev.duels.util.Ser;
import dev.duels.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class DuelsPlugin extends JavaPlugin {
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

    @Override
    public void onEnable() {
        saveDefaultConfig();
        Text.setPrefix(getConfig().getString("prefix", ""));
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
        parties = new PartyManager(this);
        requests = new DuelRequestManager(this);
        spectate = new SpectateManager(this);

        var pm = Bukkit.getPluginManager();
        pm.registerEvents(new MenuListener(), this);
        pm.registerEvents(new MatchListener(this), this);
        pm.registerEvents(new ArenaListener(this), this);
        pm.registerEvents(new BowBoostListener(this), this);
        pm.registerEvents(new ShieldStunListener(this), this);

        register("duel", new DuelCommand(this));
        register("forfeit", new ForfeitCommand(this));
        register("kit", new KitCommand(this));
        register("layout", new LayoutCommand(this));
        register("arena", new ArenaCommand(this));
        register("party", new PartyCommand(this));
        register("spectate", new SpectateCommand(this));
        register("stats", new StatsCommand(this));
        register("duels", new DuelsCommand(this));

        // /reload or late enable: pick up players already online.
        for (Player p : Bukkit.getOnlinePlayers()) {
            layouts.load(p.getUniqueId());
            restore.restorePending(p);
        }
        getLogger().info("Loaded " + kits.all().size() + " kits and " + arenas.all().size() + " arenas.");
    }

    private void register(String name, TabExecutor exec) {
        PluginCommand cmd = getCommand(name);
        if (cmd == null) throw new IllegalStateException("Command missing from plugin.yml: " + name);
        cmd.setExecutor(exec);
        cmd.setTabCompleter(exec);
    }

    @Override
    public void onDisable() {
        if (matches != null) matches.shutdown();
        if (spectate != null) spectate.shutdown();
        if (edits != null) edits.shutdown();
        if (db != null) db.close();
    }

    public void reload() {
        reloadConfig();
        Text.setPrefix(getConfig().getString("prefix", ""));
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
}
