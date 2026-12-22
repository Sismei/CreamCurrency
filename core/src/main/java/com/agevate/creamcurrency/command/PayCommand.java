package com.agevate.creamcurrency.command;

import com.agevate.creamcurrency.CreamCurrency;
import com.agevate.creamcurrency.currency.Currency;
import java.util.Collections;
import java.util.List;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public final class PayCommand implements CommandExecutor, TabCompleter {
    private final CreamCurrency plugin;

    public PayCommand(CreamCurrency plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        CurrencyActions actions = this.plugin.getActions();
        if (!(sender instanceof Player player)) {
            actions.send(sender, actions.msg("messages.only-players", "&cSadece oyuncular ödeme yapabilir."));
            return true;
        }
        Currency primary = this.plugin.getCurrencyManager().getPrimaryCurrency();
        if (primary == null) {
            actions.send(sender, actions.msg("messages.primary-currency-not-found", "&cBirincil para birimi yapılandırılmamış."));
            return true;
        }
        if (args.length < 2) {
            actions.send(sender, actions.msg("messages.pay-usage-direct", "&cKullanım: /pay <oyuncu> <miktar>"));
            return true;
        }
        actions.executePay(player, primary, args[0], args[1]);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        return args.length == 1 ? null : Collections.emptyList();
    }
}
