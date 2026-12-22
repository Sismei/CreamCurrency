package com.agevate.creamcurrency.currency;

import com.agevate.creamcurrency.CreamCurrency;
import java.io.File;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import org.bukkit.configuration.file.YamlConfiguration;

public final class CurrencyManager {
    private final CreamCurrency plugin;
    private final Map<String, Currency> currencies = new ConcurrentHashMap<>();
    private final Map<String, Currency> aliasLookup = new ConcurrentHashMap<>();
    private volatile Currency primaryCurrency;

    public CurrencyManager(CreamCurrency plugin) {
        this.plugin = plugin;
    }

    public void loadCurrencies() {
        this.currencies.clear();
        this.aliasLookup.clear();
        File currenciesFolder = new File(this.plugin.getDataFolder(), "currencies");
        if (!currenciesFolder.exists()) {
            currenciesFolder.mkdirs();
            this.plugin.saveResource("currencies/money.yml", false);
        }
        File[] files = currenciesFolder.listFiles((dir, name) -> name.endsWith(".yml"));
        if (files == null) {
            return;
        }
        for (File file : files) {
            String id = file.getName().substring(0, file.getName().length() - 4);
            try {
                Currency currency = loadCurrency(id, file);
                this.currencies.put(id, currency);
                this.aliasLookup.put(id.toLowerCase(Locale.ROOT), currency);
                for (String alias : currency.getAliases()) {
                    this.aliasLookup.put(alias.toLowerCase(Locale.ROOT), currency);
                }
                this.plugin.getLogger().info("Loaded currency: " + currency.getName() + " (" + id + ")");
            } catch (Exception e) {
                this.plugin.getLogger().log(Level.SEVERE, "Failed to load currency file: " + file.getName(), e);
            }
        }
        setupPrimaryCurrency();
    }

    public static Currency loadCurrency(String id, File file) {
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        String name = cfg.getString("name", id);
        return new Currency(
                id,
                name,
                cfg.getString("symbol", ""),
                cfg.getBoolean("symbol-before", true),
                cfg.getDouble("start-balance", 0.0d),
                cfg.getString("format", "#,##0.00"),
                cfg.getStringList("aliases"),
                cfg.getBoolean("payable", true),
                cfg.getString("balance-other", "&7%player%'nin " + name + "'i: &f%balance%")
        );
    }

    private void setupPrimaryCurrency() {
        String primaryId = this.plugin.getConfig().getString("primary-currency", "money");
        Currency found = this.currencies.get(primaryId);
        if (found != null) {
            this.primaryCurrency = found;
            this.plugin.getLogger().info("Primary currency set to: " + found.getName());
            return;
        }
        this.plugin.getLogger().severe("Primary currency '" + primaryId + "' not found in loaded currencies!");
        if (!this.currencies.isEmpty()) {
            this.primaryCurrency = this.currencies.values().iterator().next();
            this.plugin.getLogger().warning("Falling back to: " + this.primaryCurrency.getName());
        }
    }

    public Currency getCurrency(String id) {
        return this.currencies.get(id);
    }

    public Currency getCurrencyByAlias(String alias) {
        return alias == null ? null : this.aliasLookup.get(alias.toLowerCase(Locale.ROOT));
    }

    public Currency getPrimaryCurrency() {
        return this.primaryCurrency;
    }

    public Map<String, Currency> getCurrencies() {
        return Collections.unmodifiableMap(this.currencies);
    }
}
