package com.huntersandgates.society;

import java.util.regex.Pattern;

/** Display text for the public Society economy; never rewrites persisted native keys. */
public final class WorldCurrencyLabels {
    private static final Pattern NUMERIC_GOLD = Pattern.compile("(?i)([0-9][0-9,.]*\\s+)(?:(?:SLR|native)\\s+)?gold\\b(?!\\s+(?:ingots?|nuggets?|ore|blocks?))");
    private WorldCurrencyLabels() {}

    public static String nativeLabel(String original) {
        return switch (original) {
            case "Available Gold" -> "Available Credits";
            case "Your SLR Gold", "Personal SLR Gold" -> "Your Credits";
            case "Deposit Gold" -> "Deposit Credits";
            case "Withdraw Gold" -> "Withdraw Credits";
            case "Gold to deposit" -> "Credits to deposit";
            case "Gold to withdraw" -> "Credits to withdraw";
            case "Offer Gold to acquire this Gate's operating and mining rights from the current guild."
                    -> "Offer Credits to acquire this Gate's operating and mining rights from the current guild.";
            case "Move personal SLR Gold into the Guild Treasury. Guild operations and market deals spend from this account."
                    -> "Move Credits into the Guild Treasury. Guild operations and market deals spend from this account.";
            case "Move Gold from the Guild Treasury back to your personal SLR balance. Only the Guild Master can withdraw."
                    -> "Move Credits from the Guild Treasury to your Credits account. Only the Guild Master can withdraw.";
            case "Sell stored Mana Crystals at SLR's normal Gold conversion value. Proceeds go directly to Guild Treasury."
                    -> "Sell stored Mana Crystals for Credits at the quoted value. Proceeds go directly to Guild Treasury.";
            case "Available Funds (SLR Gold)" -> "Available Funds (Credits)";
            default -> original;
        };
    }

    /** Scope this to public price/account presentation; never rewrite item names or private System screens. */
    public static String forCurrency(String original, boolean credits) {
        if (original == null) return "";
        if (!credits) return original.replace("Credits", "Gold");
        return feedback(nativeLabel(original))
                .replace("gold account", "Credits account")
                .replace("Gold account", "Credits account")
                .replace("gold wallet", "Credits wallet")
                .replace("Gold wallet", "Credits wallet")
                .replace("treasury gold", "treasury Credits")
                .replace("your native gold", "your Credits");
    }

    public static String feedback(String original) {
        if (original == null) return "";
        return NUMERIC_GOLD.matcher(original).replaceAll("$1Credits")
                .replace("not enough gold", "not enough Credits")
                .replace("Not enough gold", "Not enough Credits")
                .replace("not enough Gold", "not enough Credits")
                .replace("Not enough Gold", "Not enough Credits")
                .replace("personal SLR Gold", "Credits")
                .replace("SLR Gold balance", "Credits balance");
    }
}
