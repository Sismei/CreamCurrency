package com.agevate.creamcurrency.api;

import com.agevate.creamcurrency.currency.Currency;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.bukkit.OfflinePlayer;

public interface CreamCurrencyService {
    boolean hasCurrency(String currencyId);

    Currency getCurrency(String currencyId);

    Collection<Currency> getCurrencies();

    Currency getPrimaryCurrency();

    CompletableFuture<Double> getBalance(UUID playerUuid, String currencyId);

    CompletableFuture<Void> setBalance(UUID playerUuid, String currencyId, double amount);

    CompletableFuture<Double> addBalance(UUID playerUuid, String currencyId, double amount);

    CompletableFuture<Double> removeBalance(UUID playerUuid, String currencyId, double amount);

    CompletableFuture<List<TopBalanceEntry>> getTopBalances(String currencyId, int limit, int offset);

    CompletableFuture<Double> getTotalBalance(String currencyId);

    CompletableFuture<Boolean> isPaymentsDisabled(UUID playerUuid);

    default String format(String currencyId, double amount) {
        Currency currency = getCurrency(currencyId);
        return currency != null ? currency.format(amount) : String.valueOf(amount);
    }

    default CompletableFuture<Double> getBalance(OfflinePlayer player, String currencyId) {
        return getBalance(player.getUniqueId(), currencyId);
    }

    default CompletableFuture<Void> setBalance(OfflinePlayer player, String currencyId, double amount) {
        return setBalance(player.getUniqueId(), currencyId, amount);
    }

    default CompletableFuture<Double> addBalance(OfflinePlayer player, String currencyId, double amount) {
        return addBalance(player.getUniqueId(), currencyId, amount);
    }

    default CompletableFuture<Double> removeBalance(OfflinePlayer player, String currencyId, double amount) {
        return removeBalance(player.getUniqueId(), currencyId, amount);
    }

    default CompletableFuture<Boolean> hasEnough(UUID playerUuid, String currencyId, double amount) {
        return getBalance(playerUuid, currencyId).thenApply(balance -> balance >= amount);
    }

    default CompletableFuture<Boolean> hasEnough(OfflinePlayer player, String currencyId, double amount) {
        return hasEnough(player.getUniqueId(), currencyId, amount);
    }
}
