package com.agevate.creamcurrency.hook;

import com.agevate.creamcurrency.CreamCurrency;
import com.agevate.creamcurrency.cache.BalanceCache;
import com.agevate.creamcurrency.currency.Currency;
import java.text.DecimalFormat;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class CreamPlaceholderExpansion extends PlaceholderExpansion {
    private final CreamCurrency plugin;
    private final ThreadLocal<DecimalFormat> compactFormat = ThreadLocal.withInitial(() -> new DecimalFormat("#,##0.##"));

    public CreamPlaceholderExpansion(CreamCurrency plugin) {
        this.plugin = plugin;
    }

    @Override
    @NotNull
    public String getIdentifier() {
        return "creamcurrency";
    }

    @Override
    @NotNull
    public String getAuthor() {
        return String.join(", ", this.plugin.getPluginMeta().getAuthors());
    }

    @Override
    @NotNull
    public String getVersion() {
        return this.plugin.getPluginMeta().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    @Nullable
    public String onRequest(OfflinePlayer player, @NotNull String params) {
        if (player == null) {
            return "";
        }
        BalanceCache cache = this.plugin.getPlayerDataDAO().getCache();
        if (params.startsWith("balance_")) {
            String id = params.substring(8);
            Currency currency = this.plugin.getCurrencyManager().getCurrency(id);
            if (currency == null) return "N/A";
            Double cached = cache.get(player.getUniqueId(), id);
            if (cached != null) return currency.format(cached);
            this.plugin.getPlayerDataDAO().getBalance(player.getUniqueId(), id);
            return "...";
        }
        if (params.startsWith("raw_balance_")) {
            String id = params.substring(12);
            if (this.plugin.getCurrencyManager().getCurrency(id) == null) return "0";
            Double cached = cache.get(player.getUniqueId(), id);
            if (cached != null) return String.valueOf(cached.longValue());
            this.plugin.getPlayerDataDAO().getBalance(player.getUniqueId(), id);
            return "0";
        }
        if (params.startsWith("formatted_")) {
            String id = params.substring(10);
            Currency currency = this.plugin.getCurrencyManager().getCurrency(id);
            if (currency == null) return "N/A";
            Double cached = cache.get(player.getUniqueId(), id);
            if (cached != null) return formatCompact(cached) + currency.getSymbol();
            this.plugin.getPlayerDataDAO().getBalance(player.getUniqueId(), id);
            return "...";
        }
        if (params.startsWith("symbol_")) {
            Currency currency = this.plugin.getCurrencyManager().getCurrency(params.substring(7));
            return currency != null ? currency.getSymbol() : "";
        }
        if (params.startsWith("name_")) {
            Currency currency = this.plugin.getCurrencyManager().getCurrency(params.substring(5));
            return currency != null ? currency.getName() : "Unknown";
        }
        return null;
    }

    private String formatCompact(double value) {
        DecimalFormat df = this.compactFormat.get();
        if (value >= 1.0E12d) return df.format(value / 1.0E12d) + "T";
        if (value >= 1.0E9d) return df.format(value / 1.0E9d) + "B";
        if (value >= 1_000_000.0d) return df.format(value / 1_000_000.0d) + "M";
        if (value >= 1_000.0d) return df.format(value / 1_000.0d) + "K";
        return df.format(value);
    }
}
