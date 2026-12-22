package com.agevate.creamcurrency;

import com.agevate.creamcurrency.api.CreamCurrencyAPI;
import com.agevate.creamcurrency.api.CreamCurrencyService;
import com.agevate.creamcurrency.api.TopBalanceEntry;
import com.agevate.creamcurrency.cache.BalanceCache;
import com.agevate.creamcurrency.currency.Currency;
import com.agevate.creamcurrency.currency.CurrencyManager;
import com.agevate.creamcurrency.utils.NumberUtils;
import com.agevate.creamcurrency.utils.TextUtils;
import java.io.File;
import java.nio.file.Files;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CreamCurrencyTest {

    @AfterEach
    void cleanupApi() {
        CreamCurrencyAPI.unregister();
    }

    @Test
    void parseAmountHandlesSuffixesAndRejectsInvalid() {
        assertEquals(100.0d, NumberUtils.parseAmount("100"));
        assertEquals(1_500.0d, NumberUtils.parseAmount("1.5k"));
        assertEquals(2_000_000.0d, NumberUtils.parseAmount("2M"));
        assertEquals(3_000_000_000.0d, NumberUtils.parseAmount("3b"));
        assertEquals(4_000_000_000_000.0d, NumberUtils.parseAmount("4T"));
        assertThrows(NumberFormatException.class, () -> NumberUtils.parseAmount(""));
        assertThrows(NumberFormatException.class, () -> NumberUtils.parseAmount("-50"));
        assertThrows(NumberFormatException.class, () -> NumberUtils.parseAmount("10x"));
    }

    @Test
    void currencyFormatAndCacheWork(@TempDir File tempDir) throws Exception {
        File yml = new File(tempDir, "money.yml");
        Files.writeString(yml.toPath(), "name: Money\nsymbol: '$'\nsymbol-before: true\nformat: '#,##0.00'\n");
        Currency currency = CurrencyManager.loadCurrency("money", yml);
        assertEquals("$1,234.50", currency.format(1234.5));

        BalanceCache cache = new BalanceCache();
        UUID id = UUID.randomUUID();
        cache.set(id, "money", 50.0);
        assertEquals(50.0, cache.get(id, "money"));
        cache.invalidatePlayer(id);
        assertNull(cache.get(id, "money"));
    }

    @Test
    void legacySoundNameMatchesRegistryKey() {
        assertTrue(TextUtils.matchesLegacySoundKey("entity.experience_orb.pickup", "ENTITY_EXPERIENCE_ORB_PICKUP"));
        assertFalse(TextUtils.matchesLegacySoundKey("entity.experience_orb.pickup", "ENTITY_PLAYER_LEVELUP"));
    }

    @Test
    void apiServiceRegistrationAndDelegationWork() {
        assertFalse(CreamCurrencyAPI.isAvailable());
        assertThrows(IllegalStateException.class, CreamCurrencyAPI::getService);

        Currency money = new Currency("money", "Money", "$", true, 0.0, "#,##0.00", List.of("para"), true, "");
        CreamCurrencyAPI.register(new CreamCurrencyService() {
            @Override public boolean hasCurrency(String id) { return "money".equals(id); }
            @Override public Currency getCurrency(String id) { return "money".equals(id) ? money : null; }
            @Override public Collection<Currency> getCurrencies() { return List.of(money); }
            @Override public Currency getPrimaryCurrency() { return money; }
            @Override public CompletableFuture<Double> getBalance(UUID u, String c) { return CompletableFuture.completedFuture(250.0); }
            @Override public CompletableFuture<Void> setBalance(UUID u, String c, double a) { return CompletableFuture.completedFuture(null); }
            @Override public CompletableFuture<Double> addBalance(UUID u, String c, double a) { return CompletableFuture.completedFuture(250.0 + a); }
            @Override public CompletableFuture<Double> removeBalance(UUID u, String c, double a) { return CompletableFuture.completedFuture(250.0 - a); }
            @Override public CompletableFuture<List<TopBalanceEntry>> getTopBalances(String c, int l, int o) { return CompletableFuture.completedFuture(List.of()); }
            @Override public CompletableFuture<Double> getTotalBalance(String c) { return CompletableFuture.completedFuture(250.0); }
            @Override public CompletableFuture<Boolean> isPaymentsDisabled(UUID u) { return CompletableFuture.completedFuture(false); }
        });

        assertTrue(CreamCurrencyAPI.isAvailable());
        assertEquals("$250.00", CreamCurrencyAPI.format("money", 250.0));
        assertTrue(CreamCurrencyAPI.hasEnough(UUID.randomUUID(), "money", 200.0).join());
        assertFalse(CreamCurrencyAPI.hasEnough(UUID.randomUUID(), "money", 300.0).join());
    }
}
