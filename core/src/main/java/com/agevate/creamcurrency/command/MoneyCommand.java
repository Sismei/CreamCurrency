package com.agevate.creamcurrency.command;

import com.agevate.creamcurrency.CreamCurrency;
import com.agevate.creamcurrency.config.CommandConfig.SubCommand;
import com.agevate.creamcurrency.currency.Currency;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public final class MoneyCommand implements CommandExecutor, TabCompleter {
    private final CreamCurrency plugin;

    public MoneyCommand(CreamCurrency plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        CurrencyActions actions = this.plugin.getActions();
        Currency primary = this.plugin.getCurrencyManager().getPrimaryCurrency();
        if (primary == null) {
            actions.send(sender, actions.msg("messages.primary-currency-not-found", "&cBirincil para birimi yapılandırılmamış."));
            return true;
        }
        if (args.length == 0) {
            if (sender instanceof Player player) {
                actions.checkBalance(sender, player, primary, true);
            } else {
                actions.send(sender, actions.msg("messages.console-not-allowed", "&cKonsol bir oyuncu belirtmelidir."));
            }
            return true;
        }
        SubCommand matched = this.plugin.getCommandConfig().matchSubCommand(args[0]);
        if (matched == null) {
            if (sender.hasPermission("creamcurrency.admin")) {
                actions.checkBalance(sender, Bukkit.getOfflinePlayer(args[0]), primary, true);
            } else {
                actions.send(sender, actions.msg("messages.money-usage", "&cKullanım: /money veya /money pay <oyuncu> <miktar>"));
            }
            return true;
        }
        switch (matched) {
            case PAY -> {
                if (!(sender instanceof Player player)) {
                    actions.send(sender, actions.msg("messages.only-players", "&cSadece oyuncular ödeme yapabilir."));
                } else if (args.length < 3) {
                    actions.send(sender, actions.msg("messages.pay-usage", "&cKullanım: /%currency% pay <oyuncu> <miktar>")
                            .replace("%currency%", "money"));
                } else {
                    actions.executePay(player, primary, args[1], args[2]);
                }
            }
            case TOP -> actions.sendTop(sender, primary, args.length > 1 ? args[1] : null);
            case TOGGLE -> {
                if (sender instanceof Player player) {
                    actions.togglePayments(player);
                } else {
                    actions.send(sender, actions.msg("messages.only-players-toggle", "&cSadece oyuncular ödeme ayarlarını değiştirebilir."));
                }
            }
            case BALANCE -> {
                if (args.length > 1 && sender.hasPermission("creamcurrency.admin")) {
                    actions.checkBalance(sender, Bukkit.getOfflinePlayer(args[1]), primary, true);
                } else if (sender instanceof Player player) {
                    actions.checkBalance(sender, player, primary, true);
                } else {
                    actions.send(sender, actions.msg("messages.console-not-allowed", "&cKonsol bir oyuncu belirtmelidir."));
                }
            }
            default -> actions.send(sender, actions.msg("messages.money-usage-full", "&cKullanım: /money balance veya /money pay <oyuncu> <miktar>"));
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            return this.plugin.getCommandConfig().getTabCompletions().stream()
                    .filter(s -> s.startsWith(prefix))
                    .toList();
        }
        if (args.length == 2) {
            SubCommand matched = this.plugin.getCommandConfig().matchSubCommand(args[0]);
            if (matched == SubCommand.PAY || (matched == SubCommand.BALANCE && sender.hasPermission("creamcurrency.admin"))) {
                return null;
            }
        }
        return Collections.emptyList();
    }
}
