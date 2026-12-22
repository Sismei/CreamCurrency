package com.agevate.creamcurrency.logging;

import com.agevate.creamcurrency.CreamCurrency;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public final class TransactionLogger {
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final CreamCurrency plugin;
    private final Path logDirectory;
    private final boolean enabled;
    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "CreamCurrency-Logger");
        t.setDaemon(true);
        return t;
    });

    public TransactionLogger(CreamCurrency plugin) {
        this.plugin = plugin;
        this.logDirectory = plugin.getDataFolder().toPath().resolve("logs");
        this.enabled = plugin.getConfig().getBoolean("logging.enabled", true);
        try {
            Files.createDirectories(this.logDirectory);
        } catch (IOException e) {
            plugin.getLogger().warning("Could not create logs directory: " + e.getMessage());
        }
    }

    public void logPayment(UUID sender, String senderName, UUID receiver, String receiverName, String currencyId, double amount) {
        log("pay", String.format("[PAY] %s (%s) -> %s (%s) | Currency: %s | Amount: %.2f",
                senderName, sender, receiverName, receiver, currencyId, amount));
    }

    public void logAdminGive(String adminName, UUID target, String targetName, String currencyId, double amount, double newBalance) {
        log("admin", String.format("[ADMIN-GIVE] %s gave %.2f %s to %s (%s) | New Balance: %.2f",
                adminName, amount, currencyId, targetName, target, newBalance));
    }

    public void logAdminSet(String adminName, UUID target, String targetName, String currencyId, double oldBalance, double newBalance) {
        log("admin", String.format("[ADMIN-SET] %s set %s's (%s) %s balance from %.2f to %.2f",
                adminName, targetName, target, currencyId, oldBalance, newBalance));
    }

    public void logAdminRemove(String adminName, UUID target, String targetName, String currencyId, double amount, double newBalance) {
        log("admin", String.format("[ADMIN-REMOVE] %s removed %.2f %s from %s (%s) | New Balance: %.2f",
                adminName, amount, currencyId, targetName, target, newBalance));
    }

    public void logVaultTransaction(String type, UUID player, String playerName, double amount, double newBalance) {
        log("api", String.format("[VAULT-%s] %s (%s) | Amount: %.2f | New Balance: %.2f",
                type, playerName, player, amount, newBalance));
    }

    private void log(String category, String message) {
        if (!this.enabled) {
            return;
        }
        this.executor.submit(() -> {
            try {
                LocalDateTime now = LocalDateTime.now();
                Path categoryDir = this.logDirectory.resolve(category);
                Files.createDirectories(categoryDir);
                Path logFile = categoryDir.resolve(category + "-" + now.format(DATE_FORMAT) + ".log");
                String line = String.format("[%s] %s%n", now.format(TIME_FORMAT), message);
                Files.writeString(logFile, line, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (IOException e) {
                this.plugin.getLogger().warning("Failed to write to transaction log (" + category + "): " + e.getMessage());
            }
        });
    }

    public void shutdown() {
        this.executor.shutdown();
        try {
            if (!this.executor.awaitTermination(5L, TimeUnit.SECONDS)) {
                this.executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            this.executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
