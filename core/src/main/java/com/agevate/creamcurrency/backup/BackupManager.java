package com.agevate.creamcurrency.backup;

import com.agevate.creamcurrency.CreamCurrency;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Comparator;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public final class BackupManager {
    private static final DateTimeFormatter FILE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");
    private static final DateTimeFormatter HEADER_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final CreamCurrency plugin;
    private final Path backupDirectory;
    private final boolean enabled;
    private final int intervalMinutes;
    private final int maxBackups;
    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "CreamCurrency-Backup");
        t.setDaemon(true);
        return t;
    });
    private ScheduledTask scheduledTask;

    public BackupManager(CreamCurrency plugin) {
        this.plugin = plugin;
        this.backupDirectory = plugin.getDataFolder().toPath().resolve("backups");
        this.enabled = plugin.getConfig().getBoolean("backup.enabled", true);
        int configuredInterval = plugin.getConfig().getInt("backup.interval-minutes", 30);
        if (configuredInterval < 1) {
            configuredInterval = 1;
            plugin.getLogger().warning("Backup interval cannot be less than 1 minute. Set to 1.");
        }
        this.intervalMinutes = configuredInterval;
        this.maxBackups = plugin.getConfig().getInt("backup.max-backups", 48);
        try {
            Files.createDirectories(this.backupDirectory);
        } catch (IOException e) {
            plugin.getLogger().warning("Could not create backups directory: " + e.getMessage());
        }
        if (this.enabled) {
            startScheduler();
        }
    }

    private void startScheduler() {
        this.scheduledTask = this.plugin.getServer().getAsyncScheduler().runAtFixedRate(
                this.plugin,
                task -> {
                    this.plugin.getLogger().info("Auto backup starting...");
                    performBackup().thenAccept(result -> {
                        if (result != null) {
                            this.plugin.getLogger().info("Auto backup completed: " + result.getFileName());
                        } else {
                            this.plugin.getLogger().warning("Auto backup failed!");
                        }
                    });
                },
                this.intervalMinutes,
                this.intervalMinutes,
                TimeUnit.MINUTES
        );
        this.plugin.getLogger().info("Auto backup scheduled every " + this.intervalMinutes + " minutes.");
    }

    public CompletableFuture<Path> performBackup() {
        return CompletableFuture.supplyAsync(() -> {
            try {
                String timestamp = LocalDateTime.now().format(FILE_FORMAT);
                Path zipFile = this.backupDirectory.resolve("backup-" + timestamp + ".zip");
                if (this.plugin.getConfig().getString("database.type", "SQLITE").equalsIgnoreCase("SQLITE")) {
                    backupSQLite(zipFile);
                } else {
                    backupMySQL(zipFile, timestamp);
                }
                cleanOldBackups();
                return zipFile;
            } catch (Exception e) {
                this.plugin.getLogger().log(Level.SEVERE, "Backup failed!", e);
                return null;
            }
        }, this.executor);
    }

    private void backupSQLite(Path zipFile) throws SQLException, IOException {
        Path dbFile = this.plugin.getDataFolder().toPath().resolve("database.db");
        if (!Files.exists(dbFile)) {
            this.plugin.getLogger().warning("SQLite database file not found: " + dbFile);
            return;
        }
        try (Connection conn = this.plugin.getDatabase().getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute("PRAGMA wal_checkpoint(TRUNCATE)");
        }
        zipSingleFile(zipFile, dbFile, "database.db");
    }

    private void backupMySQL(Path zipFile, String timestamp) throws SQLException, IOException {
        String sqlFileName = "backup-" + timestamp + ".sql";
        Path tempSqlFile = this.backupDirectory.resolve(sqlFileName);
        try {
            try (Connection conn = this.plugin.getDatabase().getConnection();
                 BufferedWriter writer = Files.newBufferedWriter(tempSqlFile)) {
                writer.write("-- CreamCurrency MySQL Backup\n-- Generated: " + LocalDateTime.now().format(HEADER_FORMAT) + "\n\n");
                dumpTable(conn, writer, "cream_balances");
                dumpTable(conn, writer, "cream_player_settings");
            }
            zipSingleFile(zipFile, tempSqlFile, sqlFileName);
        } finally {
            Files.deleteIfExists(tempSqlFile);
        }
    }

    private void dumpTable(Connection conn, BufferedWriter writer, String tableName) throws SQLException, IOException {
        writer.write("-- Table: " + tableName + "\n");
        DatabaseMetaData meta = conn.getMetaData();
        boolean hasColumns;
        try (ResultSet cols = meta.getColumns(null, null, tableName, null)) {
            hasColumns = cols.next();
        }
        if (!hasColumns) {
            writer.write("-- Table not found or empty schema: " + tableName + "\n\n");
            return;
        }
        writer.write("DELETE FROM " + tableName + ";\n");
        try (PreparedStatement stmt = conn.prepareStatement("SELECT * FROM " + tableName);
             ResultSet rs = stmt.executeQuery()) {
            ResultSetMetaData rsMeta = rs.getMetaData();
            int colCount = rsMeta.getColumnCount();
            while (rs.next()) {
                StringBuilder sb = new StringBuilder("INSERT INTO ").append(tableName).append(" (");
                for (int i = 1; i <= colCount; i++) {
                    if (i > 1) sb.append(", ");
                    sb.append(rsMeta.getColumnName(i));
                }
                sb.append(") VALUES (");
                for (int i = 1; i <= colCount; i++) {
                    if (i > 1) sb.append(", ");
                    Object value = rs.getObject(i);
                    if (value == null) {
                        sb.append("NULL");
                    } else if (value instanceof Number) {
                        sb.append(value);
                    } else if (value instanceof Boolean b) {
                        sb.append(b ? 1 : 0);
                    } else {
                        sb.append('\'').append(value.toString().replace("'", "''")).append('\'');
                    }
                }
                sb.append(");\n");
                writer.write(sb.toString());
            }
        }
        writer.newLine();
    }

    private void zipSingleFile(Path zipFile, Path source, String entryName) throws IOException {
        try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(zipFile.toFile()));
             InputStream is = Files.newInputStream(source)) {
            zos.setLevel(9);
            zos.putNextEntry(new ZipEntry(entryName));
            is.transferTo(zos);
            zos.closeEntry();
        }
    }

    private void cleanOldBackups() {
        try {
            File[] files = this.backupDirectory.toFile().listFiles(
                    (dir, name) -> name.startsWith("backup-") && name.endsWith(".zip"));
            if (files == null || files.length <= this.maxBackups) {
                return;
            }
            Arrays.sort(files, Comparator.comparingLong(File::lastModified));
            int toDelete = files.length - this.maxBackups;
            for (int i = 0; i < toDelete; i++) {
                if (files[i].delete()) {
                    this.plugin.getLogger().info("Deleted old backup: " + files[i].getName());
                } else {
                    this.plugin.getLogger().warning("Could not delete old backup: " + files[i].getName());
                }
            }
        } catch (Exception e) {
            this.plugin.getLogger().log(Level.WARNING, "Error cleaning old backups", e);
        }
    }

    public void shutdown() {
        if (this.scheduledTask != null) {
            this.scheduledTask.cancel();
        }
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

    public boolean isEnabled() {
        return this.enabled;
    }
}
