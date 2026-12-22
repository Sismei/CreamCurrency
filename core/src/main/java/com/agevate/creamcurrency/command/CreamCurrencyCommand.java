package com.agevate.creamcurrency.command;

import com.agevate.creamcurrency.CreamCurrency;
import java.util.Collections;
import java.util.List;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

public final class CreamCurrencyCommand implements CommandExecutor, TabCompleter {
    private final CreamCurrency plugin;

    public CreamCurrencyCommand(CreamCurrency plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        CurrencyActions actions = this.plugin.getActions();
        if (!sender.hasPermission("creamcurrency.admin")) {
            actions.sendPrefixed(sender, "messages.no-permission", "&cNo permission.");
            return true;
        }
        if (args.length == 0) {
            sendHelp(sender, actions);
            return true;
        }
        switch (args[0].toLowerCase()) {
            case "reload" -> {
                long start = System.currentTimeMillis();
                this.plugin.reloadConfig();
                this.plugin.getCommandConfig().load();
                this.plugin.getCurrencyManager().loadCurrencies();
                this.plugin.getPlayerDataDAO().clearCaches();
                long time = System.currentTimeMillis() - start;
                actions.send(sender, actions.msg("messages.prefix", "")
                        + actions.msg("messages.reload", "&aConfiguration reloaded.") + " &7(" + time + "ms)");
            }
            case "cache" -> {
                if (args.length > 1 && args[1].equalsIgnoreCase("clear")) {
                    this.plugin.getPlayerDataDAO().clearCaches();
                    actions.send(sender, actions.msg("messages.cache-cleared", "&aBakiye önbelleği temizlendi."));
                } else {
                    actions.send(sender, actions.msg("messages.cache-usage", "&eKullanım: /creamcurrency cache clear"));
                }
            }
            case "backup" -> {
                actions.sendPrefixed(sender, "messages.backup-started", "&eVeritabanı yedekleme başlatıldı...");
                this.plugin.getBackupManager().performBackup().thenAccept(result ->
                        this.plugin.runForSender(sender, () -> {
                            if (result != null) {
                                String msg = actions.msg("messages.backup-success", "&aVeritabanı başarıyla yedeklendi! &7(%file%)")
                                        .replace("%file%", result.getFileName().toString());
                                actions.send(sender, actions.msg("messages.prefix", "") + msg);
                            } else {
                                actions.sendPrefixed(sender, "messages.backup-failed", "&cVeritabanı yedeklemesi başarısız oldu!");
                            }
                        }));
            }
            default -> sendHelp(sender, actions);
        }
        return true;
    }

    private void sendHelp(CommandSender sender, CurrencyActions actions) {
        actions.send(sender, actions.msg("messages.creamcurrency-admin-header", "&e&lCreamCurrency &8- &7Admin Komutları"));
        actions.send(sender, actions.msg("messages.creamcurrency-reload-help", "&6/creamcurrency reload &8- &7Yapılandırmayı yenile"));
        actions.send(sender, actions.msg("messages.creamcurrency-cache-help", "&6/creamcurrency cache clear &8- &7Bakiye önbelleğini temizle"));
        actions.send(sender, actions.msg("messages.creamcurrency-backup-help", "&6/creamcurrency backup &8- &7Manuel yedekleme al"));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("creamcurrency.admin")) {
            return Collections.emptyList();
        }
        if (args.length == 1) {
            return List.of("reload", "cache", "backup");
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("cache")) {
            return List.of("clear");
        }
        return Collections.emptyList();
    }
}
