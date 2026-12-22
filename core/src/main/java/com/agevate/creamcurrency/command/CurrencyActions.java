package com.agevate.creamcurrency.command;

import com.agevate.creamcurrency.CreamCurrency;
import com.agevate.creamcurrency.api.TopBalanceEntry;
import com.agevate.creamcurrency.config.CommandConfig;
import com.agevate.creamcurrency.currency.Currency;
import com.agevate.creamcurrency.utils.NumberUtils;
import com.agevate.creamcurrency.utils.TextUtils;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class CurrencyActions {
    private final CreamCurrency plugin;

    public CurrencyActions(CreamCurrency plugin) {
        this.plugin = plugin;
    }

    public String msg(String path, String fallback) {
        return this.plugin.getConfig().getString(path, fallback);
    }

    public void send(CommandSender sender, String raw) {
        sender.sendMessage(TextUtils.colorize(raw));
    }

    public void sendPrefixed(CommandSender sender, String path, String fallback) {
        send(sender, msg("messages.prefix", "") + msg(path, fallback));
    }

    public void checkBalance(CommandSender viewer, OfflinePlayer target, Currency currency, boolean useOtherFormat) {
        this.plugin.getPlayerDataDAO().getBalance(target.getUniqueId(), currency.getId()).thenAccept(balance ->
                this.plugin.runForSender(viewer, () -> {
                    String formatted = currency.format(balance);
                    if (useOtherFormat && viewer instanceof Player && !viewer.equals(target)) {
                        String name = target.getName() != null ? target.getName() : "Unknown";
                        send(viewer, currency.getBalanceOther().replace("%player%", name).replace("%balance%", formatted));
                    } else {
                        send(viewer, msg("messages.balance", "&7Bakiye: &f%balance%")
                                .replace("%currency%", currency.getName())
                                .replace("%balance%", formatted));
                    }
                }));
    }

    public void executePay(Player sender, Currency currency, String targetArg, String amountArg) {
        if (!currency.isPayable()) {
            send(sender, msg("messages.pay-disabled", "&cBu para birimi için ödemeler devre dışı bırakıldı."));
            return;
        }
        OfflinePlayer online = Bukkit.getPlayer(targetArg);
        OfflinePlayer target = online != null ? online : Bukkit.getOfflinePlayer(targetArg);
        if (!target.hasPlayedBefore() && !target.isOnline()) {
            send(sender, msg("messages.player-not-found", "&cOyuncu bulunamadı."));
            return;
        }
        if (target.getUniqueId().equals(sender.getUniqueId())) {
            send(sender, msg("messages.cannot-pay-self", "&cKendine ödeme yapamazsın."));
            return;
        }
        double amount;
        try {
            amount = NumberUtils.parseAmount(amountArg);
        } catch (NumberFormatException e) {
            send(sender, msg("messages.invalid-amount", "&cGeçersiz miktar."));
            return;
        }
        if (amount <= 0.0d) {
            send(sender, msg("messages.amount-positive", "&cMiktar pozitif olmalıdır."));
            return;
        }

        this.plugin.getPlayerDataDAO().isPaymentsDisabled(target.getUniqueId()).thenAccept(disabled -> {
            if (disabled) {
                this.plugin.runForSender(sender, () -> send(sender, msg("messages.pay-locked", "&cBu oyuncu ödemeleri kapattı.")));
                return;
            }
            this.plugin.getPlayerDataDAO().removeBalance(sender.getUniqueId(), currency.getId(), amount).thenAccept(newSenderBalance -> {
                if (newSenderBalance < 0.0d) {
                    this.plugin.runForSender(sender, () -> send(sender, msg("messages.insufficient-funds", "&cYetersiz bakiye.")));
                    return;
                }
                this.plugin.getPlayerDataDAO().addBalance(target.getUniqueId(), currency.getId(), amount).thenAccept(newTargetBalance -> {
                    String targetName = target.getName() != null ? target.getName() : "Unknown";
                    String senderName = sender.getName();
                    this.plugin.getTransactionLogger().logPayment(
                            sender.getUniqueId(), senderName, target.getUniqueId(), targetName, currency.getId(), amount);
                    String formatted = currency.format(amount);

                    this.plugin.runForSender(sender, () -> {
                        String chat = msg("messages.pay.sent-chat", "&a%player% kişisine %amount% gönderildi.")
                                .replace("%amount%", formatted).replace("%player%", targetName);
                        send(sender, chat);
                        String bar = msg("messages.pay.sent-actionbar", "")
                                .replace("%amount%", formatted).replace("%player%", targetName);
                        TextUtils.sendActionBar(sender, bar);
                        TextUtils.playSound(sender, msg("messages.pay.sounds.sent", ""));
                    });

                    Player receiver = Bukkit.getPlayer(target.getUniqueId());
                    if (receiver != null && receiver.isOnline()) {
                        this.plugin.runForSender(receiver, () -> {
                            String chat = msg("messages.pay.received-chat", "&a%player% kişisinden %amount% aldınız.")
                                    .replace("%amount%", formatted).replace("%player%", senderName);
                            send(receiver, chat);
                            String bar = msg("messages.pay.received-actionbar", "")
                                    .replace("%amount%", formatted).replace("%player%", senderName);
                            TextUtils.sendActionBar(receiver, bar);
                            TextUtils.playSound(receiver, msg("messages.pay.sounds.received", ""));
                        });
                    }
                });
            });
        });
    }

    public void togglePayments(Player player) {
        this.plugin.getPlayerDataDAO().togglePayments(player.getUniqueId()).thenAccept(disabled ->
                this.plugin.runForSender(player, () -> send(player, disabled
                        ? msg("messages.pay-toggle-off", "&cÖdemeler kapatıldı.")
                        : msg("messages.pay-toggle-on", "&aÖdemeler açıldı."))));
    }

    public void sendTop(CommandSender sender, Currency currency, String pageArg) {
        int page = 1;
        if (pageArg != null) {
            try {
                page = Math.max(1, Integer.parseInt(pageArg));
            } catch (NumberFormatException ignored) {
            }
        }
        int limit = Math.max(1, this.plugin.getConfig().getInt("top.limit", 10));
        int offset = (page - 1) * limit;
        int finalPage = page;
        CommandConfig cmdConfig = this.plugin.getCommandConfig();

        send(sender, cmdConfig.getTopLoading());
        this.plugin.getPlayerDataDAO().getTotalBalance(currency.getId()).thenAccept(total ->
                this.plugin.getPlayerDataDAO().getTopBalancesWithNames(currency.getId(), limit, offset).thenAccept(topList ->
                        this.plugin.runForSender(sender, () -> {
                            send(sender, cmdConfig.getTopHeader()
                                    .replace("%currency%", currency.getName())
                                    .replace("%limit%", String.valueOf(limit))
                                    .replace("%page%", String.valueOf(finalPage)));
                            send(sender, cmdConfig.getTopTotal().replace("%amount%", currency.format(total)));
                            if (topList.isEmpty()) {
                                send(sender, cmdConfig.getTopEmpty());
                            } else {
                                int rank = offset + 1;
                                for (TopBalanceEntry entry : topList) {
                                    String name = entry.name();
                                    if (name == null || name.isEmpty()) {
                                        OfflinePlayer p = Bukkit.getOfflinePlayer(entry.uuid());
                                        name = p.getName() != null ? p.getName() : entry.uuid().toString().substring(0, 8);
                                    }
                                    send(sender, cmdConfig.getTopEntry()
                                            .replace("%color%", cmdConfig.getTopColor(rank))
                                            .replace("%rank%", String.valueOf(rank))
                                            .replace("%player%", name)
                                            .replace("%balance%", currency.format(entry.balance())));
                                    rank++;
                                }
                            }
                            send(sender, cmdConfig.getTopPage().replace("%page%", String.valueOf(finalPage)));
                        })));
    }
}
