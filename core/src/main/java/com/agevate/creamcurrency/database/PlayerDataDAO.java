package com.agevate.creamcurrency.database;

import com.agevate.creamcurrency.CreamCurrency;
import com.agevate.creamcurrency.api.TopBalanceEntry;
import com.agevate.creamcurrency.cache.BalanceCache;
import com.agevate.creamcurrency.currency.Currency;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import org.bukkit.Bukkit;

public final class PlayerDataDAO {
    private static final String SQL_CREATE_BALANCES =
            "CREATE TABLE IF NOT EXISTS cream_balances (player_uuid VARCHAR(36) NOT NULL, player_name VARCHAR(32), currency_id VARCHAR(32) NOT NULL, balance DOUBLE NOT NULL DEFAULT 0, PRIMARY KEY (player_uuid, currency_id))";
    private static final String SQL_CREATE_SETTINGS =
            "CREATE TABLE IF NOT EXISTS cream_player_settings (player_uuid VARCHAR(36) PRIMARY KEY, payments_disabled BOOLEAN NOT NULL DEFAULT 0)";
    private static final String SQL_CREATE_TOP_INDEX =
            "CREATE INDEX IF NOT EXISTS idx_cream_balances_currency_balance ON cream_balances (currency_id, balance DESC)";
    private static final String SQL_SELECT_BALANCE =
            "SELECT balance FROM cream_balances WHERE player_uuid = ? AND currency_id = ?";
    private static final String SQL_UPDATE_ADD =
            "UPDATE cream_balances SET balance = balance + ?, player_name = COALESCE(?, player_name) WHERE player_uuid = ? AND currency_id = ?";
    private static final String SQL_ATOMIC_REMOVE =
            "UPDATE cream_balances SET balance = balance - ?, player_name = COALESCE(?, player_name) WHERE player_uuid = ? AND currency_id = ? AND balance >= ?";
    private static final String SQL_UPSERT_MYSQL =
            "INSERT INTO cream_balances (player_uuid, player_name, currency_id, balance) VALUES (?, ?, ?, ?) ON DUPLICATE KEY UPDATE balance = VALUES(balance), player_name = COALESCE(VALUES(player_name), player_name)";
    private static final String SQL_UPSERT_SQLITE =
            "INSERT OR REPLACE INTO cream_balances (player_uuid, player_name, currency_id, balance) VALUES (?, ?, ?, ?)";
    private static final String SQL_SELECT_TOP =
            "SELECT player_uuid, player_name, balance FROM cream_balances WHERE currency_id = ? ORDER BY balance DESC LIMIT ? OFFSET ?";
    private static final String SQL_SELECT_TOTAL =
            "SELECT SUM(balance) FROM cream_balances WHERE currency_id = ?";
    private static final String SQL_SELECT_SETTINGS =
            "SELECT payments_disabled FROM cream_player_settings WHERE player_uuid = ?";
    private static final String SQL_UPSERT_SETTINGS_MYSQL =
            "INSERT INTO cream_player_settings (player_uuid, payments_disabled) VALUES (?, ?) ON DUPLICATE KEY UPDATE payments_disabled = VALUES(payments_disabled)";
    private static final String SQL_UPSERT_SETTINGS_SQLITE =
            "INSERT OR REPLACE INTO cream_player_settings (player_uuid, payments_disabled) VALUES (?, ?)";
    private static final long TOP_CACHE_TTL_MS = 60_000L;

    private record CachedTop(List<TopBalanceEntry> entries, long timestamp) {
    }

    private final CreamCurrency plugin;
    private final boolean mysql;
    private final BalanceCache cache = new BalanceCache();
    private final Map<String, CachedTop> topCache = new ConcurrentHashMap<>();
    private final Map<UUID, Boolean> paymentsDisabledCache = new ConcurrentHashMap<>();
    private final ExecutorService executor = Executors.newFixedThreadPool(
            Math.max(4, Runtime.getRuntime().availableProcessors()),
            r -> {
                Thread t = new Thread(r, "CreamCurrency-DB");
                t.setDaemon(true);
                return t;
            }
    );

    public PlayerDataDAO(CreamCurrency plugin) {
        this.plugin = plugin;
        this.mysql = plugin.getConfig().getString("database.type", "SQLITE").equalsIgnoreCase("MYSQL");
        initializeSchema();
    }

    private boolean isCacheEnabled() {
        return this.plugin.getConfig().getBoolean("cache.enabled", true);
    }

    private void initializeSchema() {
        this.executor.submit(() -> {
            try (Connection conn = this.plugin.getDatabase().getConnection()) {
                try (PreparedStatement s = conn.prepareStatement(SQL_CREATE_BALANCES)) {
                    s.executeUpdate();
                }
                try (PreparedStatement s = conn.prepareStatement(SQL_CREATE_SETTINGS)) {
                    s.executeUpdate();
                }
                migratePlayerNameColumn(conn);
                try (PreparedStatement s = conn.prepareStatement(SQL_CREATE_TOP_INDEX)) {
                    s.executeUpdate();
                } catch (SQLException ignored) {
                    // MySQL < 8 / older dialects without IF NOT EXISTS on CREATE INDEX.
                }
            } catch (SQLException e) {
                this.plugin.getLogger().log(Level.SEVERE, "Failed to initialize database tables!", e);
            }
        });
    }

    private void migratePlayerNameColumn(Connection conn) {
        try {
            if (this.mysql) {
                try (PreparedStatement s = conn.prepareStatement("ALTER TABLE cream_balances ADD COLUMN IF NOT EXISTS player_name VARCHAR(32)")) {
                    s.executeUpdate();
                }
            } else {
                try (PreparedStatement check = conn.prepareStatement(
                        "SELECT COUNT(*) AS cnt FROM pragma_table_info('cream_balances') WHERE name='player_name'");
                     ResultSet rs = check.executeQuery()) {
                    if (rs.next() && rs.getInt("cnt") == 0) {
                        try (PreparedStatement alter = conn.prepareStatement("ALTER TABLE cream_balances ADD COLUMN player_name VARCHAR(32)")) {
                            alter.executeUpdate();
                        }
                    }
                }
            }
        } catch (SQLException e) {
            this.plugin.getLogger().log(Level.WARNING, "Could not migrate player_name column (may already exist)", e);
        }
    }

    private double defaultBalance(String currencyId) {
        Currency currency = this.plugin.getCurrencyManager().getCurrency(currencyId);
        return currency != null ? currency.getStartBalance() : 0.0d;
    }

    private void upsertBalance(Connection conn, UUID uuid, String name, String currencyId, double amount) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement(this.mysql ? SQL_UPSERT_MYSQL : SQL_UPSERT_SQLITE)) {
            stmt.setString(1, uuid.toString());
            stmt.setString(2, name);
            stmt.setString(3, currencyId);
            stmt.setDouble(4, amount);
            stmt.executeUpdate();
        }
    }

    private double selectBalance(Connection conn, UUID uuid, String currencyId, double fallback) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement(SQL_SELECT_BALANCE)) {
            stmt.setString(1, uuid.toString());
            stmt.setString(2, currencyId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? rs.getDouble(1) : fallback;
            }
        }
    }

    public CompletableFuture<Double> getBalance(UUID uuid, String currencyId) {
        if (isCacheEnabled()) {
            Double cached = this.cache.get(uuid, currencyId);
            if (cached != null) {
                return CompletableFuture.completedFuture(cached);
            }
        }
        return CompletableFuture.supplyAsync(() -> {
            try (Connection conn = this.plugin.getDatabase().getConnection()) {
                double balance = selectBalance(conn, uuid, currencyId, Double.NaN);
                if (Double.isNaN(balance)) {
                    balance = defaultBalance(currencyId);
                }
                if (isCacheEnabled()) {
                    this.cache.set(uuid, currencyId, balance);
                }
                return balance;
            } catch (SQLException e) {
                this.plugin.getLogger().log(Level.WARNING, "Failed to get balance for " + uuid, e);
                return 0.0d;
            }
        }, this.executor);
    }

    public CompletableFuture<Void> setBalance(UUID uuid, String currencyId, double amount) {
        return setBalance(uuid, null, currencyId, amount);
    }

    public CompletableFuture<Void> setBalance(UUID uuid, String playerName, String currencyId, double amount) {
        if (isCacheEnabled()) {
            this.cache.set(uuid, currencyId, amount);
        }
        String nameToSave = playerName != null ? playerName : Bukkit.getOfflinePlayer(uuid).getName();
        return CompletableFuture.runAsync(() -> {
            try (Connection conn = this.plugin.getDatabase().getConnection()) {
                upsertBalance(conn, uuid, nameToSave, currencyId, amount);
            } catch (SQLException e) {
                this.plugin.getLogger().log(Level.WARNING, "Failed to set balance for " + uuid, e);
                this.cache.invalidate(uuid, currencyId);
            }
        }, this.executor);
    }

    public CompletableFuture<Double> addBalance(UUID uuid, String currencyId, double amount) {
        String playerName = Bukkit.getOfflinePlayer(uuid).getName();
        return CompletableFuture.supplyAsync(() -> {
            try (Connection conn = this.plugin.getDatabase().getConnection()) {
                int rows;
                try (PreparedStatement update = conn.prepareStatement(SQL_UPDATE_ADD)) {
                    update.setDouble(1, amount);
                    update.setString(2, playerName);
                    update.setString(3, uuid.toString());
                    update.setString(4, currencyId);
                    rows = update.executeUpdate();
                }
                double newBalance;
                if (rows == 0) {
                    newBalance = defaultBalance(currencyId) + amount;
                    upsertBalance(conn, uuid, playerName, currencyId, newBalance);
                } else {
                    newBalance = selectBalance(conn, uuid, currencyId, -1.0d);
                }
                if (newBalance >= 0.0d && isCacheEnabled()) {
                    this.cache.set(uuid, currencyId, newBalance);
                }
                return newBalance;
            } catch (SQLException e) {
                this.plugin.getLogger().log(Level.WARNING, "Failed atomic add for " + uuid, e);
                this.cache.invalidate(uuid, currencyId);
                return -1.0d;
            }
        }, this.executor);
    }

    public CompletableFuture<Double> removeBalance(UUID uuid, String currencyId, double amount) {
        if (amount < 0.0d) {
            return CompletableFuture.completedFuture(-1.0d);
        }
        String playerName = Bukkit.getOfflinePlayer(uuid).getName();
        return CompletableFuture.supplyAsync(() -> {
            try (Connection conn = this.plugin.getDatabase().getConnection()) {
                int rows;
                // Atomic balance >= amount guard prevents concurrent /pay double-spend.
                try (PreparedStatement update = conn.prepareStatement(SQL_ATOMIC_REMOVE)) {
                    update.setDouble(1, amount);
                    update.setString(2, playerName);
                    update.setString(3, uuid.toString());
                    update.setString(4, currencyId);
                    update.setDouble(5, amount);
                    rows = update.executeUpdate();
                }
                if (rows > 0) {
                    double newBalance = selectBalance(conn, uuid, currencyId, -1.0d);
                    if (newBalance >= 0.0d && isCacheEnabled()) {
                        this.cache.set(uuid, currencyId, newBalance);
                    }
                    return newBalance;
                }
                // No row updated: either insufficient funds or player has no DB row yet with a positive start balance.
                double existing = selectBalance(conn, uuid, currencyId, Double.NaN);
                if (!Double.isNaN(existing)) {
                    return -1.0d;
                }
                double start = defaultBalance(currencyId);
                if (start < amount) {
                    return -1.0d;
                }
                double newBalance = start - amount;
                upsertBalance(conn, uuid, playerName, currencyId, newBalance);
                if (isCacheEnabled()) {
                    this.cache.set(uuid, currencyId, newBalance);
                }
                return newBalance;
            } catch (SQLException e) {
                this.plugin.getLogger().log(Level.WARNING, "Failed atomic remove for " + uuid, e);
                this.cache.invalidate(uuid, currencyId);
                return -1.0d;
            }
        }, this.executor);
    }

    public CompletableFuture<List<TopBalanceEntry>> getTopBalancesWithNames(String currencyId, int limit, int offset) {
        String cacheKey = currencyId + ":" + limit + ":" + offset;
        CachedTop cached = this.topCache.get(cacheKey);
        if (cached != null && System.currentTimeMillis() - cached.timestamp() < TOP_CACHE_TTL_MS) {
            return CompletableFuture.completedFuture(cached.entries());
        }
        return CompletableFuture.supplyAsync(() -> {
            List<TopBalanceEntry> topList = new ArrayList<>();
            try (Connection conn = this.plugin.getDatabase().getConnection();
                 PreparedStatement stmt = conn.prepareStatement(SQL_SELECT_TOP)) {
                stmt.setString(1, currencyId);
                stmt.setInt(2, limit);
                stmt.setInt(3, offset);
                try (ResultSet rs = stmt.executeQuery()) {
                    while (rs.next()) {
                        topList.add(new TopBalanceEntry(
                                UUID.fromString(rs.getString("player_uuid")),
                                rs.getString("player_name"),
                                rs.getDouble("balance")
                        ));
                    }
                }
                List<TopBalanceEntry> immutable = List.copyOf(topList);
                this.topCache.put(cacheKey, new CachedTop(immutable, System.currentTimeMillis()));
                return immutable;
            } catch (SQLException e) {
                this.plugin.getLogger().log(Level.WARNING, "Failed to get top balances", e);
                return topList;
            }
        }, this.executor);
    }

    public CompletableFuture<Double> getTotalBalance(String currencyId) {
        return CompletableFuture.supplyAsync(() -> {
            try (Connection conn = this.plugin.getDatabase().getConnection();
                 PreparedStatement stmt = conn.prepareStatement(SQL_SELECT_TOTAL)) {
                stmt.setString(1, currencyId);
                try (ResultSet rs = stmt.executeQuery()) {
                    return rs.next() ? rs.getDouble(1) : 0.0d;
                }
            } catch (SQLException e) {
                this.plugin.getLogger().log(Level.WARNING, "Failed to get total balance for " + currencyId, e);
                return 0.0d;
            }
        }, this.executor);
    }

    public CompletableFuture<Boolean> isPaymentsDisabled(UUID uuid) {
        Boolean cached = this.paymentsDisabledCache.get(uuid);
        if (cached != null) {
            return CompletableFuture.completedFuture(cached);
        }
        return CompletableFuture.supplyAsync(() -> {
            try (Connection conn = this.plugin.getDatabase().getConnection();
                 PreparedStatement stmt = conn.prepareStatement(SQL_SELECT_SETTINGS)) {
                stmt.setString(1, uuid.toString());
                try (ResultSet rs = stmt.executeQuery()) {
                    boolean disabled = rs.next() && rs.getBoolean("payments_disabled");
                    this.paymentsDisabledCache.put(uuid, disabled);
                    return disabled;
                }
            } catch (SQLException e) {
                this.plugin.getLogger().log(Level.WARNING, "Failed to get settings for " + uuid, e);
                return false;
            }
        }, this.executor);
    }

    public CompletableFuture<Boolean> togglePayments(UUID uuid) {
        return isPaymentsDisabled(uuid).thenCompose(current -> {
            boolean newValue = !current;
            this.paymentsDisabledCache.put(uuid, newValue);
            return CompletableFuture.supplyAsync(() -> {
                String sql = this.mysql ? SQL_UPSERT_SETTINGS_MYSQL : SQL_UPSERT_SETTINGS_SQLITE;
                try (Connection conn = this.plugin.getDatabase().getConnection();
                     PreparedStatement stmt = conn.prepareStatement(sql)) {
                    stmt.setString(1, uuid.toString());
                    stmt.setBoolean(2, newValue);
                    stmt.executeUpdate();
                    return newValue;
                } catch (SQLException e) {
                    this.plugin.getLogger().log(Level.WARNING, "Failed to update settings for " + uuid, e);
                    this.paymentsDisabledCache.remove(uuid);
                    return current;
                }
            }, this.executor);
        });
    }

    public BalanceCache getCache() {
        return this.cache;
    }

    public void clearCaches() {
        this.cache.clear();
        this.topCache.clear();
    }

    public void shutdown() {
        this.executor.shutdown();
        try {
            if (!this.executor.awaitTermination(10L, TimeUnit.SECONDS)) {
                this.executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            this.executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
