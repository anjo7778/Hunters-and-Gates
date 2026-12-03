package com.huntersandgates.society;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WorldCurrencyLabelsTest {
    @Test void publicLabelsNameCreditsWithoutChangingNativeKeysOrNames() {
        assertEquals("Available Credits",WorldCurrencyLabels.nativeLabel("Available Gold"));
        assertEquals("Your Credits",WorldCurrencyLabels.nativeLabel("Personal SLR Gold"));
        assertEquals("Credits to deposit",WorldCurrencyLabels.nativeLabel("Gold to deposit"));
        assertEquals("gold",WorldCurrencyLabels.nativeLabel("gold"));
        assertEquals("playerGold",WorldCurrencyLabels.nativeLabel("playerGold"));
        assertEquals("Gold Guild",WorldCurrencyLabels.nativeLabel("Gold Guild"));
        assertEquals("System Gold",WorldCurrencyLabels.nativeLabel("System Gold"));
    }
    @Test void nativePaymentFeedbackKeepsNamesAndNumbers() {
        assertEquals("Gold Guild received 12,345 Credits.",WorldCurrencyLabels.feedback("Gold Guild received 12,345 gold."));
        assertEquals("Not enough Credits.",WorldCurrencyLabels.feedback("Not enough Gold."));
        assertEquals("Gold Guild",WorldCurrencyLabels.feedback("Gold Guild"));
        assertEquals("minecraft:gold_ingot",WorldCurrencyLabels.feedback("minecraft:gold_ingot"));
    }

    @Test void legacyPresentationPreservesNativeFractionalMoneyAndPublicTemplates() {
        assertEquals("Available Gold", WorldCurrencyLabels.forCurrency("Available Gold", false));
        assertEquals("Balance: 1,000.25 gold.", WorldCurrencyLabels.forCurrency("Balance: 1,000.25 gold.", false));
        assertEquals("Refund: 37 Gold", WorldCurrencyLabels.forCurrency("Refund: 37 Credits", false));
        assertEquals("System Gold", WorldCurrencyLabels.forCurrency("System Gold", false));
    }

    @Test void creditsPresentationDoesNotRenamePhysicalGoldItems() {
        assertEquals("Pay 25 Credits for 3 gold ingots.",
                WorldCurrencyLabels.forCurrency("Pay 25 gold for 3 gold ingots.", true));
        assertEquals("Deliver 12 gold nuggets, 1 gold block and 2 gold ore.",
                WorldCurrencyLabels.forCurrency("Deliver 12 gold nuggets, 1 gold block and 2 gold ore.", true));
        assertEquals("Gold Guild received 1,234 Credits in its Credits account.",
                WorldCurrencyLabels.forCurrency("Gold Guild received 1,234 gold in its gold account.", true));
        assertEquals("System Gold", WorldCurrencyLabels.forCurrency("System Gold", true));
    }
}
