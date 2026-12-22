package com.agevate.creamcurrency.utils;

import com.agevate.creamcurrency.CreamCurrency;
import com.agevate.creamcurrency.currency.Currency;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class PlayerListener implements Listener {
    private final CreamCurrency plugin;

    public PlayerListener(CreamCurrency plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoin(PlayerJoinEvent event) {
        Currency primary = this.plugin.getCurrencyManager().getPrimaryCurrency();
        if (primary != null) {
            this.plugin.getPlayerDataDAO().getBalance(event.getPlayer().getUniqueId(), primary.getId());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        this.plugin.getPlayerDataDAO().getCache().invalidatePlayer(event.getPlayer().getUniqueId());
    }
}
