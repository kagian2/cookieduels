package dev.cookieduels.stats;

import dev.cookieduels.CookieDuelsPlugin;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public final class StatsManager {
    public record Stat(int wins, int losses, int kills, int deaths, int streak, int best) {
        public static final Stat EMPTY = new Stat(0, 0, 0, 0, 0, 0);

        public Stat plus(Stat o) {
            return new Stat(wins + o.wins, losses + o.losses, kills + o.kills, deaths + o.deaths, 0, Math.max(best, o.best));
        }
    }

    private final CookieDuelsPlugin pl;

    public StatsManager(CookieDuelsPlugin pl) { this.pl = pl; }

    public void record(UUID id, String kit, boolean won, int kills, int deaths) {
        pl.db().update(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO stats(uuid, kit, wins, losses, kills, deaths, streak, best) VALUES(?,?,?,?,?,?,?,?) " +
                    "ON CONFLICT(uuid, kit) DO UPDATE SET wins = wins + excluded.wins, losses = losses + excluded.losses, " +
                    "kills = kills + excluded.kills, deaths = deaths + excluded.deaths, " +
                    "streak = CASE WHEN excluded.wins > 0 THEN streak + 1 ELSE 0 END, " +
                    "best = MAX(best, CASE WHEN excluded.wins > 0 THEN streak + 1 ELSE 0 END)")) {
                ps.setString(1, id.toString());
                ps.setString(2, kit);
                ps.setInt(3, won ? 1 : 0);
                ps.setInt(4, won ? 0 : 1);
                ps.setInt(5, kills);
                ps.setInt(6, deaths);
                ps.setInt(7, won ? 1 : 0);
                ps.setInt(8, won ? 1 : 0);
                ps.executeUpdate();
            }
        });
    }

    /** kit name -> stats. */
    public CompletableFuture<Map<String, Stat>> load(UUID id) {
        return pl.db().query(c -> {
            Map<String, Stat> out = new LinkedHashMap<>();
            try (PreparedStatement ps = c.prepareStatement("SELECT kit, wins, losses, kills, deaths, streak, best FROM stats WHERE uuid = ?")) {
                ps.setString(1, id.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        out.put(rs.getString(1).toLowerCase(), new Stat(rs.getInt(2), rs.getInt(3), rs.getInt(4), rs.getInt(5), rs.getInt(6), rs.getInt(7)));
                    }
                }
            }
            return out;
        });
    }
}
