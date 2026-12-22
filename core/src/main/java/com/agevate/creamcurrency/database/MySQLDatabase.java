package com.agevate.creamcurrency.database;

import com.agevate.creamcurrency.CreamCurrency;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.sql.Connection;
import java.sql.SQLException;
import org.bukkit.configuration.ConfigurationSection;

public final class MySQLDatabase implements Database {
    private final HikariDataSource dataSource;

    public MySQLDatabase(CreamCurrency plugin) {
        ConfigurationSection config = plugin.getConfig().getConfigurationSection("database.mysql");
        HikariConfig hikari = new HikariConfig();
        hikari.setPoolName("CreamCurrency-MySQL");
        String host = config.getString("host", "localhost");
        int port = config.getInt("port", 3306);
        String database = config.getString("database", "creamcurrency");
        boolean useSSL = config.getBoolean("ssl", false);
        hikari.setJdbcUrl("jdbc:mysql://" + host + ":" + port + "/" + database
                + "?useSSL=" + useSSL
                + "&autoReconnect=true&useUnicode=true&characterEncoding=utf8"
                + "&useServerPrepStmts=true&rewriteBatchedStatements=true");
        hikari.setUsername(config.getString("username", "root"));
        hikari.setPassword(config.getString("password", ""));
        hikari.setMaximumPoolSize(config.getInt("pool-size", 10));
        hikari.setMinimumIdle(2);
        hikari.setMaxLifetime(1_800_000L);
        hikari.setIdleTimeout(600_000L);
        hikari.setConnectionTimeout(30_000L);
        hikari.setLeakDetectionThreshold(60_000L);
        hikari.addDataSourceProperty("cachePrepStmts", "true");
        hikari.addDataSourceProperty("prepStmtCacheSize", "500");
        hikari.addDataSourceProperty("prepStmtCacheSqlLimit", "2048");
        hikari.addDataSourceProperty("useServerPrepStmts", "true");
        hikari.addDataSourceProperty("cacheResultSetMetadata", "true");
        hikari.addDataSourceProperty("cacheServerConfiguration", "true");
        hikari.addDataSourceProperty("elideSetAutoCommits", "true");
        hikari.addDataSourceProperty("maintainTimeStats", "false");
        this.dataSource = new HikariDataSource(hikari);
    }

    @Override
    public Connection getConnection() throws SQLException {
        return this.dataSource.getConnection();
    }

    @Override
    public void close() {
        if (!this.dataSource.isClosed()) {
            this.dataSource.close();
        }
    }
}
