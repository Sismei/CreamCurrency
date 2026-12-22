package com.agevate.creamcurrency;

import com.agevate.creamcurrency.api.CreamCurrencyAPI;
import com.agevate.creamcurrency.api.CreamCurrencyService;
import com.agevate.creamcurrency.api.TopBalanceEntry;
import com.agevate.creamcurrency.backup.BackupManager;
import com.agevate.creamcurrency.command.CreamCurrencyCommand;
import com.agevate.creamcurrency.command.CurrencyActions;
import com.agevate.creamcurrency.command.CurrencyCommand;
import com.agevate.creamcurrency.command.DynamicCurrencyCommand;
import com.agevate.creamcurrency.command.MoneyCommand;
import com.agevate.creamcurrency.command.PayCommand;
import com.agevate.creamcurrency.config.CommandConfig;
import com.agevate.creamcurrency.currency.Currency;
import com.agevate.creamcurrency.currency.CurrencyManager;
import com.agevate.creamcurrency.database.Database;
import com.agevate.creamcurrency.database.MySQLDatabase;
import com.agevate.creamcurrency.database.PlayerDataDAO;
import com.agevate.creamcurrency.database.SQLiteDatabase;
import com.agevate.creamcurrency.hook.CreamPlaceholderExpansion;
import com.agevate.creamcurrency.hook.VaultHook;
import com.agevate.creamcurrency.logging.TransactionLogger;
import com.agevate.creamcurrency.utils.PlayerListener;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandMap;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.command.defaults.BukkitCommand;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.server.PluginEnableEvent;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

public final class CreamCurrency extends JavaPlugin implements CreamCurrencyService {
    private static CreamCurrency instance;
    private CurrencyManager currencyManager;
    private CommandConfig commandConfig;
    private Database database;
    private PlayerDataDAO playerDataDAO;
    private VaultHook vaultHook;
    private TransactionLogger transactionLogger;
    private BackupManager backupManager;
    private CurrencyActions actions;

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();
        this.commandConfig = new CommandConfig(this);
        this.currencyManager = new CurrencyManager(this);
        this.currencyManager.loadCurrencies();
        if (!setupDatabase()) {
            return;
        }
        this.playerDataDAO = new PlayerDataDAO(this);
        this.transactionLogger = new TransactionLogger(this);
        this.backupManager = new BackupManager(this);
        this.actions = new CurrencyActions(this);

        CreamCurrencyAPI.register(this);
        getServer().getServicesManager().register(CreamCurrencyService.class, this, this, ServicePriority.Normal);

        if (getServer().getPluginManager().getPlugin("Vault") != null) {
            this.vaultHook = new VaultHook(this);
            getServer().getServicesManager().register(Economy.class, this.vaultHook, this, ServicePriority.Highest);
            getLogger().info("Vault hooked successfully!");
        } else {
            getLogger().warning("Vault not found! Vault support disabled.");
        }

        registerPlaceholderAPI();
        bindCommand("money", new MoneyCommand(this));
        bindCommand("currency", new CurrencyCommand(this));
        bindCommand("creamcurrency", new CreamCurrencyCommand(this));
        bindCommand("pay", new PayCommand(this));
        getServer().getPluginManager().registerEvents(new PlayerListener(this), this);
        registerDynamicCommands();
        getLogger().info("CreamCurrency enabled successfully!");
    }

    @Override
    public void onDisable() {
        CreamCurrencyAPI.unregister();
        getServer().getServicesManager().unregisterAll(this);
        if (this.backupManager != null) {
            this.backupManager.shutdown();
        }
        if (this.transactionLogger != null) {
            this.transactionLogger.shutdown();
        }
        if (this.playerDataDAO != null) {
            this.playerDataDAO.shutdown();
        }
        if (this.database != null) {
            this.database.close();
        }
        getLogger().info("CreamCurrency disabled.");
    }

    private boolean setupDatabase() {
        String type = getConfig().getString("database.type", "SQLITE");
        this.database = type.equalsIgnoreCase("MYSQL") ? new MySQLDatabase(this) : new SQLiteDatabase(this);
        try {
            this.database.getConnection().close();
            getLogger().info("Database connected successfully (" + type + ")");
            return true;
        } catch (Exception e) {
            getLogger().severe("Failed to connect to database!");
            e.printStackTrace();
            getServer().getPluginManager().disablePlugin(this);
            return false;
        }
    }

    private <T extends CommandExecutor & TabCompleter> void bindCommand(String name, T handler) {
        PluginCommand cmd = getCommand(name);
        if (cmd != null) {
            cmd.setExecutor(handler);
            cmd.setTabCompleter(handler);
        }
    }

    private void registerPlaceholderAPI() {
        if (getServer().getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            new CreamPlaceholderExpansion(this).register();
            getLogger().info("PlaceholderAPI hooked successfully!");
        } else if (getServer().getPluginManager().getPlugin("PlaceholderAPI") != null) {
            getLogger().info("PlaceholderAPI detected but not enabled yet. Hook will be registered when it enables.");
            getServer().getPluginManager().registerEvents(new Listener() {
                @EventHandler
                public void onPluginEnable(PluginEnableEvent event) {
                    if (event.getPlugin().getName().equals("PlaceholderAPI")) {
                        new CreamPlaceholderExpansion(CreamCurrency.this).register();
                        CreamCurrency.this.getLogger().info("PlaceholderAPI hooked successfully via PluginEnableEvent!");
                        HandlerList.unregisterAll(this);
                    }
                }
            }, this);
        } else {
            getLogger().warning("PlaceholderAPI not found!");
        }
    }

    public void runForSender(CommandSender sender, Runnable task) {
        if (sender instanceof Player player) {
            player.getScheduler().run(this, scheduledTask -> task.run(), null);
        } else {
            getServer().getGlobalRegionScheduler().run(this, scheduledTask -> task.run());
        }
    }

    private void registerDynamicCommands() {
        CommandMap commandMap = getServer().getCommandMap();
        DynamicCurrencyCommand handler = new DynamicCurrencyCommand(this);
        for (Currency currency : this.currencyManager.getCurrencies().values()) {
            registerDynamicCommand(commandMap, currency.getId(), handler);
            for (String alias : currency.getAliases()) {
                registerDynamicCommand(commandMap, alias, handler);
            }
        }
        getLogger().info("Dynamic currency commands registered.");
    }

    private void registerDynamicCommand(CommandMap commandMap, String name, DynamicCurrencyCommand handler) {
        if (commandMap.getCommand(name) != null) {
            return;
        }
        Command command = new BukkitCommand(name) {
            @Override
            public boolean execute(CommandSender sender, String label, String[] args) {
                return handler.onCommand(sender, this, label, args);
            }

            @Override
            public List<String> tabComplete(CommandSender sender, String alias, String[] args) {
                List<String> result = handler.onTabComplete(sender, this, alias, args);
                return result != null ? result : super.tabComplete(sender, alias, args);
            }
        };
        command.setDescription("Currency command for " + name);
        command.setPermission("creamcurrency.use");
        commandMap.register("creamcurrency", command);
        getLogger().info("Registered command: /" + name);
    }

    // --- CreamCurrencyService implementation ---

    @Override
    public boolean hasCurrency(String currencyId) {
        return this.currencyManager.getCurrency(currencyId) != null;
    }

    @Override
    public Currency getCurrency(String currencyId) {
        return this.currencyManager.getCurrency(currencyId);
    }

    @Override
    public Collection<Currency> getCurrencies() {
        return Collections.unmodifiableCollection(this.currencyManager.getCurrencies().values());
    }

    @Override
    public Currency getPrimaryCurrency() {
        return this.currencyManager.getPrimaryCurrency();
    }

    @Override
    public CompletableFuture<Double> getBalance(UUID playerUuid, String currencyId) {
        return this.playerDataDAO.getBalance(playerUuid, currencyId);
    }

    @Override
    public CompletableFuture<Void> setBalance(UUID playerUuid, String currencyId, double amount) {
        return this.playerDataDAO.setBalance(playerUuid, currencyId, amount);
    }

    @Override
    public CompletableFuture<Double> addBalance(UUID playerUuid, String currencyId, double amount) {
        return this.playerDataDAO.addBalance(playerUuid, currencyId, amount);
    }

    @Override
    public CompletableFuture<Double> removeBalance(UUID playerUuid, String currencyId, double amount) {
        return this.playerDataDAO.removeBalance(playerUuid, currencyId, amount);
    }

    @Override
    public CompletableFuture<List<TopBalanceEntry>> getTopBalances(String currencyId, int limit, int offset) {
        return this.playerDataDAO.getTopBalancesWithNames(currencyId, limit, offset);
    }

    @Override
    public CompletableFuture<Double> getTotalBalance(String currencyId) {
        return this.playerDataDAO.getTotalBalance(currencyId);
    }

    @Override
    public CompletableFuture<Boolean> isPaymentsDisabled(UUID playerUuid) {
        return this.playerDataDAO.isPaymentsDisabled(playerUuid);
    }

    // --- Internal accessors ---

    public static CreamCurrency getInstance() {
        return instance;
    }

    public CurrencyManager getCurrencyManager() {
        return this.currencyManager;
    }

    public Database getDatabase() {
        return this.database;
    }

    public PlayerDataDAO getPlayerDataDAO() {
        return this.playerDataDAO;
    }

    public CommandConfig getCommandConfig() {
        return this.commandConfig;
    }

    public TransactionLogger getTransactionLogger() {
        return this.transactionLogger;
    }

    public BackupManager getBackupManager() {
        return this.backupManager;
    }

    public CurrencyActions getActions() {
        return this.actions;
    }
}
