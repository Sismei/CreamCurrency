package com.agevate.creamcurrency.api;

import java.util.UUID;

public record TopBalanceEntry(UUID uuid, String name, double balance) {
}
