package com.agevate.creamcurrency.utils;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class NumberUtils {
    private static final Pattern PATTERN = Pattern.compile("^([0-9]+(?:\\.[0-9]+)?)([kKmMbBtT]?)$");

    private NumberUtils() {
    }

    public static double parseAmount(String input) throws NumberFormatException {
        if (input == null || input.isEmpty()) {
            throw new NumberFormatException("Empty input");
        }
        Matcher matcher = PATTERN.matcher(input);
        if (!matcher.matches()) {
            throw new NumberFormatException("Invalid format");
        }
        double amount = Double.parseDouble(matcher.group(1));
        return switch (matcher.group(2).toLowerCase()) {
            case "k" -> amount * 1_000.0d;
            case "m" -> amount * 1_000_000.0d;
            case "b" -> amount * 1_000_000_000.0d;
            case "t" -> amount * 1_000_000_000_000.0d;
            default -> amount;
        };
    }
}
