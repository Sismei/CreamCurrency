package com.agevate.creamcurrency.command;

import com.agevate.creamcurrency.CreamCurrency;
import com.agevate.creamcurrency.config.CommandConfig.SubCommand;
import com.agevate.creamcurrency.currency.Currency;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public final class DynamicCurrencyCommand implements CommandExecutor, TabCompleter {
    private final CreamCurrency plugin;

    public DynamicCurrencyCommand(CreamCurrency plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        CurrencyActions actions = this.plugin.getActions();
        Currency currency = this.plugin.getCurrencyManager().getCurrencyByAlias(label);
        if (currency == null) {
            actions.send(sender, actions.msg("messages.currency-not-found-cmd", "&cKomut için para birimi bulunamadı: /%label%")
                    .replace("%label%", label));
            return true;
        }
        if (args.length == 0) {
            if (sender instanceof Player player) {
                actions.checkBalance(sender, player, currency, true);
            } else {
                actions.send(sender, actions.msg("messages.console-not-allowed", "&cKonsol bir oyuncu belirtmelidir."));
            }
            return true;
        }
        String sub = args[0];
        SubCommand matched = this.plugin.getCommandConfig().matchSubCommand(sub);
        if (matched == null) {
            if (sender.hasPermission("creamcurrency.admin")) {
                actions.checkBalance(sender, Bukkit.getOfflinePlayer(sub), currency, true);
            } else {
                sendHelp(sender, label, currency, actions);
            }
            return true;
        }
        switch (matched) {
            case PAY -> {
                if (!(sender instanceof Player player)) {
                    actions.send(sender, actions.msg("messages.only-players", "&cSadece oyuncular ödeme yapabilir."));
                } else if (args.length < 3) {
                    actions.send(sender, actions.msg("messages.pay-usage", "&cKullanım: /%currency% pay <oyuncu> <miktar>")
                            .replace("%currency%", currency.getId()));
                } else {
                    actions.executePay(player, currency, args[1], args[2]);
                }
            }
            case TOP -> actions.sendTop(sender, currency, args.length > 1 ? args[1] : null);
            case TOGGLE -> {
                if (sender instanceof Player player) {
                    actions.togglePayments(player);
                } else {
                    actions.send(sender, actions.msg("messages.only-players-toggle", "&cSadece oyuncular ödeme ayarlarını değiştirebilir."));
                }
            }
            case BALANCE -> {
                if (args.length > 1 && sender.hasPermission("creamcurrency.admin")) {
                    actions.checkBalance(sender, Bukkit.getOfflinePlayer(args[1]), currency, true);
                } else if (sender instanceof Player player) {
                    actions.checkBalance(sender, player, currency, true);
                } else {
                    actions.send(sender, actions.msg("messages.console-not-allowed", "&cKonsol bir oyuncu belirtmelidir."));
                }
            }
            case GIVE, SET, REMOVE -> actions.send(sender, actions.msg("messages.use-currency-command",
                    "&cBu komutu kullanmak için &e/currency " + sub.toLowerCase(Locale.ROOT) + " " + currency.getId() + " <oyuncu> <miktar> &cyazın."));
        }
        return true;
    }

    private void sendHelp(CommandSender sender, String label, Currency currency, CurrencyActions actions) {
        actions.send(sender, actions.msg("messages.help.header", "&e&l----- /%label% -----").replace("%label%", label));
        actions.send(sender, actions.msg("messages.help.balance", "&6/%label% &8- &7Bakiyeni gör").replace("%label%", label));
        if (currency.isPayable()) {
            actions.send(sender, actions.msg("messages.help.pay", "&6/%label% pay <oyuncu> <miktar> &8- &7Para gönder").replace("%label%", label));
        }
        actions.send(sender, actions.msg("messages.help.top", "&6/%label% top &8- &7Sıralamayı gör").replace("%label%", label));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        Currency currency = this.plugin.getCurrencyManager().getCurrencyByAlias(alias);
        if (args.length == 1) {
            List<String> completions = new ArrayList<>();
            completions.add("balance");
            if (currency != null && currency.isPayable()) {
                completions.add("pay");
            }
            completions.add("top");
            completions.add("toggle");
            String prefix = args[0].toLowerCase(Locale.ROOT);
            return completions.stream().filter(s -> s.startsWith(prefix)).toList();
        }
        if (args.length == 2) {
            SubCommand matched = this.plugin.getCommandConfig().matchSubCommand(args[0]);
            if (matched == SubCommand.PAY || matched == SubCommand.BALANCE) {
                String prefix = args[1].toLowerCase(Locale.ROOT);
                return Bukkit.getOnlinePlayers().stream()
                        .map(Player::getName)
                        .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix))
                        .toList();
            }
        }
        return Collections.emptyList();
    }
}
