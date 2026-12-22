package com.agevate.creamcurrency.cache;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class BalanceCache {
    private record Key(UUID uuid, String currencyId) {
    }

    private final Map<Key, Double> cache = new ConcurrentHashMap<>();

    public Double get(UUID uuid, String currencyId) {
        return this.cache.get(new Key(uuid, currencyId));
    }

    public void set(UUID uuid, String currencyId, double balance) {
        this.cache.put(new Key(uuid, currencyId), balance);
    }

    public void invalidate(UUID uuid, String currencyId) {
        this.cache.remove(new Key(uuid, currencyId));
    }

    public void invalidatePlayer(UUID uuid) {
        this.cache.keySet().removeIf(k -> k.uuid().equals(uuid));
    }

    public void clear() {
        this.cache.clear();
    }

    public boolean contains(UUID uuid, String currencyId) {
        return this.cache.containsKey(new Key(uuid, currencyId));
    }
}
