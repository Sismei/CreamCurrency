package com.agevate.creamcurrency.hook;

import com.agevate.creamcurrency.CreamCurrency;
import com.agevate.creamcurrency.currency.Currency;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutionException;
import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.economy.EconomyResponse;
import net.milkbowl.vault.economy.EconomyResponse.ResponseType;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;

public final class VaultHook implements Economy {
    private static final EconomyResponse NO_BANKS = new EconomyResponse(0.0d, 0.0d, ResponseType.NOT_IMPLEMENTED, "Banks not supported");

    private final CreamCurrency plugin;

    public VaultHook(CreamCurrency plugin) {
        this.plugin = plugin;
    }

    private Currency primary() {
        return this.plugin.getCurrencyManager().getPrimaryCurrency();
    }

    @Override
    public boolean isEnabled() {
        return this.plugin.isEnabled();
    }

    @Override
    public String getName() {
        return "CreamCurrency";
    }

    @Override
    public boolean hasBankSupport() {
        return false;
    }

    @Override
    public int fractionalDigits() {
        return 2;
    }

    @Override
    public String format(double amount) {
        Currency primary = primary();
        return primary != null ? primary.format(amount) : String.valueOf(amount);
    }

    @Override
    public String currencyNamePlural() {
        Currency primary = primary();
        return primary != null ? primary.getName() : "";
    }

    @Override
    public String currencyNameSingular() {
        return currencyNamePlural();
    }

    @Override
    public boolean hasAccount(String playerName) {
        return true;
    }

    @Override
    public boolean hasAccount(OfflinePlayer player) {
        return true;
    }

    @Override
    public boolean hasAccount(String playerName, String worldName) {
        return true;
    }

    @Override
    public boolean hasAccount(OfflinePlayer player, String worldName) {
        return true;
    }

    @Override
    public double getBalance(String playerName) {
        return getBalance(Bukkit.getOfflinePlayer(playerName));
    }

    @Override
    public double getBalance(OfflinePlayer player) {
        Currency primary = primary();
        if (primary == null) {
            return 0.0d;
        }
        try {
            return this.plugin.getPlayerDataDAO().getBalance(player.getUniqueId(), primary.getId()).get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return 0.0d;
        } catch (ExecutionException e) {
            this.plugin.getLogger().warning("Vault getBalance failed: " + e.getMessage());
            return 0.0d;
        }
    }

    @Override
    public double getBalance(String playerName, String world) {
        return getBalance(playerName);
    }

    @Override
    public double getBalance(OfflinePlayer player, String world) {
        return getBalance(player);
    }

    @Override
    public boolean has(String playerName, double amount) {
        return getBalance(playerName) >= amount;
    }

    @Override
    public boolean has(OfflinePlayer player, double amount) {
        return getBalance(player) >= amount;
    }

    @Override
    public boolean has(String playerName, String worldName, double amount) {
        return has(playerName, amount);
    }

    @Override
    public boolean has(OfflinePlayer player, String worldName, double amount) {
        return has(player, amount);
    }

    @Override
    public EconomyResponse withdrawPlayer(String playerName, double amount) {
        return withdrawPlayer(Bukkit.getOfflinePlayer(playerName), amount);
    }

    @Override
    public EconomyResponse withdrawPlayer(OfflinePlayer player, double amount) {
        if (amount < 0.0d) {
            return new EconomyResponse(0.0d, 0.0d, ResponseType.FAILURE, "Cannot withdraw negative amount");
        }
        Currency primary = primary();
        if (primary == null) {
            return new EconomyResponse(0.0d, 0.0d, ResponseType.FAILURE, "Primary currency not configured");
        }
        double newBalance = this.plugin.getPlayerDataDAO().removeBalance(player.getUniqueId(), primary.getId(), amount).join();
        if (newBalance < 0.0d) {
            return new EconomyResponse(0.0d, getBalance(player), ResponseType.FAILURE, "Insufficient funds");
        }
        this.plugin.getTransactionLogger().logVaultTransaction("WITHDRAW", player.getUniqueId(), player.getName(), amount, newBalance);
        return new EconomyResponse(amount, newBalance, ResponseType.SUCCESS, null);
    }

    @Override
    public EconomyResponse withdrawPlayer(String playerName, String worldName, double amount) {
        return withdrawPlayer(playerName, amount);
    }

    @Override
    public EconomyResponse withdrawPlayer(OfflinePlayer player, String worldName, double amount) {
        return withdrawPlayer(player, amount);
    }

    @Override
    public EconomyResponse depositPlayer(String playerName, double amount) {
        return depositPlayer(Bukkit.getOfflinePlayer(playerName), amount);
    }

    @Override
    public EconomyResponse depositPlayer(OfflinePlayer player, double amount) {
        if (amount < 0.0d) {
            return new EconomyResponse(0.0d, 0.0d, ResponseType.FAILURE, "Cannot deposit negative amount");
        }
        Currency primary = primary();
        if (primary == null) {
            return new EconomyResponse(0.0d, 0.0d, ResponseType.FAILURE, "Primary currency not configured");
        }
        double newBalance = this.plugin.getPlayerDataDAO().addBalance(player.getUniqueId(), primary.getId(), amount).join();
        if (newBalance < 0.0d) {
            return new EconomyResponse(0.0d, getBalance(player), ResponseType.FAILURE, "Database error");
        }
        this.plugin.getTransactionLogger().logVaultTransaction("DEPOSIT", player.getUniqueId(), player.getName(), amount, newBalance);
        return new EconomyResponse(amount, newBalance, ResponseType.SUCCESS, null);
    }

    @Override
    public EconomyResponse depositPlayer(String playerName, String worldName, double amount) {
        return depositPlayer(playerName, amount);
    }

    @Override
    public EconomyResponse depositPlayer(OfflinePlayer player, String worldName, double amount) {
        return depositPlayer(player, amount);
    }

    @Override public EconomyResponse createBank(String name, String player) { return NO_BANKS; }
    @Override public EconomyResponse createBank(String name, OfflinePlayer player) { return NO_BANKS; }
    @Override public EconomyResponse deleteBank(String name) { return NO_BANKS; }
    @Override public EconomyResponse bankBalance(String name) { return NO_BANKS; }
    @Override public EconomyResponse bankHas(String name, double amount) { return NO_BANKS; }
    @Override public EconomyResponse bankWithdraw(String name, double amount) { return NO_BANKS; }
    @Override public EconomyResponse bankDeposit(String name, double amount) { return NO_BANKS; }
    @Override public EconomyResponse isBankOwner(String name, String playerName) { return NO_BANKS; }
    @Override public EconomyResponse isBankOwner(String name, OfflinePlayer player) { return NO_BANKS; }
    @Override public EconomyResponse isBankMember(String name, String playerName) { return NO_BANKS; }
    @Override public EconomyResponse isBankMember(String name, OfflinePlayer player) { return NO_BANKS; }
    @Override public List<String> getBanks() { return Collections.emptyList(); }
    @Override public boolean createPlayerAccount(String playerName) { return true; }
    @Override public boolean createPlayerAccount(OfflinePlayer player) { return true; }
    @Override public boolean createPlayerAccount(String playerName, String worldName) { return true; }
    @Override public boolean createPlayerAccount(OfflinePlayer player, String worldName) { return true; }
}
