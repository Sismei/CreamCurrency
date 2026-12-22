package com.agevate.creamcurrency.api;

import com.agevate.creamcurrency.currency.Currency;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.bukkit.OfflinePlayer;

public final class CreamCurrencyAPI {
    private static volatile CreamCurrencyService service;

    private CreamCurrencyAPI() {
    }

    public static void register(CreamCurrencyService provider) {
        service = Objects.requireNonNull(provider, "provider");
    }

    public static void unregister() {
        service = null;
    }

    public static CreamCurrencyService getService() {
        CreamCurrencyService current = service;
        if (current == null) {
            throw new IllegalStateException("CreamCurrency is not enabled yet.");
        }
        return current;
    }

    public static boolean isAvailable() {
        return service != null;
    }

    public static boolean hasCurrency(String currencyId) {
        return getService().hasCurrency(currencyId);
    }

    public static Currency getCurrency(String currencyId) {
        return getService().getCurrency(currencyId);
    }

    public static Collection<Currency> getCurrencies() {
        return getService().getCurrencies();
    }

    public static Currency getPrimaryCurrency() {
        return getService().getPrimaryCurrency();
    }

    public static String format(String currencyId, double amount) {
        return getService().format(currencyId, amount);
    }

    public static CompletableFuture<Double> getBalance(UUID playerUuid, String currencyId) {
        return getService().getBalance(playerUuid, currencyId);
    }

    public static CompletableFuture<Double> getBalance(OfflinePlayer player, String currencyId) {
        return getService().getBalance(player, currencyId);
    }

    public static CompletableFuture<Void> setBalance(UUID playerUuid, String currencyId, double amount) {
        return getService().setBalance(playerUuid, currencyId, amount);
    }

    public static CompletableFuture<Void> setBalance(OfflinePlayer player, String currencyId, double amount) {
        return getService().setBalance(player, currencyId, amount);
    }

    public static CompletableFuture<Double> addBalance(UUID playerUuid, String currencyId, double amount) {
        return getService().addBalance(playerUuid, currencyId, amount);
    }

    public static CompletableFuture<Double> addBalance(OfflinePlayer player, String currencyId, double amount) {
        return getService().addBalance(player, currencyId, amount);
    }

    public static CompletableFuture<Double> removeBalance(UUID playerUuid, String currencyId, double amount) {
        return getService().removeBalance(playerUuid, currencyId, amount);
    }

    public static CompletableFuture<Double> removeBalance(OfflinePlayer player, String currencyId, double amount) {
        return getService().removeBalance(player, currencyId, amount);
    }

    public static CompletableFuture<Boolean> hasEnough(UUID playerUuid, String currencyId, double amount) {
        return getService().hasEnough(playerUuid, currencyId, amount);
    }

    public static CompletableFuture<Boolean> hasEnough(OfflinePlayer player, String currencyId, double amount) {
        return getService().hasEnough(player, currencyId, amount);
    }

    public static CompletableFuture<List<TopBalanceEntry>> getTopBalances(String currencyId, int limit, int offset) {
        return getService().getTopBalances(currencyId, limit, offset);
    }

    public static CompletableFuture<Double> getTotalBalance(String currencyId) {
        return getService().getTotalBalance(currencyId);
    }

    public static CompletableFuture<Boolean> isPaymentsDisabled(UUID playerUuid) {
        return getService().isPaymentsDisabled(playerUuid);
    }
}
