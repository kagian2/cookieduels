package dev.cookieduels.rank;

import dev.cookieduels.CookieDuelsPlugin;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Per-kit Elo ratings for ranked duels, stored in the {@code elo} table.
 * A small in-memory cache keeps the current rating available synchronously for the scoreboard.
 */
public final class EloManager {
    public record Entry(UUID uuid, String name, int rating, int games) {}

    private final CookieDuelsPlugin pl;
    private final int start;
    private final int k;
    /** uuid+kit -> rating, warmed as players are rated or looked up. */
    private final Map<String, Integer> cache = new ConcurrentHashMap<>();

    public EloManager(CookieDuelsPlugin pl) {
        this.pl = pl;
        this.start = pl.getConfig().getInt("ranked.start-rating", 1000);
        this.k = pl.getConfig().getInt("ranked.k-factor", 32);
        pl.db().update(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "CREATE TABLE IF NOT EXISTS elo(uuid TEXT, kit TEXT, rating INTEGER, games INTEGER, PRIMARY KEY(uuid, kit))")) {
                ps.executeUpdate();
            }
        });
    }

    public int startRating() { return start; }

    private static String ck(UUID u, String kit) { return u + "|" + kit.toLowerCase(Locale.ROOT); }

    /** Cached rating if known, otherwise the starting rating (and an async warm-up is kicked off). */
    public int cached(UUID u, String kit) {
        Integer v = cache.get(ck(u, kit));
        if (v != null) return v;
        rating(u, kit); // warm cache
        return start;
    }

    public CompletableFuture<Integer> rating(UUID u, String kit) {
        return pl.db().query(c -> {
            try (PreparedStatement ps = c.prepareStatement("SELECT rating FROM elo WHERE uuid = ? AND kit = ?")) {
                ps.setString(1, u.toString());
                ps.setString(2, kit.toLowerCase(Locale.ROOT));
                try (ResultSet rs = ps.executeQuery()) {
                    int r = rs.next() ? rs.getInt(1) : start;
                    cache.put(ck(u, kit), r);
                    return r;
                }
            }
        });
    }

    /** Applies one ranked 1v1 result, updating both ratings. Returns the winner's and loser's new ratings. */
    public CompletableFuture<int[]> recordMatch(UUID winner, UUID loser, String kit) {
        String k2 = kit.toLowerCase(Locale.ROOT);
        return pl.db().query(c -> {
            int rw = read(c, winner, k2), rl = read(c, loser, k2);
            double expW = 1.0 / (1.0 + Math.pow(10.0, (rl - rw) / 400.0));
            int nw = rw + (int) Math.round(k * (1.0 - expW));
            int nl = rl + (int) Math.round(k * (0.0 - (1.0 - expW)));
            if (nl < 0) nl = 0;
            write(c, winner, k2, nw);
            write(c, loser, k2, nl);
            cache.put(ck(winner, kit), nw);
            cache.put(ck(loser, kit), nl);
            return new int[]{nw, nl, nw - rw, nl - rl};
        });
    }

    private int read(java.sql.Connection c, UUID u, String kit) throws java.sql.SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT rating FROM elo WHERE uuid = ? AND kit = ?")) {
            ps.setString(1, u.toString());
            ps.setString(2, kit);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? rs.getInt(1) : start; }
        }
    }

    private void write(java.sql.Connection c, UUID u, String kit, int rating) throws java.sql.SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO elo(uuid, kit, rating, games) VALUES(?,?,?,1) " +
                "ON CONFLICT(uuid, kit) DO UPDATE SET rating = excluded.rating, games = games + 1")) {
            ps.setString(1, u.toString());
            ps.setString(2, kit);
            ps.setInt(3, rating);
            ps.executeUpdate();
        }
    }

    public CompletableFuture<List<Entry>> top(String kit, int limit) {
        return pl.db().query(c -> {
            List<Entry> out = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT uuid, rating, games FROM elo WHERE kit = ? ORDER BY rating DESC LIMIT ?")) {
                ps.setString(1, kit.toLowerCase(Locale.ROOT));
                ps.setInt(2, limit);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        UUID u = UUID.fromString(rs.getString(1));
                        String name = org.bukkit.Bukkit.getOfflinePlayer(u).getName();
                        out.add(new Entry(u, name == null ? "?" : name, rs.getInt(2), rs.getInt(3)));
                    }
                }
            }
            return out;
        });
    }

    /** A MiniMessage-coloured tier label for a rating, MCTiers-style HT/LT ladder. */
    public static String tier(int rating) {
        if (rating >= 1400) return "<gradient:#FFD700:#FF8C00><b>HT1</b></gradient>";
        if (rating >= 1320) return "<gold>LT1</gold>";
        if (rating >= 1240) return "<yellow>HT2</yellow>";
        if (rating >= 1170) return "<yellow>LT2</yellow>";
        if (rating >= 1100) return "<green>HT3</green>";
        if (rating >= 1040) return "<green>LT3</green>";
        if (rating >= 980) return "<aqua>HT4</aqua>";
        if (rating >= 930) return "<aqua>LT4</aqua>";
        if (rating >= 880) return "<gray>HT5</gray>";
        return "<dark_gray>LT5</dark_gray>";
    }

    public static String tierName(int rating) {
        return org.bukkit.ChatColor.stripColor(dev.cookieduels.util.Text.plainMm(tier(rating)));
    }

    public void forget(UUID u) { cache.keySet().removeIf(key -> key.startsWith(u.toString() + "|")); }
}
