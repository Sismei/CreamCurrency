package com.agevate.creamcurrency.currency;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.List;
import java.util.Locale;

public final class Currency {
    private final String id;
    private final String name;
    private final String symbol;
    private final boolean symbolBefore;
    private final double startBalance;
    private final String format;
    private final List<String> aliases;
    private final boolean payable;
    private final String balanceOther;
    // DecimalFormat is not thread-safe across Folia region threads.
    private final ThreadLocal<DecimalFormat> decimalFormat;

    public Currency(
            String id,
            String name,
            String symbol,
            boolean symbolBefore,
            double startBalance,
            String format,
            List<String> aliases,
            boolean payable,
            String balanceOther
    ) {
        this.id = id;
        this.name = name;
        this.symbol = symbol;
        this.symbolBefore = symbolBefore;
        this.startBalance = startBalance;
        this.format = format;
        this.aliases = List.copyOf(aliases);
        this.payable = payable;
        this.balanceOther = balanceOther;
        this.decimalFormat = ThreadLocal.withInitial(() -> new DecimalFormat(this.format, new DecimalFormatSymbols(Locale.US)));
    }

    public String getId() {
        return this.id;
    }

    public String getName() {
        return this.name;
    }

    public String getSymbol() {
        return this.symbol;
    }

    public boolean isSymbolBefore() {
        return this.symbolBefore;
    }

    public double getStartBalance() {
        return this.startBalance;
    }

    public String getFormat() {
        return this.format;
    }

    public List<String> getAliases() {
        return this.aliases;
    }

    public boolean isPayable() {
        return this.payable;
    }

    public String getBalanceOther() {
        return this.balanceOther;
    }

    public String format(double amount) {
        String formatted = this.decimalFormat.get().format(amount);
        return this.symbolBefore ? this.symbol + formatted : formatted + this.symbol;
    }
}
