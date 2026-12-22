package com.agevate.creamcurrency.command;

import com.agevate.creamcurrency.CreamCurrency;
import com.agevate.creamcurrency.currency.Currency;
import com.agevate.creamcurrency.utils.NumberUtils;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public final class CurrencyCommand implements CommandExecutor, TabCompleter {
    private final CreamCurrency plugin;

    public CurrencyCommand(CreamCurrency plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        CurrencyActions actions = this.plugin.getActions();
        if (args.length < 1) {
            sendHelp(sender, actions);
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "balance", "bal" -> handleBalance(sender, args, actions);
            case "pay" -> handlePay(sender, args, actions);
            case "top", "baltop" -> handleTop(sender, args, actions);
            case "toggle" -> {
                if (sender instanceof Player player) {
                    actions.togglePayments(player);
                } else {
                    actions.send(sender, actions.msg("messages.only-players-toggle", "&cSadece oyuncular ödeme ayarlarını değiştirebilir."));
                }
            }
            case "give" -> handleAdminModify(sender, args, "give", actions);
            case "set" -> handleAdminModify(sender, args, "set", actions);
            case "remove", "take" -> handleAdminModify(sender, args, "remove", actions);
            case "list" -> {
                actions.send(sender, actions.msg("messages.loaded-currencies-header", "&e&lYüklü Para Birimleri:"));
                this.plugin.getCurrencyManager().getCurrencies().forEach((id, curr) ->
                        actions.send(sender, "&6- &f" + curr.getName() + " &7(" + id + ")"));
            }
            default -> sendHelp(sender, actions);
        }
        return true;
    }

    private void handleBalance(CommandSender sender, String[] args, CurrencyActions actions) {
        if (args.length < 2) {
            actions.send(sender, actions.msg("messages.currency-balance-usage", "&cKullanım: /currency balance <para_birimi> [oyuncu]"));
            return;
        }
        Currency currency = this.plugin.getCurrencyManager().getCurrency(args[1]);
        if (currency == null) {
            actions.send(sender, actions.msg("messages.currency-not-found", "&cPara birimi bulunamadı."));
            return;
        }
        OfflinePlayer target;
        if (args.length > 2) {
            if (!sender.hasPermission("creamcurrency.admin")) {
                actions.send(sender, actions.msg("messages.no-permission", "&cNo permission."));
                return;
            }
            target = Bukkit.getOfflinePlayer(args[2]);
        } else if (sender instanceof Player player) {
            target = player;
        } else {
            actions.send(sender, actions.msg("messages.console-not-allowed", "&cKonsol bir oyuncu belirtmelidir."));
            return;
        }
        actions.checkBalance(sender, target, currency, false);
    }

    private void handlePay(CommandSender sender, String[] args, CurrencyActions actions) {
        if (!(sender instanceof Player player)) {
            actions.send(sender, actions.msg("messages.only-players", "&cSadece oyuncular ödeme yapabilir."));
            return;
        }
        if (args.length < 4) {
            actions.send(sender, actions.msg("messages.currency-pay-usage", "&cKullanım: /currency pay <para_birimi> <oyuncu> <miktar>"));
            return;
        }
        Currency currency = this.plugin.getCurrencyManager().getCurrency(args[1]);
        if (currency == null) {
            actions.send(sender, actions.msg("messages.currency-not-found", "&cPara birimi bulunamadı."));
            return;
        }
        actions.executePay(player, currency, args[2], args[3]);
    }

    private void handleTop(CommandSender sender, String[] args, CurrencyActions actions) {
        Currency currency = args.length > 1 ? this.plugin.getCurrencyManager().getCurrency(args[1]) : null;
        int pageIdx = 1;
        if (currency != null) {
            pageIdx = 2;
        } else {
            currency = this.plugin.getCurrencyManager().getPrimaryCurrency();
        }
        if (currency == null) {
            actions.send(sender, actions.msg("messages.currency-not-found", "&cPara birimi bulunamadı."));
            return;
        }
        actions.sendTop(sender, currency, args.length > pageIdx ? args[pageIdx] : null);
    }

    private void handleAdminModify(CommandSender sender, String[] args, String op, CurrencyActions actions) {
        if (!sender.hasPermission("creamcurrency.admin")) {
            actions.send(sender, actions.msg("messages.no-permission", "&cNo permission."));
            return;
        }
        if (args.length < 4) {
            actions.send(sender, actions.msg("messages.currency-" + op + "-usage",
                    "&cKullanım: /currency " + op + " <para_birimi> <oyuncu> <miktar>"));
            return;
        }
        Currency currency = this.plugin.getCurrencyManager().getCurrency(args[1]);
        if (currency == null) {
            actions.send(sender, actions.msg("messages.currency-not-found", "&cPara birimi bulunamadı."));
            return;
        }
        double amount;
        try {
            amount = NumberUtils.parseAmount(args[3]);
        } catch (NumberFormatException e) {
            actions.send(sender, actions.msg("messages.invalid-amount", "&cGeçersiz miktar."));
            return;
        }
        OfflinePlayer target = Bukkit.getOfflinePlayer(args[2]);
        String targetName = target.getName() != null ? target.getName() : "Unknown";
        switch (op) {
            case "give" -> this.plugin.getPlayerDataDAO().addBalance(target.getUniqueId(), currency.getId(), amount).thenAccept(newBal -> {
                this.plugin.getTransactionLogger().logAdminGive(sender.getName(), target.getUniqueId(), target.getName(), currency.getId(), amount, newBal);
                this.plugin.runForSender(sender, () -> actions.send(sender,
                        actions.msg("messages.admin-give-success", "&a%player% kişisine %amount% verildi. &7(Yeni: %new_balance%)")
                                .replace("%player%", targetName)
                                .replace("%amount%", currency.format(amount))
                                .replace("%new_balance%", currency.format(newBal))));
            });
            case "set" -> this.plugin.getPlayerDataDAO().getBalance(target.getUniqueId(), currency.getId()).thenAccept(oldBal ->
                    this.plugin.getPlayerDataDAO().setBalance(target.getUniqueId(), currency.getId(), amount).thenRun(() -> {
                        this.plugin.getTransactionLogger().logAdminSet(sender.getName(), target.getUniqueId(), target.getName(), currency.getId(), oldBal, amount);
                        this.plugin.runForSender(sender, () -> actions.send(sender,
                                actions.msg("messages.admin-set-success", "&a%player% kişisinin bakiyesi %amount% yapıldı.")
                                        .replace("%player%", targetName)
                                        .replace("%amount%", currency.format(amount))));
                    }));
            case "remove" -> this.plugin.getPlayerDataDAO().getBalance(target.getUniqueId(), currency.getId()).thenAccept(current -> {
                double newBal = Math.max(0.0d, current - amount);
                this.plugin.getPlayerDataDAO().setBalance(target.getUniqueId(), currency.getId(), newBal).thenRun(() -> {
                    this.plugin.getTransactionLogger().logAdminRemove(sender.getName(), target.getUniqueId(), target.getName(), currency.getId(), amount, newBal);
                    this.plugin.runForSender(sender, () -> actions.send(sender,
                            actions.msg("messages.admin-remove-success", "&a%player% kişisinden %amount% silindi. &7(Yeni: %new_balance%)")
                                    .replace("%player%", targetName)
                                    .replace("%amount%", currency.format(amount))
                                    .replace("%new_balance%", currency.format(newBal))));
                });
            });
        }
    }

    private void sendHelp(CommandSender sender, CurrencyActions actions) {
        actions.send(sender, actions.msg("messages.creamcurrency-header", "&e&l----- CreamCurrency -----"));
        actions.send(sender, actions.msg("messages.help.currency-balance", "&6/currency balance <para_birimi> [oyuncu]"));
        actions.send(sender, actions.msg("messages.help.currency-pay", "&6/currency pay <para_birimi> <oyuncu> <miktar>"));
        actions.send(sender, actions.msg("messages.help.currency-top", "&6/currency top <para_birimi>"));
        if (sender.hasPermission("creamcurrency.admin")) {
            actions.send(sender, actions.msg("messages.help.currency-give", "&6/currency give <para_birimi> <oyuncu> <miktar>"));
            actions.send(sender, actions.msg("messages.help.currency-set", "&6/currency set <para_birimi> <oyuncu> <miktar>"));
            actions.send(sender, actions.msg("messages.help.currency-remove", "&6/currency remove <para_birimi> <oyuncu> <miktar>"));
            actions.send(sender, actions.msg("messages.help.currency-list", "&6/currency list"));
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            List<String> subs = new ArrayList<>(List.of("balance", "pay", "top", "toggle"));
            if (sender.hasPermission("creamcurrency.admin")) {
                subs.addAll(List.of("give", "set", "remove", "list"));
            }
            return filter(subs, args[0]);
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        if (args.length == 2 && !sub.equals("list") && !sub.equals("toggle")) {
            return filter(new ArrayList<>(this.plugin.getCurrencyManager().getCurrencies().keySet()), args[1]);
        }
        if (args.length == 3 && (sub.equals("pay") || sub.equals("give") || sub.equals("set") || sub.equals("remove") || sub.equals("balance"))) {
            return null;
        }
        return Collections.emptyList();
    }

    private List<String> filter(List<String> list, String query) {
        String q = query.toLowerCase(Locale.ROOT);
        return list.stream().filter(s -> s.toLowerCase(Locale.ROOT).startsWith(q)).toList();
    }
}
