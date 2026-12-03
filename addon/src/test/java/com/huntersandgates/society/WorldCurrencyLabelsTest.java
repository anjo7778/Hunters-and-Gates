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
}
