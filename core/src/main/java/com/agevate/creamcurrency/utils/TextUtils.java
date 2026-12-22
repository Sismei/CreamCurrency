package com.agevate.creamcurrency.utils;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import java.util.Locale;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

public final class TextUtils {
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacyAmpersand();

    private TextUtils() {
    }

    public static Component colorize(String text) {
        return text == null || text.isEmpty() ? Component.empty() : LEGACY.deserialize(text);
    }

    public static void sendActionBar(Player player, String message) {
        if (player != null && player.isOnline() && message != null && !message.isBlank()) {
            player.sendActionBar(colorize(message));
        }
    }

    public static void playSound(Player player, String soundPath) {
        if (player == null || !player.isOnline() || soundPath == null || soundPath.isBlank()) {
            return;
        }
        try {
            String[] parts = soundPath.split(",");
            String soundName = parts[0].trim();
            float volume = parts.length > 1 ? Float.parseFloat(parts[1].trim()) : 1.0f;
            float pitch = parts.length > 2 ? Float.parseFloat(parts[2].trim()) : 1.0f;
            Sound sound = resolveSound(soundName);
            if (sound == null) {
                throw new IllegalArgumentException("Unknown sound: " + soundName);
            }
            player.playSound(player.getLocation(), sound, volume, pitch);
        } catch (Exception e) {
            Bukkit.getLogger().warning("[CreamCurrency] Failed to play sound: '" + soundPath + "'. Error: " + e.getMessage());
        }
    }

    private static Sound resolveSound(String soundName) {
        Registry<Sound> registry = RegistryAccess.registryAccess().getRegistry(RegistryKey.SOUND_EVENT);
        NamespacedKey key = NamespacedKey.fromString(soundName.toLowerCase(Locale.ROOT));
        if (key != null) {
            Sound exact = registry.get(key);
            if (exact != null) {
                return exact;
            }
        }
        for (Sound candidate : registry) {
            NamespacedKey candidateKey = registry.getKey(candidate);
            if (candidateKey != null && matchesLegacySoundKey(candidateKey.getKey(), soundName)) {
                return candidate;
            }
        }
        return null;
    }

    public static boolean matchesLegacySoundKey(String registryValue, String configName) {
        return registryValue.replace('.', '_').equalsIgnoreCase(configName);
    }
}
