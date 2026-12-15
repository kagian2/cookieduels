package dev.cookieduels.storage;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.concurrent.*;
import java.util.logging.Level;
import java.util.logging.Logger;

/** SQLite connection that is only ever touched from one background thread. */
public final class Database {
    @FunctionalInterface
    public interface SqlFunction<T> { T apply(Connection c) throws SQLException; }

    @FunctionalInterface
    public interface SqlConsumer { void accept(Connection c) throws SQLException; }

    private final Logger log;
    private final ExecutorService exec = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "Duels-DB");
        t.setDaemon(true);
        return t;
    });
    private Connection conn;

    public Database(Logger log) { this.log = log; }

    public void init(File file) {
        CompletableFuture.runAsync(() -> {
            try {
                Class.forName("org.sqlite.JDBC");
                conn = DriverManager.getConnection("jdbc:sqlite:" + file.getAbsolutePath());
                try (Statement s = conn.createStatement()) {
                    s.execute("PRAGMA journal_mode=WAL");
                    s.execute("PRAGMA synchronous=NORMAL");
                    s.execute("CREATE TABLE IF NOT EXISTS kits(name TEXT PRIMARY KEY, display TEXT, icon BLOB, contents BLOB, effects TEXT, rules TEXT, counter BLOB, enabled INTEGER, sort INTEGER)");
                    s.execute("CREATE TABLE IF NOT EXISTS layouts(uuid TEXT, kit TEXT, contents BLOB, PRIMARY KEY(uuid, kit))");
                    s.execute("CREATE TABLE IF NOT EXISTS stats(uuid TEXT, kit TEXT, wins INTEGER, losses INTEGER, kills INTEGER, deaths INTEGER, streak INTEGER, best INTEGER, PRIMARY KEY(uuid, kit))");
                    s.execute("CREATE TABLE IF NOT EXISTS restores(uuid TEXT PRIMARY KEY, data BLOB)");
                }
            } catch (Exception e) {
                throw new CompletionException(e);
            }
        }, exec).join();
    }

    public <T> CompletableFuture<T> query(SqlFunction<T> fn) {
        CompletableFuture<T> f = CompletableFuture.supplyAsync(() -> {
            try {
                return fn.apply(conn);
            } catch (SQLException e) {
                throw new CompletionException(e);
            }
        }, exec);
        f.exceptionally(t -> { log.log(Level.SEVERE, "Database error", t); return null; });
        return f;
    }

    public CompletableFuture<Void> update(SqlConsumer fn) {
        return query(c -> { fn.accept(c); return null; });
    }

    public void close() {
        exec.shutdown();
        try {
            if (!exec.awaitTermination(15, TimeUnit.SECONDS)) log.warning("Database writes did not finish in time");
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
        try {
            if (conn != null) conn.close();
        } catch (SQLException e) {
            log.log(Level.WARNING, "Closing database", e);
        }
    }
}
