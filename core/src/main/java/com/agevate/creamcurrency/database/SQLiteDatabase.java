package com.agevate.creamcurrency.database;

import com.agevate.creamcurrency.CreamCurrency;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.io.File;
import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.logging.Level;

public final class SQLiteDatabase implements Database {
    private final HikariDataSource dataSource;

    public SQLiteDatabase(CreamCurrency plugin) {
        File dataFile = new File(plugin.getDataFolder(), "database.db");
        if (!dataFile.getParentFile().exists()) {
            dataFile.getParentFile().mkdirs();
        }
        try {
            dataFile.createNewFile();
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "Could not create database file!", e);
        }
        HikariConfig config = new HikariConfig();
        config.setPoolName("CreamCurrency-SQLite");
        config.setDriverClassName("org.sqlite.JDBC");
        config.setJdbcUrl("jdbc:sqlite:" + dataFile.getAbsolutePath());
        config.addDataSourceProperty("journal_mode", "WAL");
        config.addDataSourceProperty("synchronous", "NORMAL");
        config.addDataSourceProperty("busy_timeout", "5000");
        config.addDataSourceProperty("cache_size", "10000");
        config.addDataSourceProperty("temp_store", "MEMORY");
        // Small pool avoids SQLITE_BUSY write contention under concurrent Folia tasks.
        config.setMaximumPoolSize(4);
        config.setMinimumIdle(1);
        config.setMaxLifetime(1_800_000L);
        config.setIdleTimeout(600_000L);
        config.setConnectionTimeout(30_000L);
        this.dataSource = new HikariDataSource(config);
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
